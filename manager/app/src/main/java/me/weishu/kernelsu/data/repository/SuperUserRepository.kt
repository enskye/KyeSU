package me.weishu.kernelsu.data.repository

import me.weishu.kernelsu.data.model.AppInfo

interface SuperUserRepository {
    suspend fun getAppList(recordedUids: Set<Int>?): Result<Pair<List<AppInfo>, List<Int>>>
    suspend fun refreshProfiles(currentApps: List<AppInfo>): Result<List<AppInfo>>
}
