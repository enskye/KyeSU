package me.weishu.kernelsu.ui.util

import android.os.Looper
import android.os.MessageQueue.OnFileDescriptorEventListener.EVENT_INPUT
import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import me.weishu.kernelsu.Natives
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal enum class AppRefresh { NONE, PACKAGES, POLICY }

internal data class AppChanges(val packageSeq: Int = 0, val generation: Long = 0) {
    fun requiredRefresh(scannedSeq: Int?, cachedGeneration: Long?): AppRefresh = when {
        scannedSeq != packageSeq -> AppRefresh.PACKAGES
        generation > (cachedGeneration ?: 0L) -> AppRefresh.POLICY
        else -> AppRefresh.NONE
    }
}

internal object PackageEvents {
    private val pending = MutableStateFlow(AppChanges())
    val changes = pending.asStateFlow()
    val sequence: Int get() = changes.value.packageSeq

    // The shared inventory is also consumed by WebUI when Superuser is closed.
    private var packages: EventSource? = null

    fun start() {
        if (packages != null) return
        val fd = Natives.getPackageEventFd()
        if (fd < 0) return
        val source = EventSource(fd, Int.SIZE_BYTES, { seq ->
            pending.update { it.copy(packageSeq = seq.toInt()) }
        }, { packages = null })
        packages = source
        source.start(readInitial = true)
    }

    fun watchPolicy(generation: Long): Closeable? {
        val fd = Natives.getUidPolicyEventFd(generation)
        if (fd < 0) return null
        return EventSource(fd, Long.SIZE_BYTES, { value ->
            pending.update { it.copy(generation = value) }
        }).also { it.start(readInitial = false) }
    }

    // Both kernel fds report their latest counter, so no event queue or polling thread is needed.
    private class EventSource(
        raw: Int,
        size: Int,
        private val publish: (Long) -> Unit,
        private val onClosed: () -> Unit = {},
    ) : Closeable {
        private val descriptor = ParcelFileDescriptor.adoptFd(raw)
        private val fd = descriptor.fileDescriptor
        private val queue = Looper.getMainLooper().queue
        private val buffer = ByteBuffer.allocate(size).order(ByteOrder.nativeOrder())
        private var closed = false

        fun start(readInitial: Boolean) {
            try {
                Os.fcntlInt(fd, OsConstants.F_SETFL, OsConstants.O_NONBLOCK)
                // The package fd starts at the current sequence; policy fds replay
                // changes since the supplied snapshot through their first POLLIN.
                if (readInitial && !readCounter()) return close()
                queue.addOnFileDescriptorEventListener(fd, EVENT_INPUT) { _, events ->
                    if (events and EVENT_INPUT != 0 && readCounter()) {
                        EVENT_INPUT
                    } else {
                        close()
                        0
                    }
                }
            } catch (_: ErrnoException) {
                close()
            }
        }

        private fun readCounter(): Boolean {
            while (true) {
                try {
                    if (Os.read(fd, buffer.array(), 0, buffer.capacity()) != buffer.capacity()) return false
                    publish(if (buffer.capacity() == Int.SIZE_BYTES) buffer.getInt(0).toLong() else buffer.getLong(0))
                    return true
                } catch (e: ErrnoException) {
                    if (e.errno != OsConstants.EINTR) return e.errno == OsConstants.EAGAIN
                }
            }
        }

        override fun close() {
            if (closed) return
            closed = true
            queue.removeOnFileDescriptorEventListener(fd)
            descriptor.close()
            onClosed()
        }
    }
}
