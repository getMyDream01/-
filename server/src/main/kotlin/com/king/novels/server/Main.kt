package com.king.novels.server

import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Serializable
data class NovelInfo(
    val id: String,
    val title: String,
    val chapterCount: Int,
    val path: String,
    val hasCover: Boolean = false,
    val kind: String = "txt"
)

@Serializable
data class ChapterInfo(
    val index: Int,
    val no: Int,
    val title: String,
    val fileName: String,
    val chars: Int,
    val volume: String,
    val updatedAt: String
)

@Serializable
data class ChapterContent(
    val index: Int,
    val no: Int,
    val title: String,
    val fileName: String,
    val body: String,
    val chars: Int,
    val volume: String
)

@Serializable
data class SaveRequest(
    val title: String,
    val body: String,
    // replace（覆盖原章，标题也一起改）| new（另存为新章）
    val mode: String = "replace"
)

@Serializable
data class DraftRequest(val fileName: String, val title: String, val body: String)

@Serializable
data class DraftInfo(val fileName: String, val title: String, val body: String, val savedAt: String, val exists: Boolean)

@Serializable
data class SaveResult(val ok: Boolean, val fileName: String, val title: String, val index: Int)

@Serializable
data class OkResult(val ok: Boolean, val message: String = "")

@Serializable
data class Health(val ok: Boolean, val root: String, val port: Int)

@Serializable
data class DraftEntry(val novel: String, val fileName: String, val title: String, val chars: Int, val savedAt: String)

private val WORK_ROOT: File = File(System.getenv("NOVEL_HOME") ?: "E:\\nas\\创作")

// 单次上传上限：200MB，超过就明确报「太大」而不是含糊的解析失败
private const val MAX_IMPORT_BYTES = 200L * 1024 * 1024

private val DRAFTS_DIR: File = File(WORK_ROOT, "小说管理器\\data\\drafts").apply { mkdirs() }

private val PORT: Int = (System.getenv("NOVEL_PORT") ?: "8090").toInt()

private val fmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

private val titleRegex = Regex("""^第[0-9零一二三四五六七八九十百千]+章""")

private fun novels(): List<File> = WORK_ROOT.listFiles()
    ?.filter { it.isDirectory && File(it, "正文").isDirectory }
    ?.sortedBy { it.name }
    ?: emptyList()

private fun novelDir(id: String): File? = novels().firstOrNull { it.name == id }

private fun safeFileName(n: String): String {
    val bad = "\\/:*?\"<>|"
    var s = n.map { if (bad.contains(it)) '_' else it }.joinToString("")
    s = s.trim().ifBlank { "导入书籍" }
    if (s.length > 80) {
        val ext = s.substringAfterLast('.', "")
        val base = s.substringBeforeLast('.')
        s = base.take(60) + if (ext.isBlank()) "" else ".$ext"
    }
    return s
}

private fun fmtMillis(millis: Long): String =
    LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), java.time.ZoneId.systemDefault()).format(fmt)

/** 书目录里的封面图（封面.jpg / cover.png 之类） */
private fun coverOf(dir: File): File? {
    val names = listOf("封面", "cover", "folder")
    val exts = listOf("jpg", "jpeg", "png", "webp")
    for (n in names) for (e in exts) {
        val f = File(dir, "$n.$e")
        if (f.isFile && f.length() > 0) return f
        val f2 = File(dir, "$n.${e.uppercase()}")
        if (f2.isFile && f2.length() > 0) return f2
    }
    return null
}

private fun coverTypeOf(f: File): String = when (f.extension.lowercase()) {
    "png" -> "image/png"
    "webp" -> "image/webp"
    else -> "image/jpeg"
}

/** 小说根目录下（含两级子目录）所有能读的单文件书籍 */
private fun bookFiles(): List<File> {
    val out = ArrayList<File>()
    fun scan(dir: File, depth: Int) {
        if (depth > 2) return
        dir.listFiles()?.forEach { f ->
            if (f.isDirectory) {
                if (!f.name.startsWith(".")) scan(f, depth + 1)
            } else if (Book.isBook(f)) out.add(f)
        }
    }
    for (sub in listOf("导入书籍", "书库")) {
        val dir = File(WORK_ROOT, sub)
        if (dir.isDirectory) scan(dir, 0)
    }
    return out.sortedBy { it.name.lowercase() }
}

private fun bookOf(id: String): Pair<File, BookDoc>? {
    val f = bookFiles().firstOrNull { it.name == id } ?: return null
    val doc = Book.load(f) ?: return null
    return f to doc
}

