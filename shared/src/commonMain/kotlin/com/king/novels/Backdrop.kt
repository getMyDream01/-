package com.king.novels

/**
 * 内置纸样（素纸/青简/旧书/月白/松烟）自己的背景设置：改过的名字、日/夜底色、
 * 日/夜背景图、背景透明度。
 *
 * 为什么单独存：这些是「内置主题」，不能被删，但长按进去改的底色/图不能顺着
 * 全局设置漏到别的主题上去（以前就是一张 day.jpg 全主题共用，看着像背景图串了主题）。
 * 所以每套纸样一份，选中这套纸样时才把它那份推到当前设置里。
 */
object PaperLook {

    data class L(
        val name: String = "",
        val dayColor: String = "",
        val nightColor: String = "",
        val dayImg: String = "",
        val nightImg: String = "",
        val dim: String = ""
    ) {
        fun get(key: String): String = when (key) {
            "name" -> name
            "bgDayColor" -> dayColor
            "bgNightColor" -> nightColor
            "bgDay" -> dayImg
            "bgNight" -> nightImg
            "bgDim" -> dim
            else -> ""
        }
    }

    private const val KV = "\u0003"
    private const val PAI = "\u0005"

    private fun key(id: String) = "paperLook_$id"

    fun of(id: String): L {
        val raw = runCatching { Prefs.get(key(id), "") }.getOrDefault("")
        if (raw.isBlank()) return L()
        val m = HashMap<String, String>()
        raw.split(PAI).forEach { seg ->
            val p = seg.split(KV)
            if (p.size >= 2) m[p[0]] = p.drop(1).joinToString(KV)
        }
        return L(
            name = m["name"].orEmpty(),
            dayColor = m["bgDayColor"].orEmpty(),
            nightColor = m["bgNightColor"].orEmpty(),
            dayImg = m["bgDay"].orEmpty(),
            nightImg = m["bgNight"].orEmpty(),
            dim = m["bgDim"].orEmpty()
        )
    }

    /** 卡片/标题上显示的名字：改过名就用改过的 */
    fun nameOf(id: String): String = of(id).name.ifBlank { Papers.byId(id).name }

    fun patch(id: String, pairs: Map<String, String>) {
        val l = of(id)
        val m = linkedMapOf(
            "name" to l.name,
            "bgDayColor" to l.dayColor,
            "bgNightColor" to l.nightColor,
            "bgDay" to l.dayImg,
            "bgNight" to l.nightImg,
            "bgDim" to l.dim
        )
        m.putAll(pairs.filterKeys { it in m.keys })
        write(id, m)
        AppLog.i("paper", "纸样 $id 背景设置 → ${m["bgDayColor"]}/${m["bgNightColor"]} 图=${m["bgDay"].orEmpty().takeLast(24)}")
        // 正用着这套纸样就当场生效，改完不用退出去再点一遍
        if (Papers.id == id) push(id)
    }

    private fun write(id: String, m: Map<String, String>) {
        Prefs.put(key(id), m.entries.joinToString(PAI) { it.key + KV + it.value })
    }

    /**
     * 老版本把背景图存成全局一份（files/backgrounds/day.jpg|night.jpg），
     * 不管选哪套纸样都共用同一张图，看起来就是「背景图串到了别的主题」。
     * 第一次把某套纸样推成当前设置时，把这份老图收进这套纸样名下，之后全局不再挂图。
     */
    private fun adoptLegacy(id: String): L {
        val adopted = runCatching { Prefs.get("legacyBgAdopted", "") }.getOrDefault("")
        if (adopted.isNotBlank()) return of(id)
        val gd = runCatching { Prefs.get("bgDay", "") }.getOrDefault("")
        val gn = runCatching { Prefs.get("bgNight", "") }.getOrDefault("")
        if (gd.isBlank() && gn.isBlank()) return of(id)
        val l = of(id)
        val m = linkedMapOf(
            "name" to l.name,
            "bgDayColor" to l.dayColor,
            "bgNightColor" to l.nightColor,
            "bgDay" to if (l.dayImg.isBlank()) gd else l.dayImg,
            "bgNight" to if (l.nightImg.isBlank()) gn else l.nightImg,
            "bgDim" to if (l.dim.isBlank())
                runCatching { Prefs.get("bgDim", "") }.getOrDefault("") else l.dim
        )
        write(id, m)
        Prefs.put("legacyBgAdopted", id)
        AppLog.i("paper", "老的全局背景图收进纸样 $id：${gd.takeLast(24)} / ${gn.takeLast(24)}")
        return of(id)
    }

    /** 恢复出厂：名字、底色、背景图、透明度全部清掉 */
    fun reset(id: String) {
        Prefs.put(key(id), "")
        if (Papers.id == id) push(id)
        AppLog.i("paper", "纸样 $id 背景恢复默认")
    }

    /** 把这套纸样那份设置推成「当前生效」的设置（选纸样 / 长按改色时调） */
    fun push(id: String) {
        val l = adoptLegacy(id)
        Prefs.put("bgDay", l.dayImg)
        Prefs.put("bgNight", l.nightImg)
        Prefs.put("bgGreen", "")
        Prefs.put("bgSepia", "")
        Prefs.put("bgDayColor", l.dayColor)
        Prefs.put("bgNightColor", l.nightColor)
        Prefs.put("bgDim", l.dim.ifBlank { "0" })
        SettingsBus.bump()
    }

    /** 最近用过的颜色（取色面板下面那排小圆点） */
    fun recent(): List<String> =
        runCatching { Prefs.get("recentColors", "") }.getOrDefault("")
            .split(",").map { it.trim() }.filter { it.startsWith("#") }

    fun remember(c: String) {
        val list = (listOf(c) + recent()).distinct().take(10)
        Prefs.put("recentColors", list.joinToString(","))
    }
}
