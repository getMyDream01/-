package com.king.novels

/**
 * 书指纹：解析/缓存按「身份 + 大小 + 修改时间」校验。文件被外部替换、损坏或解析口径升级后，
 * 旧缓存自动判失效。key 是这三项的摘要，平台侧计算好回传。
 *
 * 口径对齐 Lumi `BookFingerprint`（util/cache/ReaderCacheStore.kt）：
 * content uri 身份 = authority:documentId；文件路径身份 = 规范路径；reliable 表示身份/大小是否可取到。
 */
data class BookFingerprint(
    val identity: String,
    val size: Long,
    val lastModified: Long,
    val reliable: Boolean,
    val key: String
)

/** 按位置（私有文件路径或 SAF content uri）解析指纹；取不到身份时 reliable=false，上层不读写元数据缓存 */
expect fun resolveBookFingerprint(location: String): BookFingerprint

/**
 * 读命名空间元数据缓存。信封内带版本号与指纹四项，任一不匹配（或 payload 为空）即判失效并删除，返回 null。
 * namespace 由调用方给（如 "epub_metadata" / "epub_chapter_v" / "page_index_v"）。
 */
expect fun cacheReadMeta(namespace: String, fp: BookFingerprint): String?

/** 写命名空间元数据缓存；指纹不可靠（reliable=false）时不写，返回 false */
expect fun cacheWriteMeta(namespace: String, fp: BookFingerprint, payloadJson: String): Boolean

/** 按原始位置失效对应缓存（镜像书 + 各命名空间元数据），不影响仍在占用的会话镜像 */
expect fun cacheInvalidate(location: String)

/** 清空可丢弃的阅读器缓存（保留进程占用中的会话镜像） */
expect fun cacheClear()

/**
 * 带权重的内存 LRU（对齐 Lumi `WeightedLruCache`）。access 顺序由 LinkedHashMap accessOrder 维护，
 * 超出 maxWeight 时从最久未用开始淘汰；weigh 返回每条目的权重（字节数或条目规模）。
 */
class WeightedLruCache<K, V>(
    private val maxWeight: Long,
    private val weigh: (V) -> Long
) : Map<K, V> {
    private val backingMap = object : LinkedHashMap<K, V>(8, 0.75f, true) {}
    private var weight = 0L

    @Synchronized
    override operator fun get(key: K): V? = backingMap[key]

    override val entries: Set<Map.Entry<K, V>>
        @Synchronized get() = LinkedHashMap(backingMap).entries

    override val keys: Set<K>
        @Synchronized get() = LinkedHashSet(backingMap.keys)

    override val size: Int
        @Synchronized get() = backingMap.size

    override val values: Collection<V>
        @Synchronized get() = ArrayList(backingMap.values)

    @Synchronized
    override fun containsKey(key: K): Boolean = backingMap.containsKey(key)

    @Synchronized
    override fun containsValue(value: V): Boolean = backingMap.containsValue(value)

    @Synchronized
    override fun isEmpty(): Boolean = backingMap.isEmpty()

    @Synchronized
    fun put(key: K, value: V) {
        backingMap.put(key, value)?.let { weight -= weigh(it).coerceAtLeast(0L) }
        weight += weigh(value).coerceAtLeast(0L)
        val iterator = backingMap.entries.iterator()
        while (weight > maxWeight && backingMap.size > 1 && iterator.hasNext()) {
            val eldest = iterator.next()
            weight -= weigh(eldest.value).coerceAtLeast(0L)
            iterator.remove()
        }
    }

    @Synchronized
    fun remove(key: K) {
        backingMap.remove(key)?.let { weight -= weigh(it).coerceAtLeast(0L) }
    }

    @Synchronized
    fun clear() {
        backingMap.clear()
        weight = 0L
    }
}
