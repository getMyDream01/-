package com.king.novels

/**
 * 极简运行日志：环形缓冲留在内存里，设置页可随时查看/清空/导出。
 * 只记关键事件（启动、加载失败、翻页耗时与帧率、接口异常），不做逐帧记录。
 */
object AppLog {
    private const val MAX = 800
    private val buf = ArrayList<String>(MAX)
    private val t0 = nowMillis()

    fun i(tag: String, msg: String) {
        val t = nowMillis() - t0
        val tenth = (t / 100).toInt()
        val line = "+${tenth / 10}.${tenth % 10}s  [$tag]  $msg"
        // 顺手打一份到标准输出：手机上就是 logcat（tag=System.out），
        // 排查时不用进 App 也能 adb logcat 看着
        println("DoubaoReader $line")
        synchronized(buf) {
            buf.add(line)
            while (buf.size > MAX) buf.removeAt(0)
        }
    }

    fun lines(): List<String> = synchronized(buf) { buf.toList() }

    fun dump(): String = synchronized(buf) {
        if (buf.isEmpty()) "还没有日志。" else buf.joinToString("\n")
    }

    fun clear() = synchronized(buf) { buf.clear() }

    /** 把当前日志写到 App 私有目录（log/app.log），返回是否写成功 */
    fun export(): Boolean = runCatching {
        fsWrite("log/app.log", dump())
    }.getOrDefault(false)
}

/**
 * 启动痕迹（log/boot.txt）：每启动一次重写一遍，走完全流程最后补一行 ready。
 * 上次那份没写 ready，就说明上次半路死了（原生崩溃这种抓不到 Java 栈的情况也能看出来）。
 */
object Boot {
    private const val REL = "log/boot.txt"
    var lastRun: String = ""
        private set

    fun begin(where: String = "") {
        lastRun = runCatching { fsRead(REL) }.getOrNull().orEmpty()
        runCatching { fsWrite(REL, "") }
        mark(if (where.isBlank()) "begin" else where)
    }

    fun mark(tag: String) {
        runCatching {
            val old = fsRead(REL).orEmpty()
            fsWrite(REL, old + "  +" + nowMillis() + "  " + tag + "\n")
        }
    }

    fun finished(): Boolean = lastRun.contains("ready")

    fun text(): String = runCatching { fsRead(REL) }.getOrNull().orEmpty()

    fun clear() { runCatching { fsWrite(REL, "") } }
}

/** 崩溃记录（log/crash.txt）：栈 + 当时走到哪一步 + 运行时日志尾巴 */
object Crash {
    private const val REL = "log/crash.txt"

    fun text(): String = runCatching { fsRead(REL) }.getOrNull().orEmpty()

    fun exists(): Boolean = text().isNotBlank()

    fun write(t: Throwable, where: String = "") {
        runCatching {
            val sb = StringBuilder()
            sb.append("time=").append(nowMillis()).append(" ").append(where).append("\n")
            sb.append(t.stackTraceToString().take(6000)).append("\n")
            var c = t.cause
            var depth = 0
            while (c != null && depth < 3) {
                sb.append("cause: ").append(c.stackTraceToString().take(2000)).append("\n")
                c = c.cause
                depth++
            }
            sb.append("---- 启动痕迹 ----\n").append(Boot.text().take(1200))
            sb.append("---- 运行时日志 ----\n").append(AppLog.dump().take(4000))
            fsWrite(REL, sb.toString().take(20000))
        }
    }

    fun clear() { runCatching { fsDelete(REL) } }
}
