package com.litex.pro.sync

import com.litex.pro.domain.BrowserSnapshot

interface SyncService {
    suspend fun upload(snapshot: BrowserSnapshot): Result<Unit>
    suspend fun download(): Result<BrowserSnapshot?>
    suspend fun clear(): Result<Unit>
}

class DisabledSyncService : SyncService {
    override suspend fun upload(snapshot: BrowserSnapshot) = Result.success(Unit)
    override suspend fun download(): Result<BrowserSnapshot?> = Result.success(null)
    override suspend fun clear() = Result.success(Unit)
}
