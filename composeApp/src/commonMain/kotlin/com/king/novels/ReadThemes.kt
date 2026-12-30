package com.king.novels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 阅读主题（参考项目的「阅读主题」列表）：
 * 一条主题 = 当前**整套**阅读设置的一次快照 —— 字号、行距、字体、字重、字距、
 * 正文/标题颜色、标题排版、页眉页脚（含各自边距与浓淡）、四边边距、
 * 日间/夜间背景图与去色蒙版……凡是生效的设置都在里面。
 *
 * 存的是 Prefs 键值，不是 ReaderSettings 结构体：不改数据类，也不会漏字段
 * —— loadSettings() 读什么键，这里就存什么键，两边天然同步。
 */
object ReadThemes {

    /** 一条主题：id / 名字 / 快照 */
    data class T(val id: String, val name: String, val data: String)

    private const val KEY = "readThemes"

    /** 主题之间：ROW；主题内 id/名字/数据之间：KV；数据内 键/值对之间：PAI */
    private const val ROW = "\u0002"
    private const val KV = "\u0003"
    private const val PAI = "\u0005"

    /** 「这个键没存过」的哨兵值，遇到就跳过，不把默认值写进快照 */
    private const val MISS = "\u0004"

    /**
     * 主题快照覆盖的键。要跟 [loadSettings] / [saveSettings] 一一对应；
     * 字体（含用户导入的那份）、标题、页眉页脚、边距、背景图全都在列。
     */
    val keys: List<String> = listOf(
        // 正文与页面
        "fontSize", "lineHeight", "margin", "indent", "justify", "paraGap", "hant",
        "theme", "readPaper", "pageMode", "eyeCare", "cnLineBreak",
        // 背景图与处理
        "bgDay", "bgNight", "bgGreen", "bgSepia", "bgGray", "bgDim",
        // 背景颜色：每套主题自己的日/夜底色（#AARRGGBB），空串=用纸样本色
        "bgDayColor", "bgNightColor",
        // 字体
        "fontFamily", "fontWeight", "letterGap", "userFont", "userFontName",
        "bodyItalic", "bodyColor",
        // 标题
        "titleSize", "titleWeight", "titleGap", "titleGapTop", "sameTitleDrop",
        "titleCenter", "titleColor", "titleAlign",
        // 页眉
        "headerOn", "headerLeft", "headerCenter", "headerRight", "headerLine",
        "hdrSize", "hdrTop", "hdrLeft", "hdrRight", "hdrBottom", "hdrTone",
        // 页脚
        "footerOn", "footerLeft", "footerCenter", "footerRight", "footerLine",
        "ftrSize", "ftrTop", "ftrBottom", "ftrLeft", "ftrRight", "ftrTone", "lineTone",
        // 边距
        "padTop", "padBottom", "padSide", "padLeft", "padRight",
        // 划线样式
        "markStyle", "markWeight",
        // 翻页与手势
        "navButtons", "hotZone", "animScale", "followFinger",
        "autoTurn", "autoTurnSec", "volumeTurn"
    )

    /** 主题列表一变就 +1，面板据此重画 */
    var version by mutableStateOf(0)
        private set

    /** 当前用的是哪条主题（只记 id，不做快照比对：手动微调后仍算在用这套） */
    private const val ACTIVE = "readThemeActive"

    var activeId by mutableStateOf(Prefs.get(ACTIVE, ""))
        private set

    fun markActive(id: String) {
        activeId = id
        Prefs.put(ACTIVE, id)
        version++
    }

    /**
     * 正在「编辑」哪条主题。不为空时，面板里动的每一项设置都会写回这条主题，
     * 也就是范例里「长按主题 → 进这套主题的配置、改完即存」的做法。
     */
    var editingId by mutableStateOf("")
        private set

    fun edit(id: String) {
        editingId = id
        version++
        AppLog.i("theme", "进入编辑主题 $id")
    }

