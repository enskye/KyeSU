package me.weishu.kernelsu.ui.viewmodel

import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Collections
import java.util.IdentityHashMap
import java.util.Locale
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.data.repository.SettingsRepository
import me.weishu.kernelsu.data.repository.SettingsRepositoryImpl
import me.weishu.kernelsu.data.repository.SuperUserRepository
import me.weishu.kernelsu.data.repository.SuperUserRepositoryImpl
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.component.SearchStatus
import me.weishu.kernelsu.ui.screen.superuser.GroupedApps
import me.weishu.kernelsu.ui.screen.superuser.SuperUserUiState
import me.weishu.kernelsu.ui.util.AppChanges
import me.weishu.kernelsu.ui.util.AppRefresh
import me.weishu.kernelsu.ui.util.PackageEvents
import me.weishu.kernelsu.ui.util.PinyinUtil
import me.weishu.kernelsu.ui.util.UidPolicySnapshot
import me.weishu.kernelsu.ui.util.ownerNameForUid
import me.weishu.kernelsu.ui.util.pickPrimary


enum class AppSortType {
    NAME, PACKAGE_NAME, INSTALL_TIME, UPDATE_TIME;

    companion object {
        fun fromOrdinal(ordinal: Int): AppSortType =
            entries.getOrElse(ordinal) { NAME }
    }
}

data class AppSortConfig(
    val sortType: AppSortType = AppSortType.NAME,
    val reversed: Boolean = false,
) {
    fun toInt(): Int = sortType.ordinal * 2 + if (reversed) 1 else 0

    fun withType(type: AppSortType): AppSortConfig = copy(sortType = type)
    fun toggleReversed(): AppSortConfig = copy(reversed = !reversed)

    companion object {
        fun fromInt(value: Int): AppSortConfig = AppSortConfig(
            sortType = AppSortType.fromOrdinal(value / 2),
            reversed = value % 2 != 0,
        )
    }
}

internal fun buildRecentlyInstalledGroups(
    groups: List<GroupedApps>,
    nowMillis: Long = System.currentTimeMillis(),
): List<GroupedApps> = recentlyInstalled(
    groups, nowMillis,
    installedAt = { group -> group.apps.maxOfOrNull { it.packageInfo.firstInstallTime } },
    label = { it.primary.label },
)

