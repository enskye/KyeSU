package me.weishu.kernelsu.ui.viewmodel

import java.text.Collator

internal const val RECENTLY_INSTALLED_WINDOW_MILLIS = 60 * 60 * 1000L

internal fun <T> recentlyInstalled(
    items: List<T>,
    nowMillis: Long = System.currentTimeMillis(),
    installedAt: (T) -> Long?,
    label: (T) -> String,
): List<T> {
    val cutoff = nowMillis - RECENTLY_INSTALLED_WINDOW_MILLIS
    return items.mapNotNull { item ->
        val time = installedAt(item) ?: return@mapNotNull null
        if (time in cutoff..nowMillis) item to time else null
    }.sortedWith(
        compareByDescending<Pair<T, Long>> { it.second }
            .thenBy(Collator.getInstance()) { label(it.first) }
    ).map { it.first }
}
