package com.example.engine

import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.UUID

sealed interface ScanProgressState {
    object Idle : ScanProgressState
    data class Scanning(
        val currentFolder: String,
        val scannedCount: Long,
        val scannedSize: Long,
        val progress: Float
    ) : ScanProgressState
    data class Completed(
        val items: List<StorageItem>,
        val totalSize: Long,
        val totalCount: Long,
        val junkSize: Long,
        val duplicateGroups: Map<String, List<StorageItem>>
    ) : ScanProgressState
    data class Error(val message: String) : ScanProgressState
}

object StorageScanner {
    private const val TAG = "StorageScanner"

    // Scan directories
    private fun getTargetDirectories(): List<File> {
        val root = Environment.getExternalStorageDirectory()
        val standardDirs = listOf(
            Environment.DIRECTORY_DOWNLOADS,
            Environment.DIRECTORY_PICTURES,
            Environment.DIRECTORY_DCIM,
            Environment.DIRECTORY_MUSIC,
            Environment.DIRECTORY_MOVIES,
            Environment.DIRECTORY_DOCUMENTS
        )
        return standardDirs.map { File(root, it) }.filter { it.exists() && it.isDirectory } + listOf(root)
    }

    suspend fun scan(context: Context, exclusions: List<String>): Flow<ScanProgressState> = flow {
        emit(ScanProgressState.Scanning("Initializing scanner...", 0, 0, 0f))

        try {
            val rootDirs = getTargetDirectories()
            val allFiles = mutableListOf<File>()
            val scannedFolders = mutableSetOf<File>()

            // Fast discover files
            var fileCount = 0L
            var totalSize = 0L

            for (rootDir in rootDirs) {
                if (exclusions.any { rootDir.absolutePath.startsWith(it) }) continue
                
                val stack = java.util.Stack<File>()
                stack.push(rootDir)

                while (!stack.isEmpty()) {
                    val current = stack.pop()
                    if (exclusions.any { current.absolutePath.startsWith(it) }) continue

                    val files = current.listFiles()
                    if (files != null) {
                        if (files.isEmpty() && current != rootDir) {
                            // Empty folder
                            allFiles.add(current)
                        } else {
                            for (f in files) {
                                if (exclusions.any { f.absolutePath.startsWith(it) }) continue
                                if (f.isDirectory) {
                                    stack.push(f)
                                } else {
                                    allFiles.add(f)
                                    fileCount++
                                    totalSize += f.length()
                                    
                                    if (fileCount % 200 == 0L) {
                                        emit(ScanProgressState.Scanning(
                                            currentFolder = current.name,
                                            scannedCount = fileCount,
                                            scannedSize = totalSize,
                                            progress = 0.3f // discovery phase
                                        ))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Now, analyze files in-depth
            val scannedItems = mutableListOf<StorageItem>()
            val sizeToFilesMap = mutableMapOf<Long, MutableList<File>>()

            val totalDiscoveryCount = allFiles.size.toFloat()
            var processedCount = 0L

            for (file in allFiles) {
                processedCount++
                val isDirectory = file.isDirectory
                val path = file.absolutePath
                val size = if (isDirectory) 0L else file.length()
                val name = file.name
                val lastModified = file.lastModified()

                val category = determineCategory(file)
                val mimeType = getMimeType(file)

                // Track candidates for duplicates
                if (!isDirectory && size > 0) {
                    val list = sizeToFilesMap.getOrPut(size) { mutableListOf() }
                    list.add(file)
                }

                val item = StorageItem(
                    id = UUID.nameUUIDFromBytes(path.toByteArray()).toString(),
                    name = name,
                    path = path,
                    size = size,
                    mimeType = mimeType,
                    category = category,
                    lastModified = lastModified,
                    isScreenshot = isScreenshot(file),
                    isForgottenDownload = isForgottenDownload(file),
                    isSafeToClean = isSafeToClean(category, file),
                    cleanReason = getCleanReason(category, file)
                )
                scannedItems.add(item)

                if (processedCount % 100 == 0L) {
                    val progress = 0.3f + (processedCount / totalDiscoveryCount) * 0.5f
                    emit(ScanProgressState.Scanning(
                        currentFolder = file.parentFile?.name ?: "",
                        scannedCount = processedCount,
                        scannedSize = scannedItems.sumOf { it.size },
                        progress = progress
                    ))
                }
            }

            // Process duplicates (using hash for matching sizes)
            emit(ScanProgressState.Scanning("Analyzing duplicate files...", processedCount, totalSize, 0.85f))
            
            val duplicateGroups = mutableMapOf<String, MutableList<StorageItem>>()
            val updatedItems = scannedItems.map { item ->
                val file = File(item.path)
                if (file.exists() && !file.isDirectory) {
                    val sameSizeFiles = sizeToFilesMap[item.size] ?: emptyList()
                    if (sameSizeFiles.size > 1) {
                        // Compute quick hash
                        val hash = getFileHash(file)
                        if (hash != null) {
                            val list = duplicateGroups.getOrPut(hash) { mutableListOf() }
                            list.add(item)
                            item.copy(isDuplicate = true, duplicateGroupId = hash)
                        } else {
                            item
                        }
                    } else {
                        item
                    }
                } else {
                    item
                }
            }

            // Keep only groups that actually have more than 1 item
            val filteredDuplicateGroups = duplicateGroups.filter { it.value.size > 1 }

            // Mark duplicates properly in final items list
            val finalItems = updatedItems.map { item ->
                if (item.duplicateGroupId != null && filteredDuplicateGroups.containsKey(item.duplicateGroupId)) {
                    item.copy(isDuplicate = true)
                } else {
                    item.copy(isDuplicate = false, duplicateGroupId = null)
                }
            }

            val finalJunkSize = finalItems.filter { it.category.isJunkCategory }.sumOf { it.size }

            emit(ScanProgressState.Completed(
                items = finalItems,
                totalSize = finalItems.sumOf { it.size },
                totalCount = finalItems.size.toLong(),
                junkSize = finalJunkSize,
                duplicateGroups = filteredDuplicateGroups.mapValues { entry -> 
                    finalItems.filter { it.duplicateGroupId == entry.key }
                }
            ))

        } catch (e: Exception) {
            Log.e(TAG, "Scan failed", e)
            emit(ScanProgressState.Error(e.localizedMessage ?: "Unknown error occurred during scan"))
        }
    }.flowOn(Dispatchers.IO)

    private fun determineCategory(file: File): StorageCategory {
        if (file.isDirectory) {
            val name = file.name.lowercase()
            return when {
                file.listFiles()?.isEmpty() == true -> StorageCategory.EMPTY_FOLDERS
                name == "cache" || name.endsWith("cache") -> StorageCategory.CACHE
                name == "thumbnails" || name == ".thumbnails" -> StorageCategory.THUMBNAILS
                name == "temp" || name == "tmp" -> StorageCategory.TEMP_FILES
                else -> StorageCategory.LARGE_DIRECTORIES
            }
        }

        val path = file.absolutePath.lowercase()
        val extension = file.extension.lowercase()

        // Cache checking
        if (path.contains("/cache/") || path.contains("/.cache/")) return StorageCategory.CACHE
        if (path.contains("/thumbnails/") || path.contains("/.thumbnails/")) return StorageCategory.THUMBNAILS

        // Check path and extension
        return when {
            path.contains("/download/") || path.contains("/downloads/") -> StorageCategory.DOWNLOADS
            listOf("jpg", "jpeg", "png", "webp", "heic", "gif").contains(extension) -> StorageCategory.PICTURES
            listOf("mp4", "mkv", "avi", "mov", "webm", "3gp").contains(extension) -> StorageCategory.VIDEOS
            listOf("mp3", "wav", "flac", "ogg", "m4a", "aac").contains(extension) -> StorageCategory.AUDIO
            listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "epub", "rtf").contains(extension) -> StorageCategory.DOCUMENTS
            extension == "apk" -> StorageCategory.APKS
            listOf("zip", "rar", "7z", "tar", "gz", "bz2").contains(extension) -> StorageCategory.ARCHIVES
            file.length() == 0L -> StorageCategory.EMPTY_FILES
            extension == "log" || extension == "crash" -> StorageCategory.CRASH_LOGS
            listOf("tmp", "temp").contains(extension) -> StorageCategory.TEMP_FILES
            else -> StorageCategory.DOCUMENTS // default to documents for text files or others
        }
    }

    private fun getMimeType(file: File): String {
        val ext = file.extension.lowercase()
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/x-wav"
            "pdf" -> "application/pdf"
            "apk" -> "application/vnd.android.package-archive"
            "zip" -> "application/zip"
            "rar" -> "application/x-rar-compressed"
            "log" -> "text/plain"
            "txt" -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    private fun isScreenshot(file: File): Boolean {
        val path = file.absolutePath.lowercase()
        return path.contains("screenshot") || file.name.lowercase().contains("screenshot")
    }

    private fun isForgottenDownload(file: File): Boolean {
        val path = file.absolutePath.lowercase()
        val isDownload = path.contains("/download/") || path.contains("/downloads/")
        val ageDays = (System.currentTimeMillis() - file.lastModified()) / (1000 * 60 * 60 * 24)
        return isDownload && ageDays > 30
    }

    private fun isSafeToClean(category: StorageCategory, file: File): Boolean {
        return category.isJunkCategory || isForgottenDownload(file) || file.name.endsWith(".tmp") || file.length() == 0L
    }

    private fun getCleanReason(category: StorageCategory, file: File): String? {
        if (category.isJunkCategory) {
            return when (category) {
                StorageCategory.EMPTY_FOLDERS -> "Empty directory containing no functional files."
                StorageCategory.EMPTY_FILES -> "Empty file of size 0 bytes. Safe to remove."
                StorageCategory.TEMP_FILES -> "Temporary cache file created during app execution."
                StorageCategory.CRASH_LOGS -> "System or application crash log. Safe to delete."
                StorageCategory.THUMBNAILS -> "Regeneratable system gallery thumbnail."
                StorageCategory.CACHE -> "Application cached temporary data."
                StorageCategory.RESIDUAL -> "Residual folder left behind by uninstalled application."
                StorageCategory.APKS -> "Already compiled Android package installer."
                else -> "Unnecessary cached item."
            }
        }
        if (isForgottenDownload(file)) {
            return "Forgotten download folder item, older than 30 days."
        }
        return null
    }

    private fun getFileHash(file: File): String? {
        return try {
            val digest = MessageDigest.getInstance("MD5")
            val fis = FileInputStream(file)
            val buffer = ByteArray(8192)
            var bytesRead: Int
            // Read first 1MB only for rapid hash verification on large files
            var totalBytesRead = 0
            val maxBytesToHash = 1024 * 1024 // 1MB
            
            while (fis.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
                totalBytesRead += bytesRead
                if (totalBytesRead >= maxBytesToHash) break
            }
            fis.close()
            
            val hashBytes = digest.digest()
            val sb = java.lang.StringBuilder()
            for (b in hashBytes) {
                sb.append(String.format("%02x", b))
            }
            sb.toString()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to compute hash for ${file.name}", e)
            null
        }
    }
}
