package com.king.novels


import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * 「我的 → 规则」这一组背后的东西：替换净化、目录规则、字典词条、划线标签与划线本身。
 *
 * 全部存在 Prefs 里，一条记录一行、字段之间用 \u0001 隔开——不用 JSON，
 * 手写解析十来行就够，坏一条也只会坏那一行，不会整组读不出来。
 */
object Regu {

    private const val SEP = "\u0001"
    private const val LINE = "\n"
    private const val MARK_SEP = "\u0002"

    // ───────────────────────── 替换净化 ─────────────────────────
    /**
     * regex: 待匹配内容；repl: 替换为（空＝删掉）；on: 启用；literal: true＝按字面量匹配（阅读页新建，
     * 输入不当正则执行，避免注入），false＝老规则按正则；bookId: 绑定的书，空＝全局规则（所有书生效）。
     */
    data class ReRule(
        val regex: String,
        val repl: String,
        val on: Boolean,
        val literal: Boolean = false,
        val bookId: String = ""
    )

    fun replaceRules(): List<ReRule> =
        Prefs.get("reRules", "").split(LINE).filter { it.isNotBlank() }.mapNotNull { row ->
            val p = row.split(SEP)
            if (p.size < 3) null else ReRule(
                unescLine(p[0]), unescLine(p[1]), p[2] == "1",
                p.getOrNull(3) == "1",
                unescLine(p.getOrNull(4) ?: "")
            )
        }

    fun saveReplaceRules(list: List<ReRule>) {
        Prefs.put("reRules", list.joinToString(LINE) {
            "${escLine(it.regex)}$SEP${escLine(it.repl)}$SEP${if (it.on) "1" else "0"}$SEP${if (it.literal) "1" else "0"}$SEP${escLine(it.bookId)}"
        })
        ruleVersion++
    }

    /** 净化总开关（阅读页右上角「更多」里那一项）：关闭后所有规则都不生效 */
    fun purifyEnabled(): Boolean {
        val v = Prefs.get("purifyOn", "true")
        return v == "1" || v.equals("true", ignoreCase = true)
    }
    fun setPurifyEnabled(on: Boolean) {
        Prefs.put("purifyOn", if (on) "1" else "0")
        ruleVersion++
        AppLog.i("rule", "净化总开关 ${if (on) "开启" else "关闭"}")
    }

    /** 阅读页长按「替换净化」落一条字面量规则；同一本书内同词已存在就更新替换值并重新启用 */
    fun addLiteralRule(find: String, repl: String, bookId: String) {
        val f = find.trim()
        if (f.isBlank()) return
        val r = repl.take(60)
        val list = replaceRules().toMutableList()
        val idx = list.indexOfFirst { it.literal && it.bookId == bookId && it.regex == f }
        if (idx >= 0) list[idx] = list[idx].copy(repl = r, on = true)
        else list += ReRule(f, r, true, true, bookId)
        saveReplaceRules(list)
    }

    /** 一条净化规则在某段文本上产生的编辑：start/end 为进入该规则时文本里的偏移，value 为替换值（空=删除） */
    data class PurifiedEdit(val start: Int, val end: Int, val value: String)

    /**
     * 净化后「原文 ↔ 显示文本」双向偏移映射（对齐 Lumi ReplacementOffsets）。
     * stages 逐规则记录编辑组，每组偏移基于进入该规则时的文本；display 正向叠加、source 反向回退。
     */
    class PurifiedOffsets(private val stages: List<List<PurifiedEdit>>) {
        val changed: Boolean get() = stages.any { it.isNotEmpty() }

        /** 原文偏移 → 显示文本偏移 */
        fun display(offset: Int): Int = stages.fold(offset) { v, e -> project(v, e, reverse = false) }

        /** 显示文本偏移 → 原文偏移 */
        fun source(offset: Int): Int = stages.asReversed().fold(offset) { v, e -> project(v, e, reverse = true) }

        private fun project(offset: Int, edits: List<PurifiedEdit>, reverse: Boolean): Int {
            var delta = 0
            for (edit in edits) {
                val change = edit.value.length - (edit.end - edit.start)
                val left = if (reverse) edit.start + delta else edit.start
                val right = if (reverse) left + edit.value.length else edit.end
                val target = if (reverse) edit.start else edit.start + delta
                if (offset < left) break
                if (offset == left && left != right) return target
                if (offset < right) return target
                // 塌缩删除处：起点不特判，继续累计 delta（对齐范例 start 分支）
                delta += change
            }
            return if (reverse) offset - delta else offset + delta
        }
    }

    /** 净化结果：最终显示文本 + 逐规则编辑组（可据此做双向偏移回查） */
    data class PurifiedResult(val text: String, val stages: List<List<PurifiedEdit>>) {
        val offsets = PurifiedOffsets(stages)
    }

    /** 正文过一遍启用的规则，保留逐规则编辑组供偏移映射；总开关关、正则写错的那条跳过；只跑全局＋当前书规则 */
    fun purifyDetailed(text: String, bookId: String): PurifiedResult {
        if (!purifyEnabled()) return PurifiedResult(text, emptyList())
        val rules = replaceRules().filter {
            it.on && it.regex.isNotBlank() && (it.bookId.isBlank() || it.bookId == bookId)
        }
        if (rules.isEmpty()) return PurifiedResult(text, emptyList())
        var current = text
        val stages = mutableListOf<List<PurifiedEdit>>()
        for (r in rules) {
            val edits = runCatching {
                val regex = if (r.literal) Regex(Regex.escape(r.regex)) else Regex(r.regex)
                buildList {
                    regex.findAll(current).forEach { m ->
                        if (m.value.isNotEmpty()) add(PurifiedEdit(m.range.first, m.range.last + 1, r.repl))
                    }
                }
            }.getOrDefault(emptyList())
            val changes = edits.filterNot { e ->
                e.value.length == e.end - e.start && current.regionMatches(e.start, e.value, 0, e.value.length)
            }
            if (changes.isNotEmpty()) {
                current = buildString {
                    var pos = 0
                    changes.forEach { e ->
                        append(current, pos, e.start)
                        append(e.value)
                        pos = e.end
                    }
                    append(current, pos, current.length)
                }
                stages += changes
            }
        }
        return PurifiedResult(current, stages)
    }