class SuperUserViewModel(
    private val repo: SuperUserRepository = SuperUserRepositoryImpl(),
    private val settingsRepo: SettingsRepository = SettingsRepositoryImpl()
) : ViewModel() {

    companion object {
        private const val TAG = "SuperUserViewModel"

        private val appsLock = Any()
        private var cachedApps: List<AppInfo> = emptyList()
        private var cachedUserIds: List<Int> = emptyList()
        private data class AppListSnapshot(
            val apps: List<AppInfo>,
            val userIds: List<Int>,
            val packageSeq: Int,
            val policy: UidPolicySnapshot?,
        )

        private var cachedPolicy: UidPolicySnapshot? = null
        private var cachedPackageSeq: Int? = null
        private var appListScan: Deferred<Result<AppListSnapshot>>? = null
        private val scanScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val groupedAppsLock = Any()
        private var cachedGroupedApps: List<GroupedApps> = emptyList()

        val apps: List<AppInfo>
            get() = synchronized(appsLock) { cachedApps }

        // One shared scan owns the cache. Events during a scan are coalesced
        // into a follow-up pass; no second repository scan can overlap it.
        private suspend fun scanApps(repo: SuperUserRepository): Result<AppListSnapshot> {
            while (true) {
                val packageSeq = PackageEvents.sequence
                val policy = UidPolicySnapshot.read()
                val (apps, ids) = repo.getAppList(policy?.recordedUids).getOrElse {
                    Log.e(TAG, "loadApps failed", it)
                    return Result.failure(it)
                }
                val snapshot = AppListSnapshot(apps, ids, packageSeq, policy)
                val published = synchronized(appsLock) {
                    if (PackageEvents.sequence != packageSeq) {
                        false
                    } else {
                        cachedApps = apps
                        cachedUserIds = ids
                        cachedPolicy = policy
                        cachedPackageSeq = packageSeq
                        true
                    }
                }
                if (published) return Result.success(snapshot)
            }
        }

        private suspend fun loadAppSnapshot(
            useCache: Boolean,
            repo: SuperUserRepository,
        ): Result<AppListSnapshot> {
            val scan = synchronized(appsLock) {
                val packageSeq = PackageEvents.sequence
                if (useCache && cachedPackageSeq == packageSeq) {
                    return Result.success(AppListSnapshot(cachedApps, cachedUserIds, packageSeq, cachedPolicy))
                }
                appListScan?.takeUnless { it.isCompleted } ?: scanScope.async {
                    scanApps(repo)
                }.also { appListScan = it }
            }
            return scan.await()
        }

        suspend fun loadApps(
            useCache: Boolean,
            repo: SuperUserRepository = SuperUserRepositoryImpl(),
        ): Result<Pair<List<AppInfo>, List<Int>>> =
            loadAppSnapshot(useCache, repo).map { it.apps to it.userIds }

        @JvmStatic
        fun getGroupedApp(uid: Int): GroupedApps? {
            return synchronized(groupedAppsLock) { cachedGroupedApps.find { it.uid == uid } }
        }
    }

    typealias AppInfo = me.weishu.kernelsu.data.model.AppInfo

    private val _uiState = MutableStateFlow(SuperUserUiState())
    val uiState: StateFlow<SuperUserUiState> = _uiState.asStateFlow()

    private val refreshMutex = Mutex()
    private val searchQuery = MutableStateFlow("")
    private var sortJob: Job? = null
    private var packageWatchJob: Job? = null
    private var scannedPackageSeq: Int? = null

    init {
        viewModelScope.launchSearchQueryCollector(searchQuery, ::applySearchText)
    }

    fun startPackageWatch() {
        if (packageWatchJob?.isActive == true) return
        PackageEvents.start()
        packageWatchJob = viewModelScope.launch {
            uiState.first { it.hasLoaded }
            val generation = synchronized(appsLock) { cachedPolicy?.generation } ?: 0L
            PackageEvents.watchPolicy(generation).use {
                PackageEvents.changes.collect { change ->
                    if (requiredRefresh(change) == AppRefresh.NONE) return@collect
                    // Batch a short burst without postponing updates indefinitely.
                    delay(32)
                    // Finish any started publication even if navigation stops the listener.
                    viewModelScope.launch {
                        when (requiredRefresh(PackageEvents.changes.value)) {
                            AppRefresh.PACKAGES -> fetchAppList(silent = true)
                            AppRefresh.POLICY -> refreshAppList()
                            AppRefresh.NONE -> Unit
                        }
                    }.join()
                }
            }
        }
    }

    private fun requiredRefresh(change: AppChanges): AppRefresh =
        change.requiredRefresh(scannedPackageSeq, synchronized(appsLock) { cachedPolicy?.generation })

    fun stopPackageWatch() {
        packageWatchJob?.cancel()
        packageWatchJob = null
    }

    fun initializePreferences() {
        _uiState.update {
            it.copy(
                showSystemApps = settingsRepo.superuserShowSystemApps,
                showOnlyPrimaryUserApps = settingsRepo.superuserShowOnlyPrimaryUserApps,
                sortConfig = AppSortConfig.fromInt(settingsRepo.superuserSortOption),
            )
        }
    }

    fun updateSortConfig(config: AppSortConfig): Job {
        settingsRepo.superuserSortOption = config.toInt()
        _uiState.update { it.copy(sortConfig = config) }
        sortJob?.cancel()
        return viewModelScope.launch {
            val current = _uiState.value.groupedApps
            if (current.isEmpty()) return@launch
            updateVisibleApps(current)
        }.also { sortJob = it }
    }

    private fun refilterVisibleApps(): Job = viewModelScope.launch {
        // Re-filter when a filter setting changes
        val grouped = withContext(Dispatchers.IO) {
            buildGroups(filterApps(apps), synchronized(appsLock) { cachedPolicy })
        }
        updateVisibleApps(grouped)
    }

    fun toggleShowSystemApps(): Job {
        val newValue = !_uiState.value.showSystemApps
        settingsRepo.superuserShowSystemApps = newValue
        _uiState.update { it.copy(showSystemApps = newValue) }
        return refilterVisibleApps()
    }

    fun toggleShowOnlyPrimaryUserApps(): Job {
        val newValue = !_uiState.value.showOnlyPrimaryUserApps
        settingsRepo.superuserShowOnlyPrimaryUserApps = newValue
        _uiState.update { it.copy(showOnlyPrimaryUserApps = newValue) }
        return refilterVisibleApps()
    }

    fun updateSearchStatus(status: SearchStatus) {
        val previous = _uiState.value.searchStatus
        _uiState.update { it.copy(searchStatus = status) }
        if (previous.searchText != status.searchText) {
            searchQuery.value = status.searchText
        }
    }

    fun updateSearchText(text: String) {
        updateSearchStatus(_uiState.value.searchStatus.copy(searchText = text))
    }

    private fun AppInfo.matchesSearch(text: String): Boolean =
        label.contains(text, ignoreCase = true) ||
            displayIdentifier.contains(text, ignoreCase = true) ||
            PinyinUtil.toPinyin(label).contains(text, ignoreCase = true)

    private fun filterSearchResults(groups: List<GroupedApps>, text: String): List<GroupedApps> {
        if (text.isEmpty()) return emptyList()

        return groups.mapNotNull { group ->
            val single = group.apps.singleOrNull()
            if (single != null) {
                if (!single.matchesSearch(text)) return@mapNotNull null
                return@mapNotNull group.copy(matchedIdentifiers = setOf(single.displayIdentifier))
            }

            val matches = linkedSetOf<String>()
            for (app in group.apps) {
                if (app.matchesSearch(text)) matches.add(app.displayIdentifier)
            }
            if (matches.isEmpty()) return@mapNotNull null

            // Keep the relative order within both parts of a shared UID group.
            val ordered = if (matches.size == group.apps.size) group.apps else buildList(group.apps.size) {
                group.apps.filterTo(this) { it.displayIdentifier in matches }
                group.apps.filterNotTo(this) { it.displayIdentifier in matches }
            }
            group.copy(apps = ordered, matchedIdentifiers = matches)
        }
    }

    private suspend fun applySearchText(text: String) {
        _uiState.update {
            it.copy(
                searchStatus = it.searchStatus.copy(
                    resultStatus = searchLoadingStatusFor(text)
                )
            )
        }

        if (text.isEmpty()) {
            _uiState.update { state ->
                state.copy(
                    searchResults = emptyList(),
                    searchStatus = state.searchStatus.copy(resultStatus = SearchStatus.ResultStatus.DEFAULT)
                )
            }
            return
        }

        val result = withContext(Dispatchers.IO) {
            filterSearchResults(_uiState.value.groupedApps, text)
        }

        _uiState.update {
            it.copy(
                searchResults = result,
                searchStatus = it.searchStatus.copy(resultStatus = searchResultStatusFor(text, result.isEmpty()))
            )
        }
    }

    private fun updateCachedGroupedApps(grouped: List<GroupedApps>) {
        synchronized(groupedAppsLock) {
            cachedGroupedApps = grouped
        }
    }

    private suspend fun updateVisibleApps(grouped: List<GroupedApps>, resort: Boolean = true) {
        val sortConfig = _uiState.value.sortConfig
        val searchText = _uiState.value.searchStatus.searchText
        val (sorted, searchResults, recentlyInstalledResults) = withContext(Dispatchers.IO) {
            val s = if (resort) sortGroups(grouped, sortConfig) else grouped
            Triple(s, filterSearchResults(s, searchText), buildRecentlyInstalledGroups(s))
        }
        _uiState.update {
            it.copy(
                groupedApps = sorted,
                recentlyInstalledResults = recentlyInstalledResults,
                searchResults = searchResults,
                searchStatus = it.searchStatus.copy(
                    resultStatus = searchResultStatusFor(searchText, searchResults.isEmpty())
                )
            )
        }
    }

    private fun filterApps(list: List<AppInfo>): List<AppInfo> {
        val currentState = _uiState.value

        return list.filter {
            if (it.packageName == ksuApp.packageName) return@filter false
            // UID 1053 is the single system-wide WebView zygote (primary user only).
            if (it.isWebViewZygote) return@filter true
            if (it.allowSu || it.hasCustomProfile) {
                return@filter true
            }
            val userFilter = !currentState.showOnlyPrimaryUserApps || it.uid / 100000 == 0
            val isSystemApp = it.packageInfo.applicationInfo!!.flags.and(ApplicationInfo.FLAG_SYSTEM) != 0
            val typeFilter = it.uid == 2000
                    || currentState.showSystemApps
                    || !isSystemApp
            userFilter && typeFilter
        }
    }

    private fun buildCachedGroups(apps: List<AppInfo>, policy: UidPolicySnapshot?): List<GroupedApps> {
        return buildGroups(apps.filter { it.packageName != ksuApp.packageName }, policy)
    }

    private fun buildGroups(apps: List<AppInfo>, policy: UidPolicySnapshot?): List<GroupedApps> {
        val collator = Collator.getInstance(Locale.getDefault())
        val comparator = compareBy<AppInfo> {
            when {
                it.allowSu -> 0
                it.hasCustomProfile -> 1
                else -> 2
            }
        }.thenBy(collator) { it.label }
        return apps.groupBy { it.uid }.map { (uid, list) ->
            val sorted = list.sortedWith(comparator)
            val primary = pickPrimary(sorted)
            val shouldUmount = policy?.shouldUmount(uid) ?: Natives.uidShouldUmount(uid)
            val ownerName = if (sorted.size > 1) ownerNameForUid(uid, sorted) else null

            GroupedApps(
                uid = uid,
                apps = sorted,
                primary = primary,
                anyAllowSu = sorted.any { it.allowSu },
                anyCustom = sorted.any { it.hasCustomProfile },
                shouldUmount = shouldUmount,
                ownerName = ownerName
            )
        }
    }

    // Derive visible groups from the already sorted, complete UID groups.
    // Identity membership avoids hashing AppInfo's potentially large profile.
    // Iterate UIDs in the original filtered order to preserve stable sort ties.
    private fun buildVisibleGroups(cached: List<GroupedApps>, apps: List<AppInfo>): List<GroupedApps> {
        val visible = filterApps(apps)
        val visibleSet = Collections.newSetFromMap(IdentityHashMap<AppInfo, Boolean>())
        visibleSet.addAll(visible)
        val byUid = cached.associateBy { it.uid }
        return visible.asSequence().map { it.uid }.distinct().map { uid ->
            val group = byUid.getValue(uid)
            if (group.apps.size == 1) {
                group
            } else {
                val subset = group.apps.filter { it in visibleSet }
                if (subset.size == group.apps.size) group else group.copy(
                    apps = subset,
                    primary = pickPrimary(subset),
                    anyAllowSu = subset.any { it.allowSu },
                    anyCustom = subset.any { it.hasCustomProfile },
                    ownerName = if (subset.size > 1) ownerNameForUid(uid, subset) else null,
                )
            }
        }.toList()
    }

    private fun groupRank(group: GroupedApps): Int = when {
        group.anyAllowSu -> 0
        group.anyCustom -> 1
        group.apps.size > 1 -> 2
        else -> 3
    }

    private fun sortGroups(groups: List<GroupedApps>, config: AppSortConfig): List<GroupedApps> {
        val collator = Collator.getInstance(Locale.getDefault())
        val base: Comparator<GroupedApps> = when (config.sortType) {
            AppSortType.PACKAGE_NAME -> compareBy { it.primary.displayIdentifier }
            AppSortType.INSTALL_TIME -> compareBy { it.primary.packageInfo.firstInstallTime }
            AppSortType.UPDATE_TIME -> compareBy { it.primary.packageInfo.lastUpdateTime }
            AppSortType.NAME -> Comparator { a, b -> collator.compare(a.primary.label, b.primary.label) }
        }
        val secondary = if (config.reversed) base.reversed() else base

        return groups.sortedWith(Comparator { a, b ->
            val ra = groupRank(a)
            val rb = groupRank(b)
            if (ra != rb) ra - rb else secondary.compare(a, b)
        })
    }

    suspend fun fetchAppList(silent: Boolean = false) {
        refreshMutex.withLock {
            if (silent && _uiState.value.hasLoaded && scannedPackageSeq == PackageEvents.sequence) return
            if (!silent) _uiState.update { it.copy(isRefreshing = true, error = null) }

            loadAppSnapshot(useCache = silent, repo = repo).onSuccess { snapshot ->
                val (cachedGroups, grouped) = withContext(Dispatchers.IO) {
                    val cached = buildCachedGroups(snapshot.apps, snapshot.policy)
                    cached to buildVisibleGroups(cached, snapshot.apps)
                }

                updateCachedGroupedApps(cachedGroups)
                updateVisibleApps(grouped)
                scannedPackageSeq = snapshot.packageSeq
                _uiState.update { it.copy(userIds = snapshot.userIds, isRefreshing = false, hasLoaded = true) }
            }.onFailure { e ->
                if (!silent) _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        hasLoaded = true,
                        error = e
                    )
                }
            }

        }
    }

    // Custom profile edits can leave the effective policy (and generation) unchanged.
    fun refreshProfile(uid: Int) = viewModelScope.launch { refreshAppList(uid) }

    private suspend fun refreshAppList(editedUid: Int? = null) {
        var needsScan = false
        refreshMutex.withLock {
            val (currentApps, packageSeq, previous) = synchronized(appsLock) {
                Triple(cachedApps, cachedPackageSeq, cachedPolicy)
            }
            if (packageSeq != scannedPackageSeq || packageSeq != PackageEvents.sequence || currentApps.isEmpty()) {
                needsScan = true
                return@withLock
            }
            if (editedUid == null && PackageEvents.changes.value.requiredRefresh(packageSeq, previous?.generation) == AppRefresh.NONE) return
            val policy = withContext(Dispatchers.IO) { UidPolicySnapshot.read() }
            if (editedUid == null && policy != null && previous?.generation == policy.generation) return
            val (updatedApps, cached, visible) = withContext(Dispatchers.IO) {
                val changed = if (policy != null && previous != null) {
                    policy.changedProfiles(previous)
                } else {
                    currentApps.mapTo(mutableSetOf()) { it.uid }
                }
                if (editedUid != null) changed.add(editedUid)
                val affected = currentApps.filter { it.uid in changed }
                val refreshed = if (affected.isEmpty()) emptyList() else {
                    repo.refreshProfiles(affected).getOrElse {
                        Log.e(TAG, "Profile refresh failed", it)
                        return@withContext null
                    }
                }
                val replacements = refreshed.iterator()
                val updated = currentApps.map { if (it.uid in changed) replacements.next() else it }
                val oldGroups = synchronized(groupedAppsLock) { cachedGroupedApps }
                val rebuilt = buildCachedGroups(refreshed, policy).associateBy { it.uid }
                val groups = oldGroups.map { group ->
                    rebuilt[group.uid] ?: run {
                        val umount = policy?.shouldUmount(group.uid) ?: group.shouldUmount
                        if (umount == group.shouldUmount) group else group.copy(shouldUmount = umount)
                    }
                }
                val filtered = buildVisibleGroups(groups, updated)
                val ordered = if (editedUid == null) filtered else {
                    // Preserve scroll position without sorting the whole list after a local edit.
                    val remaining = filtered.associateByTo(LinkedHashMap()) { it.uid }
                    buildList {
                        for (group in _uiState.value.groupedApps) remaining.remove(group.uid)?.let { add(it) }
                        addAll(remaining.values)
                    }
                }
                Triple(updated, groups, ordered)
            } ?: return
            synchronized(appsLock) {
                if (cachedApps !== currentApps || packageSeq != PackageEvents.sequence) {
                    needsScan = true
                } else {
                    cachedApps = updatedApps
                    cachedPolicy = policy
                }
            }
            if (needsScan) return@withLock
            updateCachedGroupedApps(cached)
            updateVisibleApps(visible, resort = editedUid == null)
        }
        if (needsScan) fetchAppList(silent = editedUid == null)
    }

    fun loadAppList(force: Boolean = false): Job = viewModelScope.launch {
        fetchAppList(silent = !force && _uiState.value.hasLoaded)
    }
}
