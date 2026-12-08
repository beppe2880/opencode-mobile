package io.github.beppe2880.opencodemobile.feature.chat

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * Decoded images used recently, at most [maxCount] of them and [maxPixels] in total
 * ([pixels] measures one); the least recently used go first, the newest one always stays.
 */
internal class DecodedImages<K : Any, V : Any>(
    private val maxCount: Int,
    private val maxPixels: Long,
    private val pixels: (V) -> Long,
) {
    private val lock = SynchronizedObject()

    // Least recently used first: reads move an entry to the end, the head is evicted.
    private val images = LinkedHashMap<K, V>()
    private var kept = 0L

    fun get(key: K): V? = synchronized(lock) {
        images.remove(key)?.also { images[key] = it }
    }

    fun put(key: K, image: V) {
        synchronized(lock) {
            images.remove(key)?.let { kept -= pixels(it) }
            images[key] = image
            kept += pixels(image)
            while (images.size > 1 && (images.size > maxCount || kept > maxPixels)) {
                images.remove(images.keys.first())?.let { kept -= pixels(it) }
            }
        }
    }
}
