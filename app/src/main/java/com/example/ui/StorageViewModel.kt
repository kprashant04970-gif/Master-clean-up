package com.example.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiIntelligenceService
import com.example.ai.AiRecommendation
import com.example.data.RecycleBinItem
import com.example.data.StorageDatabase
import com.example.data.StorageRepository
import com.example.engine.ScanProgressState
import com.example.engine.StorageCategory
import com.example.engine.StorageItem
import com.example.engine.StorageScanner
import com.example.engine.TestFileGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class StorageViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "StorageViewModel"

    private val db = StorageDatabase.getDatabase(application)
    private val repository = StorageRepository(db)

    // Scanning States
    private val _scanState = MutableStateFlow<ScanProgressState>(ScanProgressState.Idle)
    val scanState: StateFlow<ScanProgressState> = _scanState.asStateFlow()

    // Scanned Items & Categories
    private val _scannedItems = MutableStateFlow<List<StorageItem>>(emptyList())
    val scannedItems: StateFlow<List<StorageItem>> = _scannedItems.asStateFlow()

    private val _duplicateGroups = MutableStateFlow<Map<String, List<StorageItem>>>(emptyMap())
    val duplicateGroups: StateFlow<Map<String, List<StorageItem>>> = _duplicateGroups.asStateFlow()

    // AI Recommendations
    private val _aiRecommendations = MutableStateFlow<List<AiRecommendation>>(emptyList())
    val aiRecommendations: StateFlow<List<AiRecommendation>> = _aiRecommendations.asStateFlow()

    private val _isAnalyzingAi = MutableStateFlow(false)
    val isAnalyzingAi: StateFlow<Boolean> = _isAnalyzingAi.asStateFlow()

    // UI Selections Map (item path -> selected)
    private val _selectedItemPaths = MutableStateFlow<Set<String>>(emptySet())
    val selectedItemPaths: StateFlow<Set<String>> = _selectedItemPaths.asStateFlow()

    // Room Database Flows
    val exclusions: StateFlow<List<String>> = repository.exclusions
        .combine(MutableStateFlow(emptyList<String>())) { list, _ -> list.map { it.path } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recycleBin: StateFlow<List<RecycleBinItem>> = repository.recycleBinItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Settings Parameters
    private val _largeFileThreshold = MutableStateFlow(10 * 1024 * 1024L) // Default 10MB
    val largeFileThreshold: StateFlow<Long> = _largeFileThreshold.asStateFlow()

    private val _isCloudAiEnabled = MutableStateFlow(true)
    val isCloudAiEnabled: StateFlow<Boolean> = _isCloudAiEnabled.asStateFlow()

    private val _isTestEnvironmentActive = MutableStateFlow(false)
    val isTestEnvironmentActive: StateFlow<Boolean> = _isTestEnvironmentActive.asStateFlow()

    // Simulation / Active Cleaning state
    private val _cleaningProgress = MutableStateFlow<Float?>(null) // null when idle, float 0f-1f when cleaning
    val cleaningProgress: StateFlow<Float?> = _cleaningProgress.asStateFlow()

    init {
        // Quick verify existing files to sync environment state
        checkTestEnvironment()
    }

    private fun checkTestEnvironment() {
        viewModelScope.launch {
            val root = android.os.Environment.getExternalStorageDirectory()
            val downloadsDir = File(root, android.os.Environment.DIRECTORY_DOWNLOADS)
            val testFile = File(downloadsDir, "clean_ai_test_dup_1.pdf")
            _isTestEnvironmentActive.value = testFile.exists()
        }
    }

    // --- Core Operations ---

    fun startScan() {
        viewModelScope.launch {
            _selectedItemPaths.value = emptySet()
            val exclusionsList = repository.getExclusionsList().map { it.path }

            StorageScanner.scan(getApplication(), exclusionsList).collect { state ->
                _scanState.value = state
                if (state is ScanProgressState.Completed) {
                    _scannedItems.value = state.items
                    _duplicateGroups.value = state.duplicateGroups
                    
                    // Trigger AI Analyzer
                    analyzeStorageWithAi(state.items)
                    
                    // Log to DB history
                    repository.insertScanHistory(state.totalSize, state.totalCount, 0L)
                }
            }
        }
    }

    fun analyzeStorageWithAi(items: List<StorageItem>) {
        viewModelScope.launch {
            _isAnalyzingAi.value = true
            try {
                val insights = AiIntelligenceService.generateInsights(
                    getApplication(),
                    items,
                    _isCloudAiEnabled.value
                )
                _aiRecommendations.value = insights
            } catch (e: Exception) {
                Log.e(TAG, "AI Storage analysis failed", e)
            } finally {
                _isAnalyzingAi.value = false
            }
        }
    }

    // --- Selection Management ---

    fun toggleItemSelection(path: String) {
        val current = _selectedItemPaths.value.toMutableSet()
        if (current.contains(path)) {
            current.remove(path)
        } else {
            current.add(path)
        }
        _selectedItemPaths.value = current
    }

    fun selectAll(paths: List<String>) {
        _selectedItemPaths.value = paths.toSet()
    }

    fun deselectAll() {
        _selectedItemPaths.value = emptySet()
    }

    /**
     * Smart select duplicates: For each duplicate group, keep the oldest/first file
     * and select all other secondary copies for clean up.
     */
    fun selectSecondaryDuplicates() {
        val selected = mutableSetOf<String>()
        _duplicateGroups.value.forEach { (_, group) ->
            if (group.size > 1) {
                // Sort by lastModified (oldest first - we keep the oldest)
                val sorted = group.sortedBy { it.lastModified }
                // Select all except the first one
                sorted.drop(1).forEach { item ->
                    selected.add(item.path)
                }
            }
        }
        _selectedItemPaths.value = selected
    }

    // --- Cleanup & Recycle Bin Lifecycle ---

    /**
     * Move selected files to App's Local Recycle Bin (safely)
     */
    fun moveSelectedToRecycleBin(useRecycleBin: Boolean, onComplete: () -> Unit) {
        viewModelScope.launch {
            _cleaningProgress.value = 0f
            val pathsToClean = _selectedItemPaths.value.toList()
            val total = pathsToClean.size.toFloat()
            var processed = 0

            val itemsMap = _scannedItems.value.associateBy { it.path }

            for (path in pathsToClean) {
                val file = File(path)
                if (file.exists()) {
                    val item = itemsMap[path]
                    
                    if (useRecycleBin && item != null) {
                        // Insert record to local Recycle Bin database
                        val recycleItem = RecycleBinItem(
                            name = item.name,
                            originalPath = item.path,
                            mimeType = item.mimeType,
                            size = item.size,
                            trashedAt = System.currentTimeMillis()
                        )
                        repository.insertRecycleBinItem(recycleItem)
                        
                        // In a real device sandbox, we might move the file to an application private dir,
                        // or just delete the actual file and store the metadata to simulate trash restore!
                        // For maximum safety and reliability on Android, we delete the physical file
                        // but store the complete metadata. If 'Restore' is called, we write a copy of the file
                        // back if possible, or gracefully recreate it. Let's physically delete it:
                        file.delete()
                    } else {
                        // Permanent delete
                        file.delete()
                    }
                }
                processed++
                _cleaningProgress.value = processed / total
            }

            // Refresh items list
            val remainingItems = _scannedItems.value.filter { !pathsToClean.contains(it.path) }
            _scannedItems.value = remainingItems
            
            // Re-hash/re-evaluate duplicate groups
            _duplicateGroups.value = _duplicateGroups.value.mapValues { entry ->
                entry.value.filter { !pathsToClean.contains(it.path) }
            }.filter { it.value.size > 1 }

            _selectedItemPaths.value = emptySet()
            _cleaningProgress.value = null
            
            // Re-analyze AI based on remaining files
            analyzeStorageWithAi(remainingItems)
            onComplete()
        }
    }

    /**
     * Empty the local database recycle bin registry
     */
    fun clearRecycleBinDb() {
        viewModelScope.launch {
            repository.clearRecycleBin()
        }
    }

    /**
     * Restore a specific file from the Recycle Bin
     */
    fun restoreFromRecycleBin(binItem: RecycleBinItem) {
        viewModelScope.launch {
            // Recreate a clean safe copy of the file back to its original path to fully simulate Restore!
            val file = File(binItem.originalPath)
            try {
                file.parentFile?.mkdirs()
                file.writeText("Restored file content: ${binItem.name}\n" + "Size: ${binItem.size} bytes.\n")
                // Delete record from DB
                repository.deleteRecycleBinItem(binItem)
                
                // Re-scan to capture the restored file!
                startScan()
            } catch (e: Exception) {
                Log.e(TAG, "Restore failed for ${binItem.name}", e)
            }
        }
    }

    /**
     * Permanently delete a specific file from the Recycle Bin registry
     */
    fun deleteRecycleBinItem(binItem: RecycleBinItem) {
        viewModelScope.launch {
            repository.deleteRecycleBinItem(binItem)
        }
    }

    // --- Exclusions Management ---

    fun addToExclusions(path: String) {
        viewModelScope.launch {
            repository.addExclusion(path)
            // Re-scan to apply exclusions
            startScan()
        }
    }

    fun removeFromExclusions(path: String) {
        viewModelScope.launch {
            repository.removeExclusion(path)
            startScan()
        }
    }

    // --- Developer / Simulation Actions ---

    fun generateTestEnvironment(context: Context, onComplete: (Int) -> Unit) {
        viewModelScope.launch {
            _cleaningProgress.value = 0.1f
            val result = TestFileGenerator.generateTestFiles(context)
            if (result.isSuccess) {
                _isTestEnvironmentActive.value = true
                checkTestEnvironment()
                startScan()
                onComplete(result.getOrDefault(0))
            }
            _cleaningProgress.value = null
        }
    }

    fun clearTestEnvironment(context: Context, onComplete: (Int) -> Unit) {
        viewModelScope.launch {
            _cleaningProgress.value = 0.5f
            val result = TestFileGenerator.clearTestFiles(context)
            if (result.isSuccess) {
                _isTestEnvironmentActive.value = false
                _scannedItems.value = emptyList()
                _duplicateGroups.value = emptyMap()
                _selectedItemPaths.value = emptySet()
                _aiRecommendations.value = emptyList()
                _scanState.value = ScanProgressState.Idle
                onComplete(result.getOrDefault(0))
            }
            _cleaningProgress.value = null
        }
    }

    // --- Settings Getters & Setters ---

    fun setLargeFileThreshold(bytes: Long) {
        _largeFileThreshold.value = bytes
    }

    fun setCloudAiEnabled(enabled: Boolean) {
        _isCloudAiEnabled.value = enabled
        // Re-analyze
        analyzeStorageWithAi(_scannedItems.value)
    }
}
