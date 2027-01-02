package com.king.novels

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID

/**
 * 阅读器读取 + 缓存基础设施（口径对齐 Lumi `util/BookFileAccess.kt` / `util/cache/ReaderCacheStore.kt`）。
 *
 * 我方导入期已把 SAF 原文件复制进私有目录留盘，二次打开不存在授权丢失问题，因此这里不搬 Lumi 的
 * SAF seekable 镜像 lease；首期落地：书指纹、带版本+指纹校验的命名空间元数据缓存、LRU 容量裁剪、
 * 进程残留清理，以及 content uri / 文件路径统一读取入口。
 */
private object ReaderCacheStore {
    private const val META_VERSION = 1
    private const val MAX_CHAPTER_META_FILES = 128
    private const val MAX_CHAPTER_META_BYTES: Long = 32L * 1024L * 1024L
    private const val MAX_CHAPTER_META_BYTES_PER_BOOK: Long = 48L * 1024L * 1024L

    private val root: File by lazy { File(AndroidApp.context.cacheDir, "reader_cache") }
    private val processToken = "${android.os.Process.myPid()}_${UUID.randomUUID()}"
    private val processPrefix = "process_${processToken}_"
    private val processSentinel = File(root, ".process_$processToken")
    private var cacheGeneration = 0L

    init {
        ensureRoot()
        cleanupStaleMirrors()
        trimChapterMetadata()
    }

    private fun ensureRoot(): File {
        if (!root.isDirectory && !root.mkdirs() && !root.isDirectory) {
            throw IOException("Unable to create reader cache directory: ${root.absolutePath}")
        }
        if (!processSentinel.isFile) {
            if (!processSentinel.createNewFile() && !processSentinel.isFile) {
                throw IOException("Unable to create reader cache sentinel: ${processSentinel.absolutePath}")
            }
        }
        return root
    }

    fun currentGeneration(): Long = cacheGeneration

    fun resolveFingerprint(location: String): BookFingerprint {
        val ctx = AndroidApp.context
        val uri = runCatching { Uri.parse(location) }.getOrNull()
        if (uri != null && uri.scheme.equals("content", ignoreCase = true)) {
            var size = 0L
            var lastModified = 0L
            val columns = arrayOf(
                OpenableColumns.SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            runCatching {
                ctx.contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        val modIdx = cursor.getColumnIndex(
                            DocumentsContract.Document.COLUMN_LAST_MODIFIED
                        )
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                        if (modIdx >= 0 && !cursor.isNull(modIdx)) lastModified = cursor.getLong(modIdx)
                    }
                }
            }
            val identity = runCatching {
                if (DocumentsContract.isDocumentUri(ctx, uri)) {
                    "${uri.authority}:${DocumentsContract.getDocumentId(uri)}"
                } else location
            }.getOrDefault(location)
            return BookFingerprint(
                identity = identity,
                size = size.coerceAtLeast(0L),
                lastModified = lastModified,
                reliable = lastModified > 0L,
                key = sha256("$identity|$size|$lastModified")
            )
        }
        val file = File(location)
        val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
        return BookFingerprint(
            identity = canonical,
            size = file.takeIf(File::isFile)?.length() ?: 0L,
            lastModified = file.takeIf(File::isFile)?.lastModified() ?: 0L,
            reliable = file.isFile,
            key = sha256("$canonical|${file.length()}|${file.lastModified()}")
        )
    }

    fun readMeta(namespace: String, fp: BookFingerprint): String? {
        if (!fp.reliable) return null
        val file = runCatching { metaFile(namespace, fp) }.getOrNull() ?: return null
        if (!file.isFile) return null
        return runCatching {
            val envelope = JSONObject(file.readText())
            if (envelope.optInt("cacheVersion") != META_VERSION ||
                envelope.optString("identity") != fp.identity ||
                envelope.optLong("sourceSize") != fp.size ||
                envelope.optLong("lastModified") != fp.lastModified
            ) {
                file.delete(); return@runCatching null
            }
            val payload = envelope.optJSONObject("payload") ?: envelope.optString("payload")
            if (payload == null || (payload is JSONObject && payload.length() == 0)) {
                file.delete(); null
            } else {
                payload.toString()
            }
        }.getOrElse {
            file.delete(); null
        }
    }

    fun writeMeta(namespace: String, fp: BookFingerprint, payloadJson: String): Boolean {
        if (!fp.reliable) return false
        return runCatching {
            val directory = ensureRoot()
            val envelope = JSONObject()
                .put("cacheVersion", META_VERSION)
                .put("identity", fp.identity)
                .put("sourceSize", fp.size)
                .put("lastModified", fp.lastModified)
                .put("payload", JSONObject(payloadJson))
            val file = File(directory, "${namespace}_${fp.key}.json")
            val temporary = File(directory, file.name + ".tmp")
            temporary.writeText(envelope.toString())
            moveAtomically(temporary, file)
            if (namespace.startsWith("epub_chapter_v") || namespace.startsWith("page_index_v")) {
                trimChapterMetadata()
            }
            true
        }.isSuccess
    }

    fun invalidate(location: String) {
        val directory = runCatching { ensureRoot() }.getOrNull() ?: return
        val identity = resolveFingerprint(location).identity
        cacheGeneration++
        directory.listFiles { file -> file.extension == "json" }?.forEach { meta ->
            val matches = runCatching {
                JSONObject(meta.readText()).optString("identity") == identity
            }.getOrDefault(false)
            if (matches) meta.delete()
        }
    }

    fun clear() {
        val directory = ensureRoot()
        directory.listFiles()?.forEach { file ->
            if (file != processSentinel) file.deleteRecursively()
        }
        cacheGeneration++
    }

    private fun metaFile(namespace: String, fp: BookFingerprint): File =
        File(ensureRoot(), "${namespace}_${fp.key}.json")

    /** 章节/分页元数据独立裁剪：文件数上限 128、总量 32MiB、单本 48MiB，按最近修改时间 LRU 淘汰 */
    private fun trimChapterMetadata() {
        val files = ensureRoot().listFiles { file ->
            file.isFile && file.extension == "json" && (
                file.name.startsWith("epub_chapter_v") || file.name.startsWith("page_index_v")
            )
        }.orEmpty().sortedByDescending { it.lastModified() }
        if (files.isEmpty()) return
        val perBook = HashMap<String, Long>()
        var total = 0L
        files.forEach { file ->
            val fpKey = file.name.removeSuffix(".json").takeLast(64)
            val bookBytes = perBook[fpKey] ?: 0L
            val keep = bookBytes + file.length() <= MAX_CHAPTER_META_BYTES_PER_BOOK &&
                total + file.length() <= MAX_CHAPTER_META_BYTES
            if (keep) {
                perBook[fpKey] = bookBytes + file.length()
                total += file.length()
            } else {
                file.delete()
            }
        }
    }

    /** 清掉上次进程残留的 process_ 前缀镜像/临时文件，以及旧版 comic_ 前缀缓存 */
    private fun cleanupStaleMirrors() {
        ensureRoot().listFiles()?.forEach { file ->
            val staleProcess = file.name.startsWith("process_") && !file.name.startsWith(processPrefix)
            val staleSentinel = file.name.startsWith(".process_") && file != processSentinel
            val legacyComic = file.name.startsWith("comic_") &&
                (file.extension == "book" || file.extension == "json" || file.extension == "tmp")
            if (staleProcess || staleSentinel || legacyComic) file.deleteRecursively()
        }
    }

    private fun moveAtomically(source: File, target: File) {
        target.parentFile?.mkdirs()
        runCatching {
            Files.move(
                source.toPath(), target.toPath(),
                StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE
            )
        }.getOrElse {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte) }
}

