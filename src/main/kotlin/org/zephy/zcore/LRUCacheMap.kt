package org.zephy.zcore

class LRUCacheMap<K, V>(private val capacity: Int) : LinkedHashMap<K, V>(capacity, 0.75f, true) {
    fun has(key: K): Boolean = containsKey(key)

    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > capacity
}
