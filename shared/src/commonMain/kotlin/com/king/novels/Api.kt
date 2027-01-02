package com.king.novels

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class NovelInfo(
    val id: String,
    val title: String,
    val chapterCount: Int,
    val path: String = "",
    val hasCover: Boolean = false,
    val kind: String = "txt"
) {
    val isEpub: Boolean get() = kind == "epub"
}

@Serializable
data class ChapterInfo(
    val index: Int,
    val no: Int,
    val title: String,
    val fileName: String,
    val chars: Int,
    val volume: String,
    val updatedAt: String = "",
    /** 该条目是一卷（卷标题），而非普通章 */
    val isVolume: Boolean = false,
    /** 目录层级，从 1 起；0 为旧数据兜底 */
    val level: Int = 0
)

@Serializable
data class ChapterContent(
    val index: Int,
    val no: Int,
    val title: String,
    val fileName: String,
    val body: String,
    val chars: Int,
    val volume: String = ""
)

@Serializable
data class OkResult(val ok: Boolean, val message: String = "")

object Api {
    var baseUrl: String = "http://127.0.0.1:8090"

    private val client = HttpClient(platformHttpEngine()) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(io.ktor.client.plugins.HttpTimeout) {
            // 电脑没开的时候要立刻知道，不能吊着：连不上 3.5 秒就认，整本上传才需要长超时
            connectTimeoutMillis = 3_500
            requestTimeoutMillis = 60_000
            socketTimeoutMillis = 20_000
        }
    }

    private fun url(path: String) = baseUrl.trimEnd('/') + path

    suspend fun health(): Boolean = retryNet {
        client.get(url("/api/health")).body<Map<String, kotlinx.serialization.json.JsonElement>>()
        true
    }

    private suspend fun <T> retryNet(block: suspend () -> T): T {
        var last: Throwable? = null
        repeat(2) { attempt ->
            try {
                return block()
            } catch (e: Throwable) {
                last = e
                AppLog.i("net", "失败 attempt=$attempt ${baseUrl} ${e.message ?: e::class.simpleName}")
                // 连不上（电脑关机 / 不在同一个网络）：重试一次就够了，别拖着界面等半分钟
                if (attempt == 0) kotlinx.coroutines.delay(600)
            }
        }
        throw last ?: IllegalStateException("network failed")
    }

    suspend fun novels(): List<NovelInfo> = retryNet { client.get(url("/api/novels")).body() }

    suspend fun chapters(novel: String): List<ChapterInfo> =
        client.get(url("/api/novels/${novel.encodeURLPathPart()}/chapters")).body()

    suspend fun chapter(novel: String, index: Int): ChapterContent =
        client.get(url("/api/novels/${novel.encodeURLPathPart()}/chapters/$index")).body()

    /** 书的封面图字节；没有封面或拉不到返回 null */
    suspend fun cover(novel: String): ByteArray? = runCatching {
        val resp = client.get(url("/api/novels/${novel.encodeURLPathPart()}/cover"))
        if (resp.status.value != 200) return@runCatching null
        resp.body<ByteArray>()
    }.getOrNull()

    /** 把一本原文件（任意格式）传给电脑上的服务去解析，成功返回书 id（电脑上的文件名） */
    suspend fun importBook(fileName: String, bytes: ByteArray): String? =
        importBookWhy(fileName, bytes).let { if (it.first) it.second else null }

    /** 同上传，但把失败原因带回来：读不到回复、状态码、服务端原话都会分开报 */
    suspend fun importBookWhy(fileName: String, bytes: ByteArray): Pair<Boolean, String> = runCatching {
        val resp = client.post(url("/api/import?name=${fileName.encodeURLPathPart()}")) {
            setBody(io.ktor.http.content.ByteArrayContent(bytes, ContentType.Application.OctetStream))
        }
        val code = resp.status.value
        if (code != 200) {
            val body = runCatching { resp.body<OkResult>() }.getOrNull()
            val why = body?.message?.takeIf { it.isNotBlank() } ?: "电脑返回 HTTP $code"
            return@runCatching false to why
        }
        val r = runCatching { resp.body<OkResult>() }.getOrNull()
            ?: return@runCatching false to "电脑返回了空回复"
        if (r.ok) true to r.message else false to r.message.ifBlank { "电脑没说原因" }
    }.getOrElse { e ->
        false to "连不上电脑（${e.message ?: e::class.simpleName}）"
    }

    /** 连接自检：通不通、服务版本、书库根目录都带回来 */
    suspend fun ping(): Pair<Boolean, String> = runCatching {
        val resp = client.get(url("/api/health"))
        if (resp.status.value != 200) return@runCatching false to "HTTP ${resp.status.value}"
        val txt = (resp.body<ByteArray>()).decodeToString()
        true to "根目录 ${txt.substringAfter("\"root\":\"", "?").substringBefore("\"")}"
    }.getOrElse { e ->
        false to "不通：${e.message ?: e::class.simpleName}"
    }


}