    /** 正文过一遍启用的规则：总开关关、正则写错的那条跳过，不影响别的规则；只跑全局规则＋当前书规则 */
    fun purify(text: String, bookId: String): String = purifyDetailed(text, bookId).text

    /** 规则页里的「试一下」：返回替换前后的差多少字，看看这条到底动没动正文 */
    fun tryReplace(regex: String, repl: String, sample: String): Pair<String, Int> {
        if (regex.isBlank()) return sample to 0
        val out = runCatching { sample.replace(Regex(regex), repl) }.getOrDefault(sample)
        return out to (sample.length - out.length)
    }

    // ───────────────────────── 目录规则 ─────────────────────────
    /** 一条目录规则：名称 + 章节标题正则 + 是否启用；volumeRule 为卷名正则（预留）；example 为示例标题行（仅展示/试跑参考） */
    data class TocRule(
        val name: String,
        val rule: String,
        val enable: Boolean = true,
        val volumeRule: String = "",
        val example: String = ""
    )

    fun tocRules(): List<TocRule> {
        val raw = Prefs.get("tocRules", "")
        if (raw.isBlank() && Prefs.get("tocRulesSeeded", "").isBlank()) {
            saveTocRules(builtinTocRules)
            Prefs.put("tocRulesSeeded", "1")
            return builtinTocRules
        }
        val list = parseTocRules(raw).toMutableList()
        // 版本升级：补齐新版内置、本地还没有的规则（按正则匹配，不覆盖用户已有条目与开关）
        val exist = list.map { it.rule }.toSet()
        val missing = builtinTocRules.filter { it.rule !in exist }
        if (missing.isNotEmpty()) {
            list += missing
            saveTocRules(list)
        }
        return list
    }

    private fun escLine(v: String): String = v.replace("\n", "\\n")
    private fun unescLine(v: String): String = v.replace("\\n", "\n")

    private fun parseTocRules(raw: String): List<TocRule> =
        raw.split(LINE).filter { it.isNotBlank() }.mapNotNull { row ->
            val p = row.split(SEP)
            when {
                p.size >= 4 -> TocRule(unescLine(p[0]), unescLine(p[1]), p[2] == "1", unescLine(p[3]), unescLine(p.getOrNull(4) ?: ""))
                p.size == 3 -> TocRule(unescLine(p[0]), unescLine(p[1]), p[2] == "1")
                p.size == 2 -> TocRule(unescLine(p[0]), unescLine(p[1]), true)
                p.size == 1 -> TocRule(unescLine(p[0].take(12)), unescLine(p[0]), true) // 旧版纯正则，兼容迁移
                else -> null
            }
        }

    fun saveTocRules(list: List<TocRule>) {
        Prefs.put("tocRules", list.joinToString(LINE) {
            "${escLine(it.name)}$SEP${escLine(it.rule)}$SEP${if (it.enable) "1" else "0"}$SEP${escLine(it.volumeRule)}$SEP${escLine(it.example)}"
        })
    }

    // ─────────────────────── 规则导入（兼容 legado / lumi JSON） ───────────────────────

    data class RuleImportResult(val added: Int, val updated: Int, val skipped: Int)

    private val importJson = Json { ignoreUnknownKeys = true }

    /** 内置目录规则清单：照搬 legado `defaultData/txtTocRule.json`，enable 沿用范例默认开关 */
    private val builtinTocRules: List<TocRule> = runCatching {
        jsonObjects(BUILTIN_TOC_JSON).mapNotNull { o ->
            val rule = o.str("chapterRule").ifBlank { o.str("rule") }
            if (rule.isBlank()) null
            else TocRule(
                name = o.str("name").ifBlank { "规则" },
                rule = rule,
                enable = o.bool("enable", true),
                volumeRule = o.str("volumeRule"),
                example = o.str("example")
            )
        }
    }.getOrDefault(emptyList())

