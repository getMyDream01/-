package com.king.novels


import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 「我的 → 规则」这一组背后的东西：替换净化、TXT 目录规则、字典词条、划线标签与划线本身。
 *
 * 全部存在 Prefs 里，一条记录一行、字段之间用 \u0001 隔开——不用 JSON，
 * 手写解析十来行就够，坏一条也只会坏那一行，不会整组读不出来。
 */
object Regu {

    private const val SEP = "\u0001"
    private const val LINE = "\n"
    private const val MARK_SEP = "\u0002"

    // ───────────────────────── 替换净化 ─────────────────────────
    data class ReRule(val regex: String, val repl: String, val on: Boolean)

    fun replaceRules(): List<ReRule> =
        Prefs.get("reRules", "").split(LINE).filter { it.isNotBlank() }.mapNotNull { row ->
            val p = row.split(SEP)
            if (p.size < 3) null else ReRule(p[0], p[1], p[2] == "1")
        }

    fun saveReplaceRules(list: List<ReRule>) {
        Prefs.put("reRules", list.joinToString(LINE) { "${it.regex}$SEP${it.repl}$SEP${if (it.on) "1" else "0"}" })
    }

    /** 正文过一遍启用的规则：正则写错的那条跳过，不影响别的规则 */
    fun purify(text: String): String {
        val rules = replaceRules()
        if (rules.isEmpty()) return text
        var s = text
        for (r in rules) {
            if (!r.on || r.regex.isBlank()) continue
            s = runCatching { s.replace(Regex(r.regex), r.repl) }.getOrDefault(s)
        }
        return s
    }

    /** 规则页里的「试一下」：返回替换前后的差多少字，看看这条到底动没动正文 */
    fun tryReplace(regex: String, repl: String, sample: String): Pair<String, Int> {
        if (regex.isBlank()) return sample to 0
        val out = runCatching { sample.replace(Regex(regex), repl) }.getOrDefault(sample)
        return out to (sample.length - out.length)
    }

    // ───────────────────────── TXT 目录规则 ─────────────────────────
    fun tocRules(): List<String> =
        Prefs.get("tocRules", "").split(LINE).map { it.trim() }.filter { it.isNotEmpty() }

    fun saveTocRules(list: List<String>) {
        Prefs.put("tocRules", list.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(LINE))
    }

    /** 用户自己写的章节标题正则：命中就当标题行，切章时优先于内置那几条 */
    fun isChapterHead(t: String): Boolean {
        val rules = tocRules()
        if (rules.isEmpty()) return false
        for (r in rules) {
            if (runCatching { Regex(r).matches(t) }.getOrDefault(false)) return true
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

    // ───────────────────────── 字典词条 ─────────────────────────
    data class Word(val word: String, val mean: String)

    fun words(): List<Word> =
        Prefs.get("wordBook", "").split(LINE).filter { it.isNotBlank() }.mapNotNull { row ->
            val p = row.split(SEP)
            if (p.size < 2) null else Word(p[0], p[1])
        }

    fun saveWords(list: List<Word>) {
        Prefs.put("wordBook", list.joinToString(LINE) { "${it.word}$SEP${it.mean}" })
    }

    /** 长按取词：在这一行里按「最长优先」找词表里认得的词，找不到就给单个字 */
    fun lookupIn(line: String, charIndex: Int): Pair<String, String?> {
        val text = line.trim()
        if (text.isEmpty()) return "" to null
        val words = words()
        if (words.isEmpty()) return "" to null
        val i = charIndex.coerceIn(0, text.lastIndex)
        for (len in 4 downTo 1) {
            for (start in (i - len + 1)..i) {
                if (start < 0 || start + len > text.length) continue
                val cand = text.substring(start, start + len)
                words.firstOrNull { it.word == cand }?.let { return it.word to it.mean }
            }
        }
        return "" to null
    }
}