    fun endEdit() {
        if (editingId.isNotBlank()) AppLog.i("theme", "结束编辑主题 $editingId")
        editingId = ""
        version++
    }

    fun list(): List<T> {
        val raw = Prefs.get(KEY, "")
        if (raw.isBlank()) return emptyList()
        return raw.split(ROW).mapNotNull { row ->
            val p = row.split(KV)
            // data 本身也由 KV 拼起来，必须把第三段之后全部接回去，否则读出来只剩第一个键
            if (p.size < 3) null else T(p[0], p[1], p.drop(2).joinToString(KV))
        }
    }

    private fun store(items: List<T>) {
        Prefs.put(KEY, items.joinToString(ROW) { it.id + KV + it.name + KV + it.data })
        version++
    }

    /**
     * 把「现在这套设置」拍成一条快照。
     * 先 saveSettings(loadSettings()) 把当前这一整套（含仍是默认值、从没落盘的键）写满 Prefs，
     * 否则快照只会带上「用户手动改过的」那几项，应用回来时一半设置不还原。
     */
    fun snapshot(): String {
        saveSettings(loadSettings())
        return keys.mapNotNull { k ->
            val v = Prefs.get(k, MISS)
            if (v == MISS) null else k + KV + v
        }.joinToString(PAI)
    }

    /** 按快照把设置整体换一遍，返回换完之后的设置；这套主题记成当前在用的 */
    fun apply(t: T): ReaderSettings {
        pairsOf(t.data).forEach { (k, v) -> if (k in keys) Prefs.put(k, v) }
        // 纸样是独立状态（Papers.id），不在 ReaderSettings 里，得跟着快照一起换过来
        Papers.sync()
        SettingsBus.bump()
        markActive(t.id)
        val r = loadSettings()
        AppLog.i("theme", "应用主题「${t.name}」→ 字号=${r.fontSize} 纸样=${Papers.cur.name} 日夜=${r.theme}")
        return r
    }

    fun add(name: String, data: String = snapshot()): T {
        val t = T(id = "t" + nowMillis().toString(), name = name.trim().ifBlank { "未命名主题" }, data = data)
        store(list() + t)
        AppLog.i("theme", "新增阅读主题「${t.name}」 字段=${pairsOf(t.data).size}")
        return t
    }

    /** 预置主题直接按给定的键值落一条（id 由预置表定好，例如 p_su） */
    fun addRaw(id: String, name: String, pairs: Map<String, String>): T {
        val data = pairs.map { (k, v) -> k + KV + v }.joinToString(PAI)
        val t = T(id, name, data)
        store(list() + t)
        AppLog.i("theme", "预置阅读主题「$name」 字段=${pairs.size}")
        return t
    }

    /** 预置的那几套（p_ 开头）：能改、能复制、能当模板，但不许删 */
    fun isPreset(id: String): Boolean = id.startsWith("p_")

    /** 用当前设置覆盖这条主题（长按 →「用当前设置更新」） */
    fun refresh(id: String) {
        store(list().map { if (it.id == id) it.copy(data = snapshot()) else it })
        AppLog.i("theme", "更新阅读主题 $id")
    }

    /** 长按弹层里的「恢复」：把这条主题的背景部分恢复成出厂样子（白天 / 素纸 / 清空背景图 / 透明度 0） */
    fun resetLook(id: String): T {
        val pairs = mapOf(
            "theme" to "day", "readPaper" to "suzhi",
            "bgDay" to "", "bgNight" to "", "bgGreen" to "", "bgSepia" to "", "bgGray" to "",
            "bgDayColor" to "", "bgNightColor" to "",
            "bgDim" to "0"
        )
        val updated = list().map { if (it.id == id) it.copy(data = patchData(it.data, pairs)) else it }
        store(updated)
        AppLog.i("theme", "恢复主题背景 $id")
        return updated.firstOrNull { it.id == id } ?: updated.first()
    }

