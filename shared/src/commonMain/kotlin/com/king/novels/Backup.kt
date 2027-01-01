package com.king.novels

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 本机备份：一份 JSON 里装书库清单、分组、书签、阅读进度、阅读设置。
 * 只备「索引与偏好」——书的正文本来就存在本机文件里，不重复塞进备份把文件撑大。
 * 恢复时按 id 合并：同 id 的书写回清单与进度，书签按书追加去重，设置整组覆盖。
 */
@Serializable
data class BackupFile(
    val ver: Int = 1,
    val at: Long = 0L,
    val books: List<LibBook> = emptyList(),
    val groups: List<LibGroup> = emptyList(),
    val marks: Map<String, List<BookMark>> = emptyMap(),
    val progress: Map<String, ReadProgress> = emptyMap(),
    val settings: Map<String, String> = emptyMap()
)

object Backup {
    const val VER = 1

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    /** 阅读设置对应的 Prefs 键；恢复时整组写回，未知键忽略 */
    private val settingKeys = listOf(
        "fontSize", "lineHeight", "margin", "indent", "justify", "theme", "readPaper", "pageMode",
        "bgDay", "bgNight", "headerOn", "headerLeft", "headerCenter", "headerRight",
        "footerOn", "footerLeft", "footerCenter", "footerRight", "headerLine", "footerLine",
        "padTop", "padBottom", "padSide", "eyeCare", "cnLineBreak", "navButtons",
        "hotZone", "animScale", "followFinger", "autoTurn", "autoTurnSec", "volumeTurn",
        "fontFamily", "fontWeight", "letterGap", "prefetch",
        "cssEnabled", "cssSource"
    )

    fun dump(): String {
        val books = Library.books()
        val marks = books.mapNotNull { b ->
            val list = Marks.list(b.id)
            if (list.isEmpty()) null else b.id to list
        }.toMap()
        val progress = books.mapNotNull { b -> Library.progress(b.id)?.let { b.id to it } }.toMap()
        val settings = settingKeys.associateWith { Prefs.get(it, "") }.filterValues { it.isNotEmpty() }
        val f = BackupFile(
            ver = VER, at = nowMillis(),
            books = books, groups = Library.groups(), marks = marks, progress = progress, settings = settings
        )
        AppLog.i("backup", "导出备份 书=${books.size} 分组=${f.groups.size} 书签=${marks.values.sumOf { it.size }} 设置=${settings.size}")
        return json.encodeToString(f)
    }

    /** 返回一句人话结果，直接显示在页面上 */
    fun restore(raw: String): String {
        val f = runCatching { json.decodeFromString<BackupFile>(raw) }.getOrNull()
            ?: return "这份文件不是烬读天下的备份，或者内容已损坏"
        if (f.books.isEmpty()) return "备份里没有书库清单，没有可恢复的内容"

        // 书库：同 id 保留本机的，缺的补进清单（正文在不在本机由打开时自己判断）
        val mine = Library.books().associateBy { it.id }.toMutableMap()
        var added = 0
        f.books.forEach { b -> if (!mine.containsKey(b.id)) { mine[b.id] = b; added++ } }
        Library.saveBooks(mine.values.sortedBy { it.updatedAt })

        // 分组：缺的补，同名同 id 的保留本机
        if (f.groups.isNotEmpty()) {
            val g0 = Library.groups().associateBy { it.id }.toMutableMap()
            f.groups.forEach { g -> if (!g0.containsKey(g.id)) g0[g.id] = g }
            Library.saveGroups(g0.values.toList())
        }

        // 书签：按书合并，同「章号 + 位置比例」只留一条
        var mAdded = 0
        f.marks.forEach { (book, list) ->
            val have = Marks.list(book)
            val merged = (have + list).groupBy { it.chapter to (it.frac * 1000).toInt() }.map { it.value.first() }
            if (merged.size != have.size) {
                Prefs.put("marks:$book", json.encodeToString(merged))
                mAdded += merged.size - have.size
            }
        }

        // 进度：只补本机还没有的，别把现在的阅读位置改掉
        var pAdded = 0
        f.progress.forEach { (book, p) ->
            if (Library.progress(book) == null) {
                Prefs.put("progress:$book", json.encodeToString(p))
                pAdded++
            }
        }

        // 设置：备份里有值的键整组覆盖
        f.settings.forEach { (k, v) -> if (k in settingKeys && v.isNotEmpty()) Prefs.put(k, v) }
        // 纸样是独立状态，恢复完把内存里的跟着盘对齐
        Papers.sync()
        SettingsBus.bump()

        AppLog.i("backup", "恢复备份 补书=$added 书签=$mAdded 进度=$pAdded 设置=${f.settings.size}")
        return "已恢复：补回 $added 本书、$mAdded 条书签、$pAdded 条进度，阅读设置已同步"
    }
}
