package me.weishu.kernelsu.ui.util

import android.icu.text.Transliterator
import android.util.LruCache

object PinyinUtil {

    private val transliterator: Transliterator by lazy {
        Transliterator.getInstance("Han-Latin; Latin-ASCII; Lower")
    }

    // Bound both the number of short labels and the cost of long repository names.
    private val cache = object : LruCache<String, String>(64 * 1024) {
        override fun sizeOf(key: String, value: String) = 32 + key.length + value.length
    }

    fun toPinyin(input: String): String {
        cache[input]?.let { return it }
        return synchronized(transliterator) {
            cache[input] ?: transliterator.transliterate(input).replace(" ", "").also {
                cache.put(input, it)
            }
        }
    }
}