private fun chapterFiles(dir: File): List<File> = (dir.listFiles() ?: emptyArray())
    .filter { it.isFile && it.extension.lowercase() in setOf("txt", "md") && !it.name.startsWith(".") }
    .sortedBy { it.name }

private fun stripTitle(text: String): Pair<String, String> {
    val normalized = text.replace("\r\n", "\n")
    val firstLine = normalized.lineSequence().firstOrNull()?.trim().orEmpty()
    val isTitleLine = firstLine.startsWith("#") ||
        (titleRegex.containsMatchIn(firstLine) && firstLine.length <= 40)
    return if (isTitleLine && normalized.isNotEmpty()) {
        firstLine.trimStart('#').trim() to normalized.removePrefix(normalized.lineSequence().first()).trimStart('\n')
    } else {
        "" to normalized
    }
}

private fun fileTitle(f: File): String {
    val (t, _) = stripTitle(f.readText())
    return t.ifBlank { f.nameWithoutExtension }
}

private fun chapterNo(name: String, fallback: Int): Int {
    val m = Regex("""第([0-9]+)章""").find(name)
    return m?.groupValues?.get(1)?.toIntOrNull() ?: fallback
}

private fun volumeOf(novel: File, no: Int): String {
    val cfg = File(novel, "分卷.json")
    if (!cfg.exists()) return "正文"
    return try {
        val obj = Json.parseToJsonElement(cfg.readText()).let { it as kotlinx.serialization.json.JsonObject }
        val vols = obj["volumes"] as? kotlinx.serialization.json.JsonArray ?: return "正文"
        var name = "正文"
        for (v in vols) {
            val o = v as kotlinx.serialization.json.JsonObject
            val from = o["from"]?.toString()?.toIntOrNull() ?: 1
            val to = o["to"]?.toString()?.toIntOrNull() ?: Int.MAX_VALUE
            if (no in from..to) { name = o["name"]?.toString()?.trim('"') ?: "正文"; break }
        }
        name
    } catch (e: Exception) { "正文" }
}

private fun chaptersOf(novel: File): List<ChapterInfo> {
    val dir = File(novel, "正文")
    return chapterFiles(dir).mapIndexed { i, f ->
        val text = f.readText()
        val (t, body) = stripTitle(text)
        val no = chapterNo(f.name, i + 1)
        ChapterInfo(
            index = i, no = no,
            title = t.ifBlank { f.nameWithoutExtension },
            fileName = f.name,
            chars = body.count { !it.isWhitespace() },
            volume = volumeOf(novel, no),
            updatedAt = f.lastModified().let {
                LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), java.time.ZoneId.systemDefault()).format(fmt)
            }
        )
    }.sortedBy { it.no }
}

private fun nextFileName(novel: File, no: Int, title: String): String {
    val safe = title.replace(Regex("""^第[0-9零一二三四五六七八九十百千]+章"""), "").replace(Regex("""[\\/:*?"<>|]"""), "").trim().ifBlank { "未命名" }
    return "第%03d章 %s.txt".format(no, safe)
}

private fun draftsList(): List<DraftEntry> {
    val out = mutableListOf<DraftEntry>()
    for (n in novels()) {
        val prefix = n.name + "-"
        (DRAFTS_DIR.listFiles() ?: emptyArray()).filter {
            it.isFile && it.name.startsWith(prefix) && it.name.endsWith(".json")
        }.forEach { f ->
            val fileName = f.name.removePrefix(prefix).removeSuffix(".json")
            val d = runCatching { Json.decodeFromString(DraftRequest.serializer(), f.readText()) }.getOrNull()
            val savedAt = LocalDateTime.ofInstant(
                java.time.Instant.ofEpochMilli(f.lastModified()), java.time.ZoneId.systemDefault()
            ).format(fmt)
            out.add(
                DraftEntry(
                    novel = n.name,
                    fileName = d?.fileName ?: fileName,
                    title = d?.title?.ifBlank { fileName } ?: fileName,
                    chars = d?.body?.count { !it.isWhitespace() } ?: 0,
                    savedAt = savedAt
                )
            )
        }
    }
    return out.sortedByDescending { it.savedAt }
}