    /** 内置目录规则（照搬 legado `defaultData/txtTocRule.json` 中默认启用的条目，其余可经导入补全） */
    private const val BUILTIN_TOC_JSON = """
[
  { "id": -1, "enable": true, "name": "目录(去空白)", "chapterRule": "(?<=[　\\s])(?:序章|楔子|正文(?!完|结)|终章|后记|尾声|番外|第\\s{0,4}[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+?\\s{0,4}(?:章|节(?!课)|卷|集(?![合和]))).{0,30}$", "volumeRule": "第\\s{0,4}[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+?\\s{0,4}(?:卷|集(?![合和]))", "example": "第一章 假装第一章前面有空白但我不要" },
  { "id": -2, "enable": true, "name": "目录", "chapterRule": "^[ 　\\t]{0,4}(?:序章|楔子|正文(?!完|结)|终章|后记|尾声|番外|第\\s{0,4}[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+?\\s{0,4}(?:章|节(?!课)|卷|集(?![合和])|部(?![分赛游])|篇(?!张))).{0,30}$", "volumeRule": "第\\s{0,4}[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+?\\s{0,4}(?:卷|集(?![合和]))", "example": "第一章 标准的粤语就是这样" },
  { "id": -8, "enable": true, "name": "数字 可选分隔符 标题名称", "chapterRule": "^[ 　\\t]{0,4}\\d{1,5}[:：,.， 、_—\\-]?.{1,30}$", "volumeRule": "", "example": "1、这个就是标题\n02美好的明天" },
  { "id": -9, "enable": true, "name": "大写数字 分隔符 标题名称", "chapterRule": "^[ 　\\t]{0,4}(?:序章|楔子|正文(?!完|结)|终章|后记|尾声|番外|[零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,8}章?)[ 、_—\\-].{1,30}$", "volumeRule": "", "example": "一、只有前面的数字有差别\n二十四章 我瞎编的标题" },
  { "id": -11, "enable": true, "name": "正文 标题/序号", "chapterRule": "^[ 　\\t]{0,4}正文[ 　]{1,4}.{0,20}$", "volumeRule": "", "example": "正文 我奶常山赵子龙" },
  { "id": -12, "enable": true, "name": "Chapter/Section/Part/Episode 序号 标题", "chapterRule": "^[ 　\\t]{0,4}(?:[Cc]hapter|[Ss]ection|[Pp]art|ＰＡＲＴ|[Nn][oO][.、]|[Ee]pisode|(?:内容|文章)?简介|文案|前言|序章|楔子|正文(?!完|结)|终章|后记|尾声|番外)\\s{0,4}\\d{1,4}.{0,30}$", "volumeRule": "", "example": "Chapter 1 MyGrandmaIsNB" },
  { "id": -14, "enable": true, "name": "特殊符号 序号 标题", "chapterRule": "(?<=[\\s　])[【〔〖「『〈［\\[](?:第|[Cc]hapter)[\\d零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,10}[章节].{0,20}$", "volumeRule": "", "example": "【第一章 后面的符号可以没有" },
  { "id": -16, "enable": true, "name": "特殊符号 标题(单个)", "chapterRule": "(?<=[\\s　]{0,4})(?:[☆★✦✧].{1,30}|(?:内容|文章)?简介|文案|前言|序章|楔子|正文(?!完|结)|终章|后记|尾声|番外)[ 　]{0,4}$", "volumeRule": "", "example": "☆、晋江作者最喜欢的格式" },
  { "id": -17, "enable": true, "name": "章/卷 序号 标题", "chapterRule": "^[ \\t　]{0,4}(?:(?:内容|文章)?简介|文案|前言|序章|楔子|正文(?!完|结)|终章|后记|尾声|番外|[卷章][\\d零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,8})[ 　]{0,4}.{0,30}$", "volumeRule": "", "example": "卷五 开源盛世" },
  { "id": -22, "enable": true, "name": "书名 括号 序号", "chapterRule": "^[一-龥]{1,20}[ 　\\t]{0,4}[(（][\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,8}[)）][ 　\\t]{0,4}$", "volumeRule": "", "example": "标题后面数字有括号(12)" },
  { "id": -23, "enable": true, "name": "书名 序号", "chapterRule": "^[一-龥]{1,20}[ 　\\t]{0,4}[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,8}[ 　\\t]{0,4}$", "volumeRule": "", "example": "标题后面数字没有括号124" },
  { "id": -25, "enable": true, "name": "字数分割 分节阅读", "chapterRule": "(?<=[ 　\\t]{0,4})(?:.{0,15}分[页节章段]阅读[-_ ]|第\\s{0,4}[\\d零一二两三四五六七八九十百千万]{1,6}\\s{0,4}[页节]).{0,30}$", "volumeRule": "", "example": "分节|分页|分段阅读\n第一页" },
  { "id": -3, "enable": false, "name": "目录(匹配简介)", "chapterRule": "(?<=[　\\s])(?:(?:内容|文章)?简介|文案|前言|序章|楔子|正文(?!完|结)|终章|后记|尾声|番外|第\\s{0,4}[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+?\\s{0,4}(?:章|节(?!课)|卷|集(?![合和])|部(?![分赛游])|回(?![合来事去])|场(?![和合比电是])|篇(?!张))).{0,30}$", "volumeRule": "第\\s{0,4}[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+?\\s{0,4}(?:卷|集(?![合和]))", "example": "简介 老夫诸葛村夫" },
  { "id": -4, "enable": false, "name": "目录(古典、轻小说备用)", "chapterRule": "^[ 　\\t]{0,4}(?:序章|楔子|正文(?!完|结)|终章|后记|尾声|番外|第\\s{0,4}[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+?\\s{0,4}(?:章|节(?!课)|卷|集(?![合和])|部(?![分赛游])|回(?![合来事去])|场(?![和合比电是])|话|篇(?!张))).{0,30}$", "volumeRule": "第\\s{0,4}[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+?\\s{0,4}(?:卷|集(?![合和]))", "example": "第一章 比上面只多了回和话" },
  { "id": -5, "enable": false, "name": "数字(纯数字标题)", "chapterRule": "(?<=[　\\s])\\d+\\.?[ 　\\t]{0,4}$", "volumeRule": "", "example": "12" },
  { "id": -6, "enable": false, "name": "大写数字(纯数字标题)", "chapterRule": "(?<=[　\\s])[零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,12}[ 　\\t]{0,4}$", "volumeRule": "", "example": "一百七十" },
  { "id": -7, "enable": false, "name": "数字混合(纯数字标题)", "chapterRule": "(?<=[　\\s])[零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟\\d]{1,12}[ 　\\t]{0,4}$", "volumeRule": "", "example": "12\n一百七十" },
  { "id": -10, "enable": false, "name": "数字混合 分隔符 标题名称", "chapterRule": "^[ 　\\t]{0,4}(?:序章|楔子|正文(?!完|结)|终章|后记|尾声|番外|[零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,8}章?[ 、_—\\-]|\\d{1,5}章?[:：,.， 、_—\\-]).{0,30}$", "volumeRule": "", "example": "1、人参公鸡\n二百二十章 boy next door" },
  { "id": -13, "enable": false, "name": "Chapter(去简介)", "chapterRule": "^[ 　\\t]{0,4}(?:[Cc]hapter|[Ss]ection|[Pp]art|ＰＡＲＴ|[Nn][Oo]\\.|[Ee]pisode)\\s{0,4}\\d{1,4}.{0,30}$", "volumeRule": "", "example": "Chapter 1 MyGrandmaIsNB" },
  { "id": -15, "enable": false, "name": "特殊符号 标题(成对)", "chapterRule": "(?<=[\\s　]{0,4})(?:[\\[〈「『〖〔《（【\\(].{1,30}[\\)】）》〕〗』」〉\\]]?|(?:内容|文章)?简介|文案|前言|序章|楔子|正文(?!完|结)|终章|后记|尾声|番外)[ 　]{0,4}$", "volumeRule": "", "example": "『加个直角引号更专业』\n(11)我奶常山赵子聋" },
  { "id": -18, "enable": false, "name": "顶格标题", "chapterRule": "^\\S.{1,20}$", "volumeRule": "", "example": "20字以内顶格写的都是标题" },
  { "id": -19, "enable": false, "name": "中文顶格标题", "chapterRule": "^[一-龥]{1,20}$", "volumeRule": "", "example": "20字以内顶格写的中文视为标题" },
  { "id": -20, "enable": false, "name": "双标题(前向)", "chapterRule": "(?m)(?<=[ \\t　]{0,4})第[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,8}章.{0,30}$(?=[\\s　]{0,8}第[\\d零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,8}章)", "volumeRule": "", "example": "第一章 真正的标题\n第一章 这个不要" },
  { "id": -21, "enable": false, "name": "双标题(后向)", "chapterRule": "(?m)(?<=[ \\t　]{0,4}第[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,8}章.{0,30}$[\\s　]{0,8})第[\\d零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]{1,8}章.{0,30}$", "volumeRule": "", "example": "第一章 这个标题不要\n第一章真正的标题" },
  { "id": -24, "enable": false, "name": "特定字符 标题 特定符号", "chapterRule": "(?<=\\={3,6}).{1,40}?(?=\\=)", "volumeRule": "", "example": "===起这种标题干什么===" },
  { "id": -26, "enable": false, "name": "通用规则", "chapterRule": "(?im)^.{0,6}(?:[引楔]子|正文(?!完|结)|[引序前]言|[序终]章|扉页|[上中下][部篇卷]|卷首语|后记|尾声|番外|={2,4}|第\\s{0,4}[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟]+?\\s{0,4}(?:章|节(?!课)|卷|页[、 　]|集(?![合和])|部(?![分是门落])|篇(?!张))).{0,40}$|^.{0,6}[\\d〇零一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟a-z]{1,8}[、. 　].{0,20}$", "volumeRule": "", "example": "激进规则,适配更多非常用格式" }
]
"""