/**
 * 文件统一读取入口（对齐 Lumi `BookFileAccess`）：私有文件路径直通；SAF content uri 经
 * withDocumentAccess 在授权树被 provider 迁移/改名后重建文档 uri 重试，不再凭空造文件路径。
 */
private object BookFileAccess {
    fun isContentUri(location: String): Boolean =
        runCatching { Uri.parse(location).scheme.equals("content", ignoreCase = true) }
            .getOrDefault(false)

    fun openInputStream(location: String): java.io.InputStream? {
        val uri = runCatching { Uri.parse(location) }.getOrNull() ?: return null
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path ?: return null
            return java.io.File(path).inputStream().buffered()
        }
        if (!uri.scheme.equals("content", ignoreCase = true)) {
            return runCatching { java.io.File(location).inputStream().buffered() }.getOrNull()
        }
        return withDocumentAccess(uri) { readable ->
            AndroidApp.context.contentResolver.openInputStream(readable)
        }?.buffered()
    }

    fun size(location: String): Long {
        if (!isContentUri(location)) return File(location).takeIf { it.exists() }?.length() ?: 0L
        val uri = Uri.parse(location)
        val queried = runCatching {
            withDocumentAccess(uri) { readable ->
                AndroidApp.context.contentResolver.query(
                    readable, arrayOf(OpenableColumns.SIZE), null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
                }
            }
        }.getOrNull()
        if (queried != null) return queried.coerceAtLeast(0L)
        return runCatching {
            withDocumentAccess(uri) { readable ->
                AndroidApp.context.contentResolver.openFileDescriptor(readable, "r")?.use {
                    it.statSize.coerceAtLeast(0L)
                } ?: 0L
            }
        }.getOrDefault(0L)
    }

    fun displayName(location: String): String? {
        if (!isContentUri(location)) return File(location).name
        val uri = Uri.parse(location)
        return runCatching {
            withDocumentAccess(uri) { readable ->
                AndroidApp.context.contentResolver.query(
                    readable, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
                }
            }
        }.getOrNull()
    }

    private fun <T> withDocumentAccess(uri: Uri, operation: (Uri) -> T): T {
        val ctx = AndroidApp.context
        try {
            return operation(uri)
        } catch (denied: SecurityException) {
            val documentId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
                ?: throw denied
            val grants = ctx.contentResolver.persistedUriPermissions
            for (grant in grants) {
                if (!grant.isReadPermission ||
                    grant.uri.authority != uri.authority ||
                    !DocumentsContract.isTreeUri(grant.uri)
                ) continue
                val candidate = DocumentsContract.buildDocumentUriUsingTree(grant.uri, documentId)
                if (candidate == uri) continue
                try {
                    return operation(candidate)
                } catch (_: SecurityException) {
                } catch (_: java.io.FileNotFoundException) {
                }
            }
            throw denied
        }
    }
}

// ---- expect/actual 桥接 -----------------------------------------------------

actual fun resolveBookFingerprint(location: String): BookFingerprint =
    ReaderCacheStore.resolveFingerprint(location)

actual fun cacheReadMeta(namespace: String, fp: BookFingerprint): String? =
    ReaderCacheStore.readMeta(namespace, fp)

actual fun cacheWriteMeta(namespace: String, fp: BookFingerprint, payloadJson: String): Boolean =
    ReaderCacheStore.writeMeta(namespace, fp, payloadJson)

actual fun cacheInvalidate(location: String) =
    ReaderCacheStore.invalidate(location)

actual fun cacheClear() =
    ReaderCacheStore.clear()
