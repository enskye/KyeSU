package me.weishu.kernelsu.ui.viewmodel

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import me.weishu.kernelsu.getKernelVersion
import me.weishu.kernelsu.ui.util.getAvailablePartitions
import me.weishu.kernelsu.ui.util.getCurrentKmi
import me.weishu.kernelsu.ui.util.getDefaultPartition
import me.weishu.kernelsu.ui.util.getSlotSuffix
import me.weishu.kernelsu.ui.util.isAbDevice
import me.weishu.kernelsu.ui.util.rootAvailable

internal data class InstallInfo(
    val currentKmi: String,
    val partitions: List<String>,
    val defaultPartition: String,
    val rootAvailable: Boolean,
    val isAbDevice: Boolean,
    val isGkiDevice: Boolean,
    val activeSlot: String,
    val inactiveSlot: String,
)

internal class InstallViewModel : ViewModel() {
    private var pending: Deferred<InstallInfo>? = null
    var ready: InstallInfo? = null
        private set

    private var rootState: Boolean? = null

    fun invalidate() {
        pending?.cancel()
        pending = null
        ready = null
    }

    fun preload(hasRoot: Boolean? = rootState) {
        if (rootState == hasRoot && pending?.isCancelled == false) return
        invalidate()
        rootState = hasRoot
        pending = viewModelScope.async(Dispatchers.IO) {
            val ab = isAbDevice()
            InstallInfo(
                getCurrentKmi(), getAvailablePartitions(), getDefaultPartition(),
                rootAvailable(), ab, getKernelVersion().isGKI(),
                getSlotSuffix(false), if (ab) getSlotSuffix(true) else "",
            )
        }
    }

    suspend fun prepare(): InstallInfo {
        ready?.let { return it }
        if (pending == null || pending?.isCancelled == true) preload()
        val load = checkNotNull(pending)
        return load.await().also { if (pending === load) ready = it }
    }
}

// Home and Install have separate navigation entry owners.
@Composable
internal fun installViewModel(): InstallViewModel =
    viewModel(viewModelStoreOwner = LocalActivity.current as ComponentActivity)