    private fun jsonObjects(text: String): List<JsonObject> {
        val el = runCatching { importJson.parseToJsonElement(text.trim()) }.getOrNull() ?: return emptyList()
        return when (el) {
            is JsonArray -> el.mapNotNull { it as? JsonObject }
            is JsonObject -> listOf(el)
            else -> emptyList()
        }
    }

    private fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.content ?: ""

    private fun JsonObject.bool(key: String, default: Boolean): Boolean =
        this[key]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: default

    /** 导入目录规则：兼容 legado `chapterRule/rule`、`name`、`volumeRule`、`example`、`enable`；按正则去重合并 */
    fun importTocRules(json: String): RuleImportResult {
        val objs = jsonObjects(json)
        if (objs.isEmpty()) return RuleImportResult(0, 0, 0)
        val list = tocRules().toMutableList()
        var added = 0; var updated = 0; var skipped = 0
        for (o in objs) {
            val rule = o.str("chapterRule").ifBlank { o.str("rule") }
            if (rule.isBlank()) { skipped++; continue }
            val name = o.str("name").ifBlank { "规则" }
            val volume = o.str("volumeRule")
            val example = o.str("example")
            val enable = o.bool("enable", true)
            val idx = list.indexOfFirst { it.rule == rule }
            if (idx >= 0) {
                list[idx] = TocRule(name, rule, enable, volume, example); updated++
            } else {
                list += TocRule(name, rule, enable, volume, example); added++
            }
        }
        saveTocRules(list)
        AppLog.i("toc", "导入目录规则 新增 $added 更新 $updated 跳过 $skipped")
        return RuleImportResult(added, updated, skipped)
    }

    /** 导入净化规则：兼容 legado `pattern/regex`、`replacement`、`isRegex`、`isEnabled/enable`；按匹配文字去重合并 */
    fun importReplaceRules(json: String): RuleImportResult {
        val objs = jsonObjects(json)
        if (objs.isEmpty()) return RuleImportResult(0, 0, 0)
        val list = replaceRules().toMutableList()
        var added = 0; var updated = 0; var skipped = 0
        for (o in objs) {
            val regex = o.str("pattern").ifBlank { o.str("regex") }
            if (regex.isBlank()) { skipped++; continue }
            val repl = o.str("replacement")
            val isRegex = o.bool("isRegex", true)
            val enable = o.bool("isEnabled", o.bool("enable", true))
            val idx = list.indexOfFirst { it.regex == regex }
            val rule = ReRule(regex, repl, enable, literal = !isRegex, bookId = "")
            if (idx >= 0) { list[idx] = rule; updated++ } else { list += rule; added++ }
        }
        saveReplaceRules(list)
        AppLog.i("rule", "导入净化规则 新增 $added 更新 $updated 跳过 $skipped")
        return RuleImportResult(added, updated, skipped)
    }

    /** 外部打开文件的归类：书籍 / 目录规则 / 净化规则；规则文件被存成 txt 时按内容字段判 */
    enum class RuleFileKind { Book, Toc, Replace }

