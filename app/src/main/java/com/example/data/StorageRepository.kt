package com.example.data

import kotlinx.coroutines.flow.Flow

class StorageRepository(private val database: StorageDatabase) {

    private val recycleBinDao = database.recycleBinDao()
    private val exclusionDao = database.exclusionDao()
    private val scanHistoryDao = database.scanHistoryDao()

    // --- Recycle Bin ---
    val recycleBinItems: Flow<List<RecycleBinItem>> = recycleBinDao.getAllItemsFlow()

    suspend fun getRecycleBinItemsList(): List<RecycleBinItem> {
        return recycleBinDao.getAllItems()
    }

    suspend fun insertRecycleBinItem(item: RecycleBinItem): Long {
        return recycleBinDao.insert(item)
    }

    suspend fun deleteRecycleBinItem(item: RecycleBinItem) {
        recycleBinDao.delete(item)
    }

    suspend fun deleteRecycleBinItemById(id: Int) {
        recycleBinDao.deleteById(id)
    }

    suspend fun clearRecycleBin() {
        recycleBinDao.deleteAll()
    }

    // --- Exclusions ---
    val exclusions: Flow<List<Exclusion>> = exclusionDao.getAllFlow()

    suspend fun getExclusionsList(): List<Exclusion> {
        return exclusionDao.getAll()
    }

    suspend fun addExclusion(path: String) {
        exclusionDao.insert(Exclusion(path))
    }

    suspend fun removeExclusion(path: String) {
        exclusionDao.deleteByPath(path)
    }

    // --- Scan History ---
    val scanHistories: Flow<List<ScanHistory>> = scanHistoryDao.getAllFlow()

    suspend fun getRecentScanHistories(): List<ScanHistory> {
        return scanHistoryDao.getRecent()
    }

    suspend fun insertScanHistory(totalSize: Long, totalCount: Long, cleanedSize: Long): Long {
        return scanHistoryDao.insert(
            ScanHistory(
                totalScannedSize = totalSize,
                totalScannedCount = totalCount,
                cleanedSize = cleanedSize
            )
        )
    }
}