    fun rename(id: String, name: String) {
        val nm = name.trim().ifBlank { return }
        store(list().map { if (it.id == id) it.copy(name = nm) else it })
        AppLog.i("theme", "重命名阅读主题 $id → $nm")
    }

    fun remove(id: String) {
        // 预置主题不许删：它是「一套排版」的样板，删了用户就再也回不到那套字号边距
        if (isPreset(id)) {
            AppLog.i("theme", "预置主题 $id 不可删")
            return
        }
        store(list().filterNot { it.id == id })
        if (activeId == id) markActive("")
        AppLog.i("theme", "删除阅读主题 $id")
    }

    /** 迁移/自检用：不走「预置不许删」那道闸，直接清掉一条（只给 ReadPresets 换代用） */
    fun dropRaw(id: String) {
        val left = list().filterNot { it.id == id }
        if (left.size == list().size) return
        store(left)
        if (activeId == id) markActive("")
        AppLog.i("theme", "清除旧预置主题 $id")
    }

    /** 把 data 拆成键值对（data 内部：键 KV 值 PAI 键 KV 值 ...） */
    private fun pairsOf(data: String): Map<String, String> {
        val m = LinkedHashMap<String, String>()
        data.split(PAI).forEach { seg ->
            val p = seg.split(KV)
            if (p.size >= 2) m[p[0]] = p.drop(1).joinToString(KV)
        }
        return m
    }

    /** 快照里读一个键（没存过返回空串）：主题长按弹层要按主题自己的值显示 */
    fun getOf(t: T, key: String): String = pairsOf(t.data)[key].orEmpty()

    /**
     * 只改这条主题里的某几项（背景颜色 / 背景图 / 透明度这类当场生效的）。
     * 主题正在用就直接刷新内存里那份设置，不用退出去再点一遍。
     */
    fun patch(id: String, pairs: Map<String, String>) {
        store(list().map { t ->
            if (t.id != id) t else t.copy(data = patchData(t.data, pairs))
        })
        if (activeId == id) SettingsBus.bump()
    }

    private fun patchData(data: String, pairs: Map<String, String>): String {
        val m = LinkedHashMap(pairsOf(data))
        m.putAll(pairs)
        return m.entries.joinToString(PAI) { it.key + KV + it.value }
    }

    /** 导出：一行格式头、一行名字、一行快照，纯文本文件 */
    fun exportText(t: T): String = "烬读主题-v1\n" + t.name + "\n" + t.data

    /** 导入：认那三行，名字空着就叫「导入主题」；重名自动加序号，免得列表里两格一模一样 */
    fun importText(text: String): T? {
        val body = text.lines().dropWhile { it.isBlank() }
        if (body.size < 3 || !body[0].trim().startsWith("烬读主题")) return null
        val data = body.drop(2).joinToString("\n").trim()
        if (data.isBlank()) return null
        var name = body[1].trim().ifBlank { "导入主题" }
        val taken = list().map { it.name }.toSet()
        if (name in taken) {
            var i = 2
            while ("$name ($i)" in taken) i++
            name = "$name ($i)"
        }
        val t = add(name, data)
        AppLog.i("theme", "导入阅读主题「$name」")
        return t
    }

    /** 快照里认一个纸色键出来，主题格子据此画预览底色 */
    fun themeOf(data: String): String = pairsOf(data)["theme"] ?: "day"

    /** 快照里认纸样（素纸/青简/旧书/月白/松烟），老快照没有这个键就当素纸 */
    fun paperOf(data: String): String = pairsOf(data)["readPaper"] ?: "suzhi"

    /** 快照里认背景图（按纸色取对应的那张），格子上用来提示「这张主题带图」 */
    fun bgOf(data: String): String {
        val m = pairsOf(data)
        return when (m["theme"]) {
            "green" -> m["bgGreen"].orEmpty()
            "sepia" -> m["bgSepia"].orEmpty()
            "night" -> m["bgNight"].orEmpty()
            else -> m["bgDay"].orEmpty()
        }
    }
}