    fun classifyRuleFile(fileName: String, bytes: ByteArray): RuleFileKind {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext in BookParser.EXTS) return RuleFileKind.Book
        val text = decodeBookText(bytes).trim()
        if (!text.startsWith('[') && !text.startsWith('{')) return RuleFileKind.Book
        val el = runCatching { importJson.parseToJsonElement(text) }.getOrNull() ?: return RuleFileKind.Book
        val objs = when (el) {
            is JsonArray -> el.mapNotNull { it as? JsonObject }
            is JsonObject -> listOf(el)
            else -> emptyList()
        }
        if (objs.isEmpty()) return RuleFileKind.Book
        val o = objs.first()
        val hasToc = o["chapterRule"] != null || o["rule"] != null || o["volumeRule"] != null
        val hasRepl = o["pattern"] != null || o["regex"] != null || o["replacement"] != null
        return when {
            hasToc -> RuleFileKind.Toc
            hasRepl -> RuleFileKind.Replace
            else -> RuleFileKind.Book
        }
    }

    /** 从在线网址拉规则 JSON 文本；连不上 / 不是文本返回 null */
    suspend fun fetchRuleText(url: String): String? = withContext(Dispatchers.Default) {
        runCatching { ruleClient.value.get(url.trim()).body<String>() }.getOrNull()
    }

    private val ruleClient = lazy {
        HttpClient(platformHttpEngine()) {
            install(HttpTimeout) {
                connectTimeoutMillis = 5_000
                requestTimeoutMillis = 20_000
                socketTimeoutMillis = 15_000
            }
        }
    }

    /** 单处命中不足以认定规则：简介/楔子这类词偶现一次会误判，至少要两处「章节样」匹配 */
    private const val MIN_TOC_MATCHES = 2

    /**
     * 从启用规则里挑一条最贴合样本的规则（对齐 Lumi `TxtTocRuleSelector`）。
     * 逐行统计章/卷命中，按密度、覆盖率、得分排序；可信阈值：命中≥2 且密度不过高（≤20%，
     * 或命中≤5 条时 <80%）。无规则达标时退回命中数最多者，避免整本退化成无规则硬切。
     */
    fun pickTocRule(sample: String): TocRule? {
        val rules = tocRules().filter { it.enable && it.rule.isNotBlank() }
        if (rules.isEmpty()) return null
        val lines = sample.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null

        var best: TocRule? = null
        var bestScore = Int.MIN_VALUE
        var bestAccepted = false
        var fallback: TocRule? = null
        var fallbackHits = 0

        for (rule in rules) {
            val chapters = lines.count { matchHead(rule, it) }
            val volumes = if (rule.volumeRule.isBlank()) 0 else lines.count { matchVolume(rule, it) }
            val total = chapters + volumes
            val density = total * 100 / lines.size
            val firstHit = lines.indexOfFirst {
                matchHead(rule, it) || (rule.volumeRule.isNotBlank() && matchVolume(rule, it))
            }
            val coverage = if (firstHit < 0) 0 else (lines.size - firstHit) * 100 / lines.size
            val score = chapters * 20 + volumes * 25 + coverage - density * 3

            val accepted = total >= MIN_TOC_MATCHES && (density <= 20 || (total <= 5 && density < 80))
            if (total > fallbackHits) { fallbackHits = total; fallback = rule }

            if (accepted && (!bestAccepted || score > bestScore)) {
                bestAccepted = true; best = rule; bestScore = score
            } else if (!accepted && !bestAccepted && score > bestScore) {
                best = rule; bestScore = score
            }
        }
        return best ?: fallback
    }

    /** 单条规则是否命中某标题行（切章判定用，传入选中的规则） */
    fun matchHead(rule: TocRule, t: String): Boolean =
        runCatching { Regex(rule.rule, RegexOption.MULTILINE).matches(t) }.getOrDefault(false)

    /** 选中规则的卷名正则：命中则该标题是一卷（而非普通章） */
    fun matchVolume(rule: TocRule, t: String): Boolean {
        val v = rule.volumeRule
        if (v.isBlank()) return false
        return runCatching { Regex(v, RegexOption.MULTILINE).matches(t) }.getOrDefault(false)
    }

    /** 规则页「试一下」用：任一启用规则命中即算标题行（遍历全部规则，不做单选） */
    fun isChapterHead(t: String): Boolean {
        val rules = tocRules()
        if (rules.isEmpty()) return false
        for (r in rules) {
            if (!r.enable || r.rule.isBlank()) continue
            if (runCatching { Regex(r.rule).matches(t) }.getOrDefault(false)) return true
        }
        return false
    }

    /** 规则页里的「试一下」：拿一段样本文本数数能切出几个标题行 */
    fun countHeads(sample: String): Int {
        var n = 0
        sample.split("\n").forEach { line ->
            val t = line.trim()
            if (t.isNotEmpty() && isChapterHead(t)) n++
        }
        return n
    }

    // ───────────────────────── 划线标签 ─────────────────────────
    data class Tag(val name: String, val argb: Int)

    private val defaultTags = listOf(
        Tag("重点", 0xFFC8462F.toInt()),
        Tag("疑问", 0xFF2F6FA8.toInt()),
        Tag("伏笔", 0xFF7A5EA8.toInt()),
        Tag("金句", 0xFFB8860B.toInt())
    )

    fun tags(): List<Tag> {
        val raw = Prefs.get("lineTags", "")
        if (raw.isBlank()) return defaultTags
        val list = raw.split(LINE).filter { it.isNotBlank() }.mapNotNull { row ->
            val p = row.split(SEP)
            if (p.size < 2) null else Tag(p[0], p[1].toLongOrNull()?.toInt() ?: 0xFFC8462F.toInt())
        }
        return list.ifEmpty { defaultTags }
    }

    fun saveTags(list: List<Tag>) {
        Prefs.put("lineTags", list.joinToString(LINE) { "${it.name}$SEP${it.argb.toLong()}" })
    }

    // 划线：key = 书 + 章 + 行号 → 标签下标
    private fun markKey(bookId: String, chapter: Int, line: Int) = "$bookId$MARK_SEP$chapter$MARK_SEP$line"

    fun highlightMap(): Map<String, Int> =
        Prefs.get("lineMarks", "").split(LINE).filter { it.isNotBlank() }.mapNotNull { row ->
            val p = row.split(SEP)
            if (p.size < 2) null else p[0] to (p[1].toIntOrNull() ?: 0)
        }.toMap()

    fun highlightTag(bookId: String, chapter: Int, line: Int): Int? {
        val m = highlightMap()
        m[markKey(bookId, chapter, line)]?.let { return it }
        // 只划了这一行里的一小段也算划了：报同一行的标签色
        val prefix = markKey(bookId, chapter, line) + MARK_SEP
        return m.entries.firstOrNull { it.key.startsWith(prefix) }?.value
    }

    /** 划在一行里的某一段（自由选字时只划选中的那几个字） */
    data class HlSeg(val chapter: Int, val line: Int, val from: Int, val to: Int, val tagIndex: Int)

    /** 某一段划线在存盘里的 key：书␂章␂行␂起␂止；老数据只有前三段＝整行 */
    private fun segKey(bookId: String, chapter: Int, line: Int, from: Int, to: Int) =
        "$bookId$MARK_SEP$chapter$MARK_SEP$line$MARK_SEP$from$MARK_SEP$to"

    /** 一本书某章里所有划线段（没有起止的老数据按「整行」返回 from=0,to=-1） */
    fun segsOf(bookId: String, chapter: Int): List<HlSeg> = rowsOf()
        .filter { it.first.startsWith("$bookId$MARK_SEP$chapter$MARK_SEP") }
        .mapNotNull { (k, v, _) ->
            val p = k.split(MARK_SEP)
            val ln = p.getOrNull(2)?.toIntOrNull() ?: return@mapNotNull null
            HlSeg(
                chapter = chapter, line = ln, tagIndex = v,
                from = p.getOrNull(3)?.toIntOrNull() ?: 0,
                to = p.getOrNull(4)?.toIntOrNull() ?: -1
            )
        }

    /**
     * 给一段选区打标：选中跨了几行就按行拆成几条，每行只覆盖选中的那几个字。
     * 同一行上原有的划线先清掉再写，所以「再划一次」等于改颜色。
     * segs 里每项是 (页内行号对应章内行号, 起始字, 结束字)。
     */
    fun setHighlightRange(
        bookId: String, chapter: Int,
        segs: List<Triple<Int, Int, Int>>,
        tagIndex: Int?, snippet: String? = null
    ) {
        val snip = (snippet ?: "").replace(SEP, " ").replace(LINE, " ").replace(MARK_SEP, " ").take(60)
        val hitLines = segs.map { it.first }.toSet()
        // 老数据（整行划线）也一并清掉，避免同一行两套并存
        val rows = rowsOf().filterNot { (k, _, _) ->
            val p = k.split(MARK_SEP)
            if (p.size < 3 || p[0] != bookId) false
            else (p[1].toIntOrNull() ?: -1) == chapter && (p[2].toIntOrNull() ?: -1) in hitLines
        }.toMutableList()
        if (tagIndex != null) {
            segs.forEach { (ln, from, to) ->
                rows += Triple(segKey(bookId, chapter, ln, from, to), tagIndex, snip)
            }
        }
        Prefs.put("lineMarks", rows.joinToString(LINE) { "${it.first}$SEP${it.second}$SEP${it.third}" })
        hlVersion++
    }

    /** 划线条目：章号、行号、标签下标、当时那行字的前 60 字 */
    data class Hl(val chapter: Int, val line: Int, val tagIndex: Int, val snippet: String)

    /** 一行一条：key\u0001标签\u0001原句；原句可缺（老数据只有两段） */
    private fun rowsOf(): List<Triple<String, Int, String>> =
        Prefs.get("lineMarks", "").split(LINE).filter { it.isNotBlank() }.mapNotNull { row ->
            val p = row.split(SEP)
            if (p.size < 2) null
            else Triple(p[0], p[1].toIntOrNull() ?: 0, p.getOrNull(2) ?: "")
        }

    /** 一本书里所有划线，按章、行排序 */
    fun highlightsOf(bookId: String): List<Hl> = rowsOf()
        .filter { it.first.startsWith("$bookId$MARK_SEP") }
        .mapNotNull { (k, v, s) ->
            val p = k.split(MARK_SEP)
            if (p.size < 3) null
            else Hl(p[1].toIntOrNull() ?: 0, p[2].toIntOrNull() ?: 0, v, s)
        }
        .sortedWith(compareBy({ it.chapter }, { it.line }))

    fun setHighlight(bookId: String, chapter: Int, line: Int, tagIndex: Int?, snippet: String? = null) {
        val k = markKey(bookId, chapter, line)
        val old = rowsOf().firstOrNull { it.first == k }?.third ?: ""
        val snip = (snippet ?: old).replace(SEP, " ").replace(LINE, " ").take(60)
        val rows = rowsOf().filterNot { it.first == k }.toMutableList()
        if (tagIndex != null) rows += Triple(k, tagIndex, snip)
        Prefs.put("lineMarks", rows.joinToString(LINE) { "${it.first}$SEP${it.second}$SEP${it.third}" })
        hlVersion++
    }

    fun lineCountOfBook(bookId: String): Int =
        highlightMap().keys.count { it.startsWith("$bookId$MARK_SEP") }

    /** 全部书一共划了多少段，给「清空全部标注」报数 */
    fun highlightCount(): Int = highlightMap().size

    /** 一键清空所有划线（不分书） */
    fun clearAllHighlights() {
        val n = highlightCount()
        Prefs.put("lineMarks", "")
        hlVersion++
        AppLog.i("mark", "清空全部划线，共 $n 段")
    }

    // 渲染缓存要知道划线变过没有：变了就 +1，旧位图自动作废
    var hlVersion by mutableStateOf(0)

    // 替换净化规则变过没有：落规则 / 切总开关后 +1，阅读页当前章据此重排
    var ruleVersion by mutableStateOf(0)

    // ───────────────────────── 字典词条 ─────────────────────────
    data class Word(val word: String, val mean: String)

    /** 已下载到本地的一个词库包：元信息存 Prefs，条目落盘 dict/<id>.json */
    data class DictPack(
        val id: String,
        val name: String,
        val count: Int,
        val sizeBytes: Long,
        val importedAt: Long
    )

    fun words(): List<Word> =
        Prefs.get("wordBook", "").split(LINE).filter { it.isNotBlank() }.mapNotNull { row ->
            val p = row.split(SEP)
            if (p.size < 2) null else Word(p[0], p[1])
        }

    fun saveWords(list: List<Word>) {
        Prefs.put("wordBook", list.joinToString(LINE) { "${escLine(it.word)}$SEP${escLine(it.mean)}" })
    }

    fun dictPacks(): List<DictPack> =
        Prefs.get("dictPacks", "").split(LINE).filter { it.isNotBlank() }.mapNotNull { row ->
            val p = row.split(SEP)
            if (p.size < 5) null else DictPack(
                unescLine(p[0]), unescLine(p[1]),
                p[2].toIntOrNull() ?: 0, p[3].toLongOrNull() ?: 0L, p[4].toLongOrNull() ?: 0L
            )
        }

    private fun saveDictPacks(list: List<DictPack>) {
        Prefs.put(
            "dictPacks", list.joinToString(LINE) {
                "${escLine(it.id)}$SEP${escLine(it.name)}$SEP${it.count}$SEP${it.sizeBytes}$SEP${it.importedAt}"
            }
        )
    }

    private fun dictRel(id: String): String = "dict/$id.json"

    private fun jsonStr(v: String): String =
        buildString {
            append('"')
            v.forEach { c ->
                when (c) {
                    '"' -> append("\\\"")
                    '\\' -> append("\\\\")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(c)
                }
            }
            append('"')
        }

    /** 解析导入的词库文本：JSON 数组 [{"w","m"}]（兼容 word/mean 键），或每行「词,释义」/「词\t释义」 */
    fun parseDictText(text: String): List<Word> {
        val t = text.trim()
        if (t.startsWith("[")) {
            return runCatching {
                val arr = importJson.parseToJsonElement(t) as JsonArray
                arr.mapNotNull { el ->
                    val o = el as? JsonObject ?: return@mapNotNull null
                    val w = o["w"]?.jsonPrimitive?.content ?: o["word"]?.jsonPrimitive?.content
                    val m = o["m"]?.jsonPrimitive?.content ?: o["mean"]?.jsonPrimitive?.content
                    if (w.isNullOrBlank()) null else Word(w.trim(), (m ?: "").trim())
                }
            }.getOrDefault(emptyList())
        }
        return t.split(LINE).mapNotNull { line ->
            val p = line.trim().split(Regex("[,\t]"), 2)
            if (p.size < 2 || p[0].isBlank()) null else Word(p[0].trim(), p[1].trim())
        }
    }

    /** 导入一个本地词库包：条目落盘 dict/<id>.json，元信息入清单；返回是否成功 */
    fun importDictPack(name: String, entries: List<Word>): Boolean =
        writeDictPack("dict-${nowMillis()}", name, entries)

    /** 从内置目录安装的词包：id 用 catalog 约定值，便于后续按 id 删除 / 比对 */
    fun installDictPack(id: String, name: String, entries: List<Word>): Boolean =
        writeDictPack(id, name, entries)

    private fun writeDictPack(id: String, name: String, entries: List<Word>): Boolean {
        if (entries.isEmpty()) return false
        val body = buildString {
            append("[")
            entries.forEachIndexed { i, w ->
                if (i > 0) append(",")
                append("{\"w\":").append(jsonStr(w.word)).append(",\"m\":").append(jsonStr(w.mean)).append("}")
            }
            append("]")
        }
        val bytes = body.toByteArray(Charsets.UTF_8)
        if (!fsWriteBytes(dictRel(id), bytes)) return false
        val list = dictPacks().toMutableList()
        list.removeAll { it.id == id }
        list += DictPack(id, name.ifBlank { "词库 ${entries.size} 条" }, entries.size, bytes.size.toLong(), nowMillis())
        saveDictPacks(list)
        ruleVersion++
        AppLog.i("dict", "安装词库 $name ${entries.size} 条")
        return true
    }

    /** 删除一个本地词库包：删条目文件并从清单移除 */
    fun deleteDictPack(id: String) {
        fsDelete(dictRel(id))
        saveDictPacks(dictPacks().filter { it.id != id })
        ruleVersion++
        AppLog.i("dict", "删除词库 $id")
    }

    /** 读某个词库包的条目；文件损坏或缺失返回空列表 */
    fun dictPackWords(id: String): List<Word> {
        val raw = fsRead(dictRel(id)) ?: return emptyList()
        return runCatching {
            val arr = importJson.parseToJsonElement(raw) as JsonArray
            arr.mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                val w = o["w"]?.jsonPrimitive?.content ?: return@mapNotNull null
                Word(w, o["m"]?.jsonPrimitive?.content ?: "")
            }
        }.getOrDefault(emptyList())
    }

    /** 所有已下载词库的条目（个人词条优先于词库条目） */
    fun allDictWords(): List<Word> = dictPacks().flatMap { dictPackWords(it.id) }

    /** 长按取词：在这一行里按「最长优先」找个人词条 / 已下载词库认得的词 */
    fun lookupIn(line: String, charIndex: Int): Pair<String, String?> {        val text = line.trim()
        if (text.isEmpty()) return "" to null
        val mine = words()
        val dict = allDictWords()
        if (mine.isEmpty() && dict.isEmpty()) return "" to null
        val i = charIndex.coerceIn(0, text.lastIndex)
        for (len in 4 downTo 1) {
            for (start in (i - len + 1)..i) {
                if (start < 0 || start + len > text.length) continue
                val cand = text.substring(start, start + len)
                mine.firstOrNull { it.word == cand }?.let { return it.word to it.mean }
                dict.firstOrNull { it.word == cand }?.let { return it.word to it.mean }
            }
        }
        return "" to null
    }

    /** 阅读页长按查本地：先整段精确匹配个人词条/词库，再在段内最长优先找一个认得的词；命中返回 词→释义，否则空 */
    fun lookupLocal(text: String): Pair<String, String?> {
        val t = text.trim()
        if (t.isEmpty()) return "" to null
        val mine = words()
        val dict = allDictWords()
        mine.firstOrNull { it.word == t }?.let { return it.word to it.mean }
        dict.firstOrNull { it.word == t }?.let { return it.word to it.mean }
        return lookupIn(t, 0)
    }

    /** 内置离线词包目录：成品 JSON 由 tools/dict/convert_dict.py 转好，托管在本仓库 dict/，jsDelivr 分发 */
    fun dictCatalog(): List<DictCatalog> = listOf(
        DictCatalog(
            "zh-common", "汉语常用词", "常用字、高频成语与词语释义", "1.0",
            "https://cdn.jsdelivr.net/gh/getMyDream01/-@main/dict/zh-common.json",
            6735427, 53139, "MIT", "zh",
            source = "mapull/chinese-dictionary",
            sourceUrl = "https://github.com/mapull/chinese-dictionary",
            licenseUrl = "https://opensource.org/licenses/MIT"
        ),
        DictCatalog(
            "en-zh", "英汉词典", "英文单词与中文释义（常用词优先）", "1.0",
            "https://cdn.jsdelivr.net/gh/getMyDream01/-@main/dict/en-zh.json",
            3339354, 50000, "CC-BY-4.0", "en",
            source = "skywind3000/ECDICT",
            sourceUrl = "https://github.com/b40yd/ECDICT",
            licenseUrl = "https://creativecommons.org/licenses/by/4.0/"
        ),
        DictCatalog(
            "zh-ci", "常用词语", "双字 / 三字常用词释义（第三方整理，仅供学习参考）", "1.0",
            "https://cdn.jsdelivr.net/gh/getMyDream01/-@main/dict/zh-ci.json",
            11702322, 209138, "MIT", "zh",
            source = "pwxcoo/chinese-xinhua",
            sourceUrl = "https://github.com/pwxcoo/chinese-xinhua",
            licenseUrl = "https://github.com/pwxcoo/chinese-xinhua/blob/master/LICENSE"
        )
    )

    /** 某目录词包是否已安装；已装返回对应包元信息，否则 null */
    fun dictInstalled(id: String): DictPack? = dictPacks().firstOrNull { it.id == id }
}