fun main() {
    println("NovelDesk Server")
    println("  小说根目录: $WORK_ROOT")
    println("  草稿目录: $DRAFTS_DIR")
    println("  监听: 0.0.0.0:$PORT")
    embeddedServer(Netty, port = PORT, host = "0.0.0.0") {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; prettyPrint = false })
        }
        install(CORS) {
            anyHost()
            allowHeader(HttpHeaders.ContentType)
            allowMethod(HttpMethod.Get); allowMethod(HttpMethod.Put)
            allowMethod(HttpMethod.Post); allowMethod(HttpMethod.Delete)
        }
        routing {
            post("/api/import") {
                val rawName = call.request.queryParameters["name"] ?: "导入书籍"
                // 先按 Content-Length 挡一下超大文件，免得整个读进内存才失败
                val declared = call.request.headers["Content-Length"]?.toLongOrNull() ?: 0L
                if (declared > MAX_IMPORT_BYTES) {
                    return@post call.respond(OkResult(false, "文件太大（${declared / 1048576}MB），上限 ${MAX_IMPORT_BYTES / 1048576}MB"))
                }
                val bytes = runCatching { call.receiveChannel().toByteArray() }.getOrElse { e ->
                    println("[import] 读取失败 ${e.message}")
                    return@post call.respond(OkResult(false, "读取上传内容失败：${e.message ?: "连接中断"}"))
                }
                if (bytes.isEmpty()) return@post call.respond(OkResult(false, "空文件"))
                if (bytes.size > MAX_IMPORT_BYTES) {
                    return@post call.respond(OkResult(false, "文件太大（${bytes.size / 1048576}MB），上限 ${MAX_IMPORT_BYTES / 1048576}MB"))
                }
                val dir = File(WORK_ROOT, "导入书籍").apply { mkdirs() }
                val name = safeFileName(rawName)
                var target = File(dir, name)
                if (target.exists()) {
                    val base = name.substringBeforeLast('.', name)
                    val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
                    target = File(dir, "$base-${System.currentTimeMillis()}$ext")
                }
                target.writeBytes(bytes)
                val doc = runCatching { Book.load(target) }.getOrNull()
                if (doc == null) {
                    println("[import] 解析失败 ${target.name} ${bytes.size}B")
                    return@post call.respond(OkResult(false, "这本书解析不了：${target.name}（${bytes.size / 1024}KB）"))
                }
                println("[import] 成功 ${target.name} ${bytes.size}B 章节 ${doc.chapters.size}")
                call.respond(OkResult(true, target.name))
            }
            get("/api/health") {
                call.respond(Health(true, WORK_ROOT.absolutePath, PORT))
            }
            get("/api/novels") {
                val dirs = novels().map { n ->
                    NovelInfo(
                        n.name, n.name, chapterFiles(File(n, "正文")).size, n.absolutePath,
                        hasCover = coverOf(n) != null, kind = "txt"
                    )
                }
                val books = bookFiles().mapNotNull { f ->
                    val doc = Book.load(f) ?: return@mapNotNull null
                    NovelInfo(
                        f.name, doc.title.ifBlank { f.nameWithoutExtension },
                        doc.chapters.size, f.absolutePath,
                        hasCover = doc.cover != null, kind = doc.kind
                    )
                }
                call.respond(dirs + books)
            }
            get("/api/novels/{novel}/cover") {
                val novel = call.parameters["novel"] ?: return@get call.respond(HttpStatusCode.BadRequest)
                bookOf(novel)?.let { (_, doc) ->
                    val bytes = doc.cover ?: return@get call.respond(HttpStatusCode.NotFound)
                    return@get call.respondBytes(bytes, ContentType.parse(doc.coverType))
                }
                val dir = novelDir(novel) ?: return@get call.respond(HttpStatusCode.NotFound)
                val cf = coverOf(dir) ?: return@get call.respond(HttpStatusCode.NotFound)
                call.respondBytes(cf.readBytes(), ContentType.parse(coverTypeOf(cf)))
            }
            get("/api/drafts") {
                call.respond(draftsList())
            }
            get("/api/novels/{novel}/chapters") {
                val novel = call.parameters["novel"] ?: return@get call.respond(HttpStatusCode.BadRequest)
                bookOf(novel)?.let { (f, doc) ->
                    val t = fmtMillis(f.lastModified())
                    return@get call.respond(doc.chapters.mapIndexed { i, c ->
                        ChapterInfo(i, c.no, c.title, c.entry, c.chars, "正文", t)
                    })
                }
                val dir = novelDir(novel) ?: return@get call.respond(HttpStatusCode.NotFound)
                call.respond(chaptersOf(dir))
            }
            get("/api/novels/{novel}/chapters/{index}") {
                val novel = call.parameters["novel"] ?: return@get call.respond(HttpStatusCode.BadRequest)
                val idx = call.parameters["index"]?.toIntOrNull() ?: return@get call.respond(HttpStatusCode.BadRequest)
                bookOf(novel)?.let { (_, doc) ->
                    val c = doc.chapters.getOrNull(idx) ?: return@get call.respond(HttpStatusCode.NotFound)
                    return@get call.respond(
                        ChapterContent(
                            index = idx, no = c.no, title = c.title, fileName = c.entry,
                            body = c.body, chars = c.chars, volume = "正文"
                        )
                    )
                }
                val dir = novelDir(novel) ?: return@get call.respond(HttpStatusCode.NotFound)
                val list = chaptersOf(dir)
                val meta = list.firstOrNull { it.index == idx } ?: return@get call.respond(HttpStatusCode.NotFound)
                val f = File(File(dir, "正文"), meta.fileName)
                val (t, body) = stripTitle(f.readText())
                call.respond(
                    ChapterContent(
                        index = meta.index, no = meta.no,
                        title = t.ifBlank { meta.title },
                        fileName = meta.fileName, body = body,
                        chars = body.count { !it.isWhitespace() },
                        volume = meta.volume
                    )
                )
            }
            put("/api/novels/{novel}/chapters/{index}") {
                val novel = call.parameters["novel"] ?: return@put call.respond(HttpStatusCode.BadRequest)
                if (bookOf(novel) != null) {
                    return@put call.respond(OkResult(false, "这本书是只读的（EPUB/MOBI/PDF 等原文件不在正文目录里）"))
                }
                val dir = novelDir(novel) ?: return@put call.respond(HttpStatusCode.NotFound)
                val idx = call.parameters["index"]?.toIntOrNull() ?: return@put call.respond(HttpStatusCode.BadRequest)
                val req = call.receive<SaveRequest>()
                val list = chaptersOf(dir)
                val target = File(File(dir, "正文"), list.firstOrNull { it.index == idx }?.fileName ?: "")
                if (req.mode == "replace" && target.exists()) {
                    val keepNo = chapterNo(target.name, idx + 1)
                    val newName = nextFileName(dir, keepNo, req.title)
                    val newFile = File(File(dir, "正文"), newName)
                    newFile.writeText("# ${req.title}\n\n${req.body}")
                    if (newFile.absolutePath != target.absolutePath) target.delete()
                    File(DRAFTS_DIR, "$novel-${target.name}.json").delete()
                    call.respond(SaveResult(true, newFile.name, req.title, chaptersOf(dir).indexOfFirst { it.fileName == newFile.name }))
                } else {
                    val no = (list.maxOfOrNull { it.no } ?: 0) + 1
                    val newFile = File(File(dir, "正文"), nextFileName(dir, no, req.title))
                    newFile.writeText("# ${req.title}\n\n${req.body}")
                    call.respond(SaveResult(true, newFile.name, req.title, chaptersOf(dir).indexOfFirst { it.fileName == newFile.name }))
                }
            }
            post("/api/novels/{novel}/drafts") {
                val novel = call.parameters["novel"] ?: return@post call.respond(HttpStatusCode.BadRequest)
                val req = call.receive<DraftRequest>()
                val f = File(DRAFTS_DIR, "$novel-${req.fileName}.json")
                f.writeText(Json.encodeToString(DraftRequest.serializer(), req))
                call.respond(OkResult(true))
            }
            get("/api/novels/{novel}/drafts/{fileName}") {
                val novel = call.parameters["novel"] ?: return@get call.respond(HttpStatusCode.BadRequest)
                val fileName = call.parameters["fileName"] ?: return@get call.respond(HttpStatusCode.BadRequest)
                val f = File(DRAFTS_DIR, "$novel-$fileName.json")
                if (!f.exists()) return@get call.respond(DraftInfo(fileName, "", "", "", false))
                val d = Json.decodeFromString(DraftRequest.serializer(), f.readText())
                val savedAt = LocalDateTime.ofInstant(
                    java.time.Instant.ofEpochMilli(f.lastModified()), java.time.ZoneId.systemDefault()
                ).format(fmt)
                call.respond(DraftInfo(d.fileName, d.title, d.body, savedAt, true))
            }
            delete("/api/novels/{novel}/drafts/{fileName}") {
                val novel = call.parameters["novel"] ?: return@delete call.respond(HttpStatusCode.BadRequest)
                val fileName = call.parameters["fileName"] ?: return@delete call.respond(HttpStatusCode.BadRequest)
                File(DRAFTS_DIR, "$novel-$fileName.json").delete()
                call.respond(OkResult(true))
            }
        }
    }.start(wait = true)
}


