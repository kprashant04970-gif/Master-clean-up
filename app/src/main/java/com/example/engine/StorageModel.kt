package com.example.engine

enum class StorageCategory(val displayName: String, val isJunkCategory: Boolean) {
    DOWNLOADS("Downloads", false),
    PICTURES("Pictures", false),
    VIDEOS("Videos", false),
    AUDIO("Audio", false),
    DOCUMENTS("Documents", false),
    APKS("APKs", true),
    ARCHIVES("Archives", false),
    EMPTY_FOLDERS("Empty Folders", true),
    EMPTY_FILES("Empty Files", true),
    TEMP_FILES("Temporary Files", true),
    CRASH_LOGS("Crash Logs", true),
    THUMBNAILS("Thumbnail Cache", true),
    CACHE("User Cache", true),
    RESIDUAL("Residual Folders", true),
    LARGE_DIRECTORIES("Large Directories", false)
}

data class StorageItem(
    val id: String, // can be a unique UUID or the file path
    val name: String,
    val path: String,
    val size: Long,
    val mimeType: String,
    val category: StorageCategory,
    val lastModified: Long,
    val isDuplicate: Boolean = false,
    val duplicateGroupId: String? = null, // MD5 or SHA-256 hash or other duplicate ID
    val isBlurry: Boolean = false, // for media intelligence
    val isScreenshot: Boolean = false, // for old screenshots identification
    val isForgottenDownload: Boolean = false, // older than 30 days downloads
    val isSafeToClean: Boolean = false,
    val cleanReason: String? = null,
    val confidence: Float = 1.0f // AI confidence level
) {
    val extension: String
        get() = name.substringAfterLast('.', "").lowercase()

    val formattedSize: String
        get() = formatSize(size)

    companion object {
        fun formatSize(bytes: Long): String {
            if (bytes <= 0) return "0 B"
            val units = arrayOf("B", "KB", "MB", "GB", "TB")
            val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
            val finalGroups = digitGroups.coerceAtMost(units.size - 1)
            return String.format("%.2f %s", bytes / Math.pow(1024.0, finalGroups.toDouble()), units[finalGroups])
        }
    }
}
