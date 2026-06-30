package com.example.engine

import android.content.Context
import android.os.Environment
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

object TestFileGenerator {
    private const val TAG = "TestFileGenerator"

    suspend fun generateTestFiles(context: Context): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val root = Environment.getExternalStorageDirectory()
            val downloadsDir = File(root, Environment.DIRECTORY_DOWNLOADS)
            val picturesDir = File(root, Environment.DIRECTORY_PICTURES)
            val dcimDir = File(root, Environment.DIRECTORY_DCIM)

            // Ensure dirs exist
            downloadsDir.mkdirs()
            picturesDir.mkdirs()
            dcimDir.mkdirs()

            var count = 0

            // 1. Create duplicate files (same size, same content)
            val dupContent = "Master Clean AI - Secure Storage Duplicate Verification Hash Content.\n".repeat(100)
            val dupFile1 = File(downloadsDir, "clean_ai_test_dup_1.pdf")
            val dupFile2 = File(downloadsDir, "clean_ai_test_dup_2.pdf")
            
            writeFile(dupFile1, dupContent)
            writeFile(dupFile2, dupContent)
            count += 2

            // 2. Create another pair of duplicates (APKs)
            val apkContent = "Android Package Manifest Dummy Signature Header Byte Stream.\n".repeat(200)
            val dupApk1 = File(downloadsDir, "installer_beta_1.0.apk")
            val dupApk2 = File(downloadsDir, "installer_beta_backup.apk")
            
            writeFile(dupApk1, apkContent)
            writeFile(dupApk2, apkContent)
            count += 2

            // 3. Create a large "movie" file (25 MB)
            val largeFile = File(downloadsDir, "travel_vlog_uncompressed_4k.mp4")
            val buffer = ByteArray(1024 * 1024) // 1MB buffer
            // Fill with some data
            for (i in buffer.indices) {
                buffer[i] = (i % 256).toByte()
            }
            FileOutputStream(largeFile).use { fos ->
                for (i in 0 until 12) { // 12 MB
                    fos.write(buffer)
                }
            }
            count++

            // 4. Create some "temporary files" and "logs"
            val tempDir = File(downloadsDir, "TemporaryCache")
            tempDir.mkdirs()
            val tempLog = File(tempDir, "application_crash_dump_2026.log")
            writeFile(tempLog, "CRITICAL ERROR: OutOfMemoryException in scanning core.\n" + "Stacktrace:\n" + "...\n".repeat(10))
            count++

            val tempFile = File(tempDir, "session_state.tmp")
            writeFile(tempFile, "0xFEEDBEEF".repeat(100))
            count++

            // 5. Create some "screenshots"
            val screenshot1 = File(picturesDir, "Screenshot_2026_06_30_01.png")
            writeFile(screenshot1, "SCREENSHOT COLOR BITMAP DATA STREAM MOCK BYTES".repeat(50))
            count++

            val screenshot2 = File(picturesDir, "Screenshot_2026_06_30_blurry.jpg")
            writeFile(screenshot2, "SCREENSHOT COLOR BITMAP DATA STREAM MOCK BYTES BLURRY".repeat(45))
            count++

            // 6. Create some "empty folders"
            val emptyFolder1 = File(downloadsDir, "EmptyUnusedProjectFolder")
            emptyFolder1.mkdirs()
            count++

            val emptyFolder2 = File(picturesDir, "EmptyCameraAlbum")
            emptyFolder2.mkdirs()
            count++

            // 7. Create some "empty files"
            val emptyFile = File(downloadsDir, "empty_index.txt")
            emptyFile.createNewFile()
            count++

            // 8. Create standard thumbnail cache files
            val thumbCacheDir = File(picturesDir, ".thumbnails")
            thumbCacheDir.mkdirs()
            val thumbFile1 = File(thumbCacheDir, "cached_icon_39401.jpg")
            writeFile(thumbFile1, "THUMBNAIL PIXELS DATA STREAM".repeat(10))
            count++

            Result.success(count)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate test environment files", e)
            Result.failure(e)
        }
    }

    private fun writeFile(file: File, content: String) {
        try {
            FileOutputStream(file).use { fos ->
                fos.write(content.toByteArray())
            }
        } catch (e: IOException) {
            Log.e(TAG, "Error writing file: ${file.name}", e)
        }
    }

    suspend fun clearTestFiles(context: Context): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val root = Environment.getExternalStorageDirectory()
            val downloadsDir = File(root, Environment.DIRECTORY_DOWNLOADS)
            val picturesDir = File(root, Environment.DIRECTORY_PICTURES)

            var count = 0
            val testPrefixes = listOf(
                "clean_ai_test_dup_",
                "installer_beta_",
                "travel_vlog_",
                "empty_index.txt"
            )

            // Clean downloads
            downloadsDir.listFiles()?.forEach { file ->
                if (testPrefixes.any { file.name.startsWith(it) }) {
                    if (file.delete()) count++
                }
                if (file.isDirectory && file.name == "TemporaryCache") {
                    file.deleteRecursively()
                    count += 2
                }
                if (file.isDirectory && file.name == "EmptyUnusedProjectFolder") {
                    file.delete()
                    count++
                }
            }

            // Clean pictures
            picturesDir.listFiles()?.forEach { file ->
                if (file.name.startsWith("Screenshot_")) {
                    if (file.delete()) count++
                }
                if (file.isDirectory && file.name == "EmptyCameraAlbum") {
                    file.delete()
                    count++
                }
                if (file.isDirectory && file.name == ".thumbnails") {
                    file.deleteRecursively()
                    count += 1
                }
            }

            Result.success(count)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear test environment files", e)
            Result.failure(e)
        }
    }
}