/** 内置目录里的一个离线词包：成品 JSON 由离线脚本转好后托管到 CDN，App 只下载成品 */
data class DictCatalog(
    val id: String,
    val name: String,
    val desc: String,
    val version: String,
    val url: String,
    val sizeBytes: Long,
    val entryCount: Int,
    val license: String,
    val lang: String,
    val source: String = "",
    val sourceUrl: String = "",
    val licenseUrl: String = ""
)

enum class DictDlPhase { IDLE, DOWNLOADING, INSTALLING, FAILED, INSTALLED }

/** 单个词包的下载 / 安装进度与结果，Compose 直接观察 */
data class DictDlState(
    val phase: DictDlPhase = DictDlPhase.IDLE,
    val bytes: Long = 0,
    val total: Long = 0,
    val error: String? = null
)

/** 离线词包下载安装的单例状态：协程后台下载，进度回写可观察 map，不堆进页面大闭包 */
object DictDl {
    private val states = androidx.compose.runtime.mutableStateMapOf<String, DictDlState>()

    fun state(id: String): DictDlState = states[id] ?: DictDlState()

    suspend fun install(cat: DictCatalog): Boolean {
        if (cat.url.isBlank()) {
            states[cat.id] = DictDlState(DictDlPhase.FAILED, error = "词包地址未配置")
            return false
        }
        val tmp = "dict/_dl_${cat.id}.json"
        states[cat.id] = DictDlState(DictDlPhase.DOWNLOADING, total = cat.sizeBytes)
        val bytes = try {
            downloadUrlToFile(cat.url, tmp) { b, t ->
                states[cat.id] = DictDlState(
                    DictDlPhase.DOWNLOADING, b, if (t > 0) t else cat.sizeBytes
                )
            }
        } catch (t: Throwable) {
            AppLog.i("dict", "下载词包异常 ${t.message ?: t::class.simpleName}")
            null
        }
        if (bytes == null || bytes <= 0) {
            fsDelete(tmp)
            states[cat.id] = DictDlState(DictDlPhase.FAILED, error = "下载失败，请检查网络后重试")
            return false
        }
        states[cat.id] = DictDlState(DictDlPhase.INSTALLING, bytes, cat.sizeBytes)
        val entries = Regu.parseDictText(fsRead(tmp) ?: "")
        if (entries.isEmpty()) {
            fsDelete(tmp)
            states[cat.id] = DictDlState(DictDlPhase.FAILED, error = "词包解析为空，文件可能损坏")
            return false
        }
        val ok = Regu.installDictPack(cat.id, cat.name, entries)
        fsDelete(tmp)
        states[cat.id] = if (ok) DictDlState(DictDlPhase.INSTALLED)
        else DictDlState(DictDlPhase.FAILED, error = "词包写入失败")
        return ok
    }

    fun remove(id: String) {
        Regu.deleteDictPack(id)
        states.remove(id)
    }
}
