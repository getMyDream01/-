package com.king.novels

import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn

/**
 * 阅读统计：只存本地，跨设备不汇总。
 * - 每天累计阅读秒数（会话制，后台超过 5 分钟不计）
 * - 每章读到百分之几（用于估算累计阅读字数）
 */
object Stats {
    private const val DAYS_KEY = "stats.days.v1"
    private const val POS_KEY = "stats.pos.v1"

    fun today(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

    private fun dayMap(): MutableMap<String, Long> {
        val raw = Prefs.get(DAYS_KEY, "")
        val m = mutableMapOf<String, Long>()
        raw.split(';').filter { it.isNotBlank() }.forEach { row ->
            val p = row.split('|')
            if (p.size == 2) {
                val d = p[0].trim(); val s = p[1].trim().toLongOrNull()
                if (d.isNotEmpty() && s != null) m[d] = s
            }
        }
        return m
    }

    private fun saveDays(m: Map<String, Long>) {
        Prefs.put(DAYS_KEY, m.entries.joinToString(";") { "${it.key}|${it.value}" })
    }

    /** 每天的阅读秒数快照：热力图、月视图都从这份数据算 */
    fun allDays(): Map<String, Long> = dayMap()

    fun addSeconds(sec: Long) {
        if (sec <= 0) return
        val m = dayMap()
        val k = today().toString()
        m[k] = (m[k] ?: 0L) + sec
        saveDays(m)
    }

    /** 连续天数：今天或昨天有阅读即算起点 */
    fun streak(): Int {
        val m = dayMap()
        var d = today()
        if ((m[d.toString()] ?: 0L) <= 0) d = d.minus(1, DateTimeUnit.DAY)
        var n = 0
        while ((m[d.toString()] ?: 0L) > 0) {
            n++
            d = d.minus(1, DateTimeUnit.DAY)
        }
        return n
    }

    fun secondsOn(date: LocalDate): Long = dayMap()[date.toString()] ?: 0L

    /** 最近 7 天，按日期升序 */
    fun last7(): List<Pair<LocalDate, Long>> {
        val t = today()
        return (6 downTo 0).map { i ->
            val d = t.minus(i, DateTimeUnit.DAY)
            d to secondsOn(d)
        }
    }

    fun weekSeconds(): Long = last7().sumOf { it.second }

    fun weekBeforeSeconds(): Long {
        val t = today()
        return (13 downTo 7).sumOf { i -> secondsOn(t.minus(i, DateTimeUnit.DAY)) }
    }

    /** 上一个完整七天（今天往前第 8～14 天），给「本周比上周」用 */
    fun lastWeekSecondsAll(): Long = weekBeforeSeconds()

    /** 本月（从当月 1 号到今天）累计时长 */
    fun monthSecondsAll(): Long {
        val t = today()
        val m = dayMap()
        var sum = 0L
        var d = t
        while (d.monthNumber == t.monthNumber && d.year == t.year) {
            sum += m[d.toString()] ?: 0L
            d = try {
                d.minus(1, DateTimeUnit.DAY)
            } catch (e: Throwable) {
                break
            }
        }
        return sum
    }

    // 进度：novel \t index \t percent
    private fun posRows(): MutableList<Triple<String, Int, Float>> {
        val raw = Prefs.get(POS_KEY, "")
        val list = mutableListOf<Triple<String, Int, Float>>()
        raw.split(';').filter { it.isNotBlank() }.forEach { row ->
            val p = row.split('|')
            if (p.size == 3) {
                val n = p[0]; val i = p[1].toIntOrNull(); val f = p[2].toFloatOrNull()
                if (i != null && f != null) list.add(Triple(n, i, f))
            }
        }
        return list
    }

    fun setProgress(novel: String, index: Int, percent: Float) {
        val list = posRows()
        list.removeAll { it.first == novel && it.second == index }
        if (percent > 0f) list.add(Triple(novel, index, percent.coerceIn(0f, 1f)))
        Prefs.put(POS_KEY, list.joinToString(";") { "${it.first}|${it.second}|${it.third}" })
    }

    fun progressOf(novel: String, index: Int): Float? =
        posRows().firstOrNull { it.first == novel && it.second == index }?.third

    /** 估算累计阅读字数：各章字数 × 该章读到百分比 */
    fun cumulativeChars(novel: String, chapters: List<ChapterInfo>): Long {
        val rows = posRows().filter { it.first == novel }
        return rows.sumOf { (_, idx, pct) ->
            val c = chapters.firstOrNull { it.index == idx }?.chars ?: 0
            (c * pct).toLong()
        }
    }

    fun reset() {
        Prefs.put(DAYS_KEY, "")
        Prefs.put(POS_KEY, "")
    }
}
