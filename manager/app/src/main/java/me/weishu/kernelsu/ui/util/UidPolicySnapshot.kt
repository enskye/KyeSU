package me.weishu.kernelsu.ui.util

import me.weishu.kernelsu.Natives

internal class UidPolicySnapshot(data: LongArray) {
    val generation = data[0]
    private val managerAppId = data[1].toInt()
    private val defaultUmount = data[2] != 0L
    // Keep both grant and umount bits when comparing generations.
    private val flags = buildMap {
        for (i in 3 until data.size) put((data[i] ushr 2).toInt(), (data[i] and 3L).toInt())
    }
    val recordedUids get() = flags.keys

    fun shouldUmount(uid: Int): Boolean {
        if (uid % 100000 == managerAppId) return false
        return flags[uid]?.let { it and 1 != 0 } ?: defaultUmount
    }

    fun changedProfiles(previous: UidPolicySnapshot): MutableSet<Int> {
        val changed = mutableSetOf<Int>()
        for ((uid, bits) in flags) if (previous.flags[uid] != bits) changed.add(uid)
        for (uid in previous.recordedUids) if (uid !in flags) changed.add(uid)
        return changed
    }

    companion object {
        fun read() = Natives.getUidPolicySnapshot()?.let(::UidPolicySnapshot)
    }
}
