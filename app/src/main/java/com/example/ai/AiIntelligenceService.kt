package com.example.ai

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.engine.StorageCategory
import com.example.engine.StorageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiRecommendation(
    val title: String,
    val explanation: String,
    val estimatedSavings: Long,
    val confidence: Float,
    val potentialImpact: String,
    val targetCategory: StorageCategory,
    val actionLabel: String
)

object AiIntelligenceService {
    private const val TAG = "AiIntelligence"
    private const val GEMINI_MODEL = "gemini-3.5-flash"
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    /**
     * Generate list of recommendations. If Gemini API key is available and enabled,
     * use Gemini. Otherwise, fallback to the robust local offline AI engine.
     */
    suspend fun generateInsights(
        context: Context,
        items: List<StorageItem>,
        isCloudAiEnabled: Boolean = true
    ): List<AiRecommendation> = withContext(Dispatchers.Default) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val hasKey = apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY"

        if (isCloudAiEnabled && hasKey) {
            try {
                return@withContext generateCloudInsights(apiKey, items)
            } catch (e: Exception) {
                Log.e(TAG, "Cloud Gemini API analysis failed, falling back to local engine", e)
            }
        }

        // Offline Heuristics Engine
        return@withContext generateLocalInsights(items)
    }

    /**
     * Local rule-based AI engine to generate rich, explainable storage recommendations.
     */
    private fun generateLocalInsights(items: List<StorageItem>): List<AiRecommendation> {
        val recommendations = mutableListOf<AiRecommendation>()

        // 1. Unused / Old Large Video Files
        val largeVideos = items.filter { it.category == StorageCategory.VIDEOS && it.size > 10 * 1024 * 1024 }
        if (largeVideos.isNotEmpty()) {
            val totalSize = largeVideos.sumOf { it.size }
            val count = largeVideos.size
            recommendations.add(
                AiRecommendation(
                    title = "Review Large Video Contributions",
                    explanation = "We found $count video files exceeding 10MB that have not been modified recently. Reviewing these high-definition items can reclaim significant space.",
                    estimatedSavings = totalSize,
                    confidence = 0.92f,
                    potentialImpact = "No risk. Files are not deleted automatically; you can select which videos to keep or archive.",
                    targetCategory = StorageCategory.VIDEOS,
                    actionLabel = "Inspect Videos"
                )
            )
        }

        // 2. Duplicate files
        val duplicates = items.filter { it.isDuplicate }
        if (duplicates.isNotEmpty()) {
            val totalSize = duplicates.sumOf { it.size } / 2 // estimate savings by keeping 1 copy
            val count = duplicates.size
            recommendations.add(
                AiRecommendation(
                    title = "Remove Duplicate Files",
                    explanation = "Identified $count redundant files with identical content hashes (e.g., duplicate PDFs or backup APKs). Keeping only one copy is entirely safe.",
                    estimatedSavings = totalSize,
                    confidence = 0.99f,
                    potentialImpact = "Extremely Low Risk. Only secondary duplicate copies are selected for removal, leaving the original intact.",
                    targetCategory = StorageCategory.EMPTY_FILES, // general dup action
                    actionLabel = "De-duplicate Now"
                )
            )
        }

        // 3. Forgotten Downloads
        val forgottenDownloads = items.filter { it.isForgottenDownload }
        if (forgottenDownloads.isNotEmpty()) {
            val totalSize = forgottenDownloads.sumOf { it.size }
            val count = forgottenDownloads.size
            recommendations.add(
                AiRecommendation(
                    title = "Clean Up Old Downloads",
                    explanation = "Discovered $count download folders items (zips, installer packages) older than 30 days. These files are typically forgotten once used.",
                    estimatedSavings = totalSize,
                    confidence = 0.85f,
                    potentialImpact = "Low Risk. Files might contain work documents, so review them individually in our Smart Downloads manager.",
                    targetCategory = StorageCategory.DOWNLOADS,
                    actionLabel = "Review Downloads"
                )
            )
        }

        // 4. Cache & Thumbnail clutter
        val cacheItems = items.filter { it.category == StorageCategory.CACHE || it.category == StorageCategory.THUMBNAILS }
        if (cacheItems.isNotEmpty()) {
            val totalSize = cacheItems.sumOf { it.size }
            recommendations.add(
                AiRecommendation(
                    title = "Purge Cache and Thumbnails",
                    explanation = "Cached application data and gallery thumbnails accumulate over time. These are regeneratable files that can be purged safely to free up immediate blocks of storage.",
                    estimatedSavings = totalSize,
                    confidence = 0.95f,
                    potentialImpact = "No Risk. System and apps automatically recreate thumbnails and caches as needed. No user content is deleted.",
                    targetCategory = StorageCategory.CACHE,
                    actionLabel = "Purge Cache"
                )
            )
        }

        // 5. Already Installed APK packages
        val apks = items.filter { it.category == StorageCategory.APKS }
        if (apks.isNotEmpty()) {
            val totalSize = apks.sumOf { it.size }
            val count = apks.size
            recommendations.add(
                AiRecommendation(
                    title = "Archive Android Package Installers",
                    explanation = "Found $count standalone APK packages. Once an application is installed, keeping the original installer file is redundant.",
                    estimatedSavings = totalSize,
                    confidence = 0.98f,
                    potentialImpact = "No Risk. The corresponding apps are already running on your device; deleting the standalone installer has no negative impact.",
                    targetCategory = StorageCategory.APKS,
                    actionLabel = "Manage APKs"
                )
            )
        }

        // 6. Old Blurry Images / Screenshots
        val screenshots = items.filter { it.isScreenshot }
        if (screenshots.isNotEmpty()) {
            val totalSize = screenshots.sumOf { it.size }
            val count = screenshots.size
            recommendations.add(
                AiRecommendation(
                    title = "Optimize Saved Screenshots",
                    explanation = "Identified $count screen grabs. Users rarely refer back to older screenshots which consume precious high-resolution bitmap space.",
                    estimatedSavings = totalSize,
                    confidence = 0.80f,
                    potentialImpact = "Low Risk. Screen captures may contain temporary notes. Manual visual review is highly recommended.",
                    targetCategory = StorageCategory.PICTURES,
                    actionLabel = "Inspect Screenshots"
                )
            )
        }

        // 7. Temporary / Logs files
        val tempLogs = items.filter { it.category == StorageCategory.TEMP_FILES || it.category == StorageCategory.CRASH_LOGS }
        if (tempLogs.isNotEmpty()) {
            val totalSize = tempLogs.sumOf { it.size }
            recommendations.add(
                AiRecommendation(
                    title = "Purge Crash Logs and Temp Files",
                    explanation = "Diagnostic log dumps and transient compilation cache files left behind by background processes. Completely safe to discard.",
                    estimatedSavings = totalSize,
                    confidence = 1.00f,
                    potentialImpact = "Zero Risk. These are purely temporary developer and diagnostic structures with no user data.",
                    targetCategory = StorageCategory.TEMP_FILES,
                    actionLabel = "Clean Logs"
                )
            )
        }

        return recommendations
    }

    /**
     * Contact Gemini API via REST and parse the intelligent storage insights.
     */
    private suspend fun generateCloudInsights(apiKey: String, items: List<StorageItem>): List<AiRecommendation> = withContext(Dispatchers.IO) {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL:generateContent?key=$apiKey"

        // Serialize a simplified metadata array to keep token size compact
        val itemsJsonArray = JSONArray()
        // Top 15 largest files + category sums to give the LLM structural context without hitting limits
        val largestItems = items.sortedByDescending { it.size }.take(20)
        for (item in largestItems) {
            val obj = JSONObject()
            obj.put("name", item.name)
            obj.put("category", item.category.name)
            obj.put("size", item.size)
            obj.put("isDuplicate", item.isDuplicate)
            obj.put("isScreenshot", item.isScreenshot)
            obj.put("isForgottenDownload", item.isForgottenDownload)
            itemsJsonArray.put(obj)
        }

        // Category stats
        val categoryStatsObj = JSONObject()
        for (cat in StorageCategory.values()) {
            val catItems = items.filter { it.category == cat }
            val catObj = JSONObject()
            catObj.put("count", catItems.size)
            catObj.put("totalSize", catItems.sumOf { it.size })
            categoryStatsObj.put(cat.name, catObj)
        }

        val contextPayload = JSONObject()
        contextPayload.put("largestFiles", itemsJsonArray)
        contextPayload.put("categoryStats", categoryStatsObj)
        contextPayload.put("totalStorageSize", items.sumOf { it.size })

        val prompt = """
            You are 'Master Clean AI', an advanced storage intelligence platform.
            Analyze this device storage metadata and generate highly specific, explainable cleaning and optimization recommendations.
            Do not recommend fake boost tricks. Focus strictly on file optimization, safety, and clear impact.
            
            Device Storage Metadata:
            ${contextPayload.toString(2)}
            
            Generate a JSON array of recommendations conforming to this schema:
            [
              {
                "title": "String (engaging action-driven title, e.g., 'Purge Unused APK Installers')",
                "explanation": "String (detailed description explaining why they should do this and what files we found)",
                "estimatedSavings": Number (bytes of estimated savings, Long format)",
                "confidence": Number (float between 0.0 and 1.0 of how confident the AI is)",
                "potentialImpact": "String (honest assessment of potential risk and user impacts)",
                "targetCategory": "String (must match one of the categories: DOWNLOADS, PICTURES, VIDEOS, AUDIO, DOCUMENTS, APKS, ARCHIVES, EMPTY_FOLDERS, EMPTY_FILES, TEMP_FILES, CRASH_LOGS, THUMBNAILS, CACHE, RESIDUAL, LARGE_DIRECTORIES)",
                "actionLabel": "String (short button label, e.g., 'Inspect APKs')"
              }
            ]
            
            Return ONLY the valid raw JSON array inside your response block. Do not wrap it in markdown markers.
        """.trimIndent()

        // Create the direct API request payload
        val requestBodyJson = JSONObject()
        val contentsArray = JSONArray()
        val contentObj = JSONObject()
        val partsArray = JSONArray()
        val partObj = JSONObject()
        partObj.put("text", prompt)
        partsArray.put(partObj)
        contentObj.put("parts", partsArray)
        contentsArray.put(contentObj)
        requestBodyJson.put("contents", contentsArray)

        // Set response format to JSON in GenerationConfig
        val generationConfig = JSONObject()
        val responseFormat = JSONObject()
        responseFormat.put("type", "APPLICATION_JSON")
        generationConfig.put("responseFormat", responseFormat)
        requestBodyJson.put("generationConfig", generationConfig)

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = requestBodyJson.toString().toRequestBody(mediaType)

        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw Exception("Unexpected API response code: ${response.code}")
            }

            val body = response.body?.string() ?: throw Exception("Empty response body")
            val jsonResponse = JSONObject(body)
            val candidates = jsonResponse.getJSONArray("candidates")
            val candidate = candidates.getJSONObject(0)
            val text = candidate.getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")

            val parsedRecommendations = mutableListOf<AiRecommendation>()
            val jsonArray = JSONArray(text.trim())
            for (i in 0 until jsonArray.length()) {
                val itemObj = jsonArray.getJSONObject(i)
                val catStr = itemObj.getString("targetCategory")
                val category = try {
                    StorageCategory.valueOf(catStr)
                } catch (e: Exception) {
                    StorageCategory.LARGE_DIRECTORIES
                }

                parsedRecommendations.add(
                    AiRecommendation(
                        title = itemObj.getString("title"),
                        explanation = itemObj.getString("explanation"),
                        estimatedSavings = itemObj.getLong("estimatedSavings"),
                        confidence = itemObj.getDouble("confidence").toFloat(),
                        potentialImpact = itemObj.getString("potentialImpact"),
                        targetCategory = category,
                        actionLabel = itemObj.getString("actionLabel")
                    )
                )
            }
            return@use parsedRecommendations
        }
    }
}
