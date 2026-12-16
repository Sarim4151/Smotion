package com.sarim.smotion.storage

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * v15.1 Direct YouTube Channel Uploader.
 *
 * Supports two seamless publishing modes right inside Smotion:
 * 1. Direct YouTube Data API v3 Resumable Upload (chunked PUT with live % progress, Title,
 *    Description, Tags, Privacy, Made-for-Kids, and automatic OAuth refresh-token exchange).
 * 2. 1-Tap Instant Upload via the official YouTube Android app (zero Google Cloud setup —
 *    copies Title/Description/Hashtags to clipboard and opens YouTube upload screen directly).
 */
object YouTubeDirectUploader {

    private const val TAG = "YouTubeUploader"
    private const val PREFS_NAME = "smotion_youtube_oauth_v1"
    private const val KEY_ACCESS_TOKEN = "access_token"
    private const val KEY_REFRESH_TOKEN = "refresh_token"
    private const val KEY_CLIENT_ID = "client_id"
    private const val KEY_CLIENT_SECRET = "client_secret"

    private const val RESUMABLE_INIT_URL =
        "https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status"
    private const val OAUTH_TOKEN_URL = "https://oauth2.googleapis.com/token"
    private const val CHUNK_BYTES = 1024 * 1024 // 1 MB (must be a multiple of 256 KB)

    enum class YouTubePrivacy(val apiValue: String, val label: String) {
        PUBLIC("public", "Public"),
        UNLISTED("unlisted", "Unlisted"),
        PRIVATE("private", "Private")
    }

    data class YouTubeOAuthConfig(
        val accessToken: String = "",
        val refreshToken: String = "",
        val clientId: String = "",
        val clientSecret: String = ""
    ) {
        fun hasAnyCredential(): Boolean =
            accessToken.isNotBlank() || (refreshToken.isNotBlank() && clientId.isNotBlank())
    }

    data class YouTubeUploadResult(
        val success: Boolean,
        val videoId: String? = null,
        val watchUrl: String? = null,
        val message: String
    )

    fun loadOAuthConfig(context: Context): YouTubeOAuthConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return YouTubeOAuthConfig(
            accessToken = prefs.getString(KEY_ACCESS_TOKEN, "")?.trim().orEmpty(),
            refreshToken = prefs.getString(KEY_REFRESH_TOKEN, "")?.trim().orEmpty(),
            clientId = prefs.getString(KEY_CLIENT_ID, "")?.trim().orEmpty(),
            clientSecret = prefs.getString(KEY_CLIENT_SECRET, "")?.trim().orEmpty()
        )
    }

    fun saveOAuthConfig(context: Context, config: YouTubeOAuthConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_ACCESS_TOKEN, config.accessToken.trim())
            .putString(KEY_REFRESH_TOKEN, config.refreshToken.trim())
            .putString(KEY_CLIENT_ID, config.clientId.trim())
            .putString(KEY_CLIENT_SECRET, config.clientSecret.trim())
            .apply()
    }

    /**
     * 1-Tap Instant Upload via YouTube Android App:
     * Copies formatted Title & Description to clipboard and launches YouTube's native upload screen
     * directly with the rendered MP4 URI.
     */
    fun launchYouTubeAppUpload(
        context: Context,
        videoUri: Uri,
        title: String,
        description: String
    ): Boolean {
        return try {
            val clipText = buildString {
                if (title.isNotBlank()) {
                    appendLine(title.trim())
                    appendLine()
                }
                append(description.trim())
            }.trim()
            if (clipText.isNotBlank()) {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("YouTube Video Details", clipText))
            }

            val ytIntent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, videoUri)
                putExtra(Intent.EXTRA_SUBJECT, title.trim())
                putExtra(Intent.EXTRA_TEXT, description.trim())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage("com.google.android.youtube")
            }

            if (ytIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(ytIntent)
            } else {
                ytIntent.setPackage(null)
                val chooser = Intent.createChooser(ytIntent, "Upload Video to YouTube").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
            true
        } catch (t: Throwable) {
            SmotionLogStore.e(TAG, "Failed to launch YouTube upload intent: ${t.message}", t)
            false
        }
    }

    /**
     * Direct YouTube Data API v3 Resumable Upload directly to the authenticated user's channel.
     */
    suspend fun uploadVideoResumable(
        context: Context,
        videoUri: Uri,
        title: String,
        description: String,
        tagsCsv: String,
        privacy: YouTubePrivacy,
        madeForKids: Boolean,
        config: YouTubeOAuthConfig,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): YouTubeUploadResult = withContext(Dispatchers.IO) {
        if (!config.hasAnyCredential()) {
            return@withContext YouTubeUploadResult(
                success = false,
                message = "Enter a YouTube OAuth Access Token (or Refresh Token + Client ID) first."
            )
        }

        var token = config.accessToken.trim()
        if (token.isBlank() && config.refreshToken.isNotBlank() && config.clientId.isNotBlank()) {
            onProgress(0.03f, "Refreshing YouTube OAuth access token...")
            val (refreshed, refreshErr) = refreshAccessToken(config)
            if (refreshed.isNullOrBlank()) {
                return@withContext YouTubeUploadResult(
                    success = false,
                    message = refreshErr ?: "OAuth token refresh failed."
                )
            }
            token = refreshed
            saveOAuthConfig(context, config.copy(accessToken = token))
        }

        onProgress(0.05f, "Preparing MP4 for YouTube upload...")
        val tempFile = copyUriToTempFile(context, videoUri)
            ?: return@withContext YouTubeUploadResult(
                success = false,
                message = "Could not read rendered MP4 file for upload."
            )

        try {
            val totalBytes = tempFile.length()
            if (totalBytes < 1024L) {
                return@withContext YouTubeUploadResult(
                    success = false,
                    message = "Rendered video file is empty."
                )
            }

            val cleanTitle = title.trim().ifBlank { "Smotion Video" }.take(100)
            val cleanDesc = description.trim().take(5000)
            val tagList = tagsCsv.split(",")
                .map { it.trim().removePrefix("#") }
                .filter { it.isNotBlank() }
                .distinct()
                .take(25)

            val metadataJson = JSONObject().apply {
                put("snippet", JSONObject().apply {
                    put("title", cleanTitle)
                    put("description", cleanDesc)
                    put("categoryId", "22") // People & Blogs / Entertainment
                    if (tagList.isNotEmpty()) {
                        put("tags", JSONArray(tagList))
                    }
                })
                put("status", JSONObject().apply {
                    put("privacyStatus", privacy.apiValue)
                    put("selfDeclaredMadeForKids", madeForKids)
                })
            }.toString()

            onProgress(0.08f, "Starting YouTube resumable upload session...")
            var initResult = startResumableSession(token, totalBytes, metadataJson)

            // Auto-refresh on 401 Unauthorized if refresh credentials are available
            if (initResult.first == 401 && config.refreshToken.isNotBlank() && config.clientId.isNotBlank()) {
                onProgress(0.09f, "Access token expired — refreshing OAuth token...")
                val (refreshed, refreshErr) = refreshAccessToken(config)
                if (!refreshed.isNullOrBlank()) {
                    token = refreshed
                    saveOAuthConfig(context, config.copy(accessToken = token))
                    initResult = startResumableSession(token, totalBytes, metadataJson)
                } else {
                    return@withContext YouTubeUploadResult(
                        success = false,
                        message = refreshErr ?: "OAuth token expired and refresh failed."
                    )
                }
            }

            val (initCode, uploadUrlOrError) = initResult
            if (initCode !in 200..299 || uploadUrlOrError.isBlank()) {
                return@withContext YouTubeUploadResult(
                    success = false,
                    message = "YouTube API init error ($initCode): $uploadUrlOrError"
                )
            }

            // Step 2: Chunked PUT upload
            val uploadUrl = uploadUrlOrError
            var offset = 0L
            val buffer = ByteArray(CHUNK_BYTES)
            var finalResponseBody = ""

            FileInputStream(tempFile).use { fis ->
                while (offset < totalBytes) {
                    val toRead = minOf(CHUNK_BYTES.toLong(), totalBytes - offset).toInt()
                    var filled = 0
                    while (filled < toRead) {
                        val r = fis.read(buffer, filled, toRead - filled)
                        if (r < 0) break
                        filled += r
                    }
                    if (filled <= 0) break

                    val rangeEnd = offset + filled - 1L
                    val conn = (URL(uploadUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "PUT"
                        doOutput = true
                        connectTimeout = 30_000
                        readTimeout = 90_000
                        setFixedLengthStreamingMode(filled)
                        setRequestProperty("Authorization", "Bearer $token")
                        setRequestProperty("Content-Type", "video/mp4")
                        setRequestProperty("Content-Range", "bytes $offset-$rangeEnd/$totalBytes")
                    }
                    conn.outputStream.use { os ->
                        os.write(buffer, 0, filled)
                        os.flush()
                    }
                    val code = conn.responseCode
                    val body = readResponseBody(conn)
                    conn.disconnect()

                    offset += filled
                    val frac = 0.10f + 0.88f * (offset.toFloat() / totalBytes.toFloat())
                    val mbDone = offset / (1024.0 * 1024.0)
                    val mbTotal = totalBytes / (1024.0 * 1024.0)
                    onProgress(
                        frac.coerceIn(0.10f, 0.98f),
                        String.format("Uploading to YouTube: %.1f / %.1f MB", mbDone, mbTotal)
                    )

                    if (code == 308) {
                        continue // Resume Incomplete -> send next chunk
                    } else if (code in 200..299) {
                        finalResponseBody = body
                        break
                    } else {
                        return@withContext YouTubeUploadResult(
                            success = false,
                            message = "Upload failed (HTTP $code): ${extractGoogleApiError(body)}"
                        )
                    }
                }
            }

            val videoId = runCatching { JSONObject(finalResponseBody).optString("id") }.getOrNull()
                ?.takeIf { it.isNotBlank() }
            val watchUrl = videoId?.let { "https://youtube.com/watch?v=$it" }
            onProgress(1f, "Uploaded to YouTube!")
            SmotionLogStore.i(TAG, "Direct YouTube upload succeeded: videoId=$videoId")
            YouTubeUploadResult(
                success = true,
                videoId = videoId,
                watchUrl = watchUrl,
                message = if (watchUrl != null) {
                    "Uploaded to your YouTube channel! ($watchUrl)"
                } else {
                    "Video uploaded to your YouTube channel!"
                }
            )
        } catch (t: Throwable) {
            SmotionLogStore.e(TAG, "YouTube upload error: ${t.message}", t)
            YouTubeUploadResult(
                success = false,
                message = "Upload error: ${t.message}"
            )
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private fun startResumableSession(
        accessToken: String,
        totalBytes: Long,
        metadataJson: String
    ): Pair<Int, String> {
        val bodyBytes = metadataJson.toByteArray(Charsets.UTF_8)
        val conn = (URL(RESUMABLE_INIT_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 25_000
            readTimeout = 30_000
            setFixedLengthStreamingMode(bodyBytes.size)
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("X-Upload-Content-Length", totalBytes.toString())
            setRequestProperty("X-Upload-Content-Type", "video/mp4")
        }
        conn.outputStream.use { it.write(bodyBytes) }
        val code = conn.responseCode
        val location = conn.getHeaderField("Location")
        val body = readResponseBody(conn)
        conn.disconnect()
        return if (code in 200..299 && !location.isNullOrBlank()) {
            code to location
        } else {
            code to extractGoogleApiError(body)
        }
    }

    private fun refreshAccessToken(config: YouTubeOAuthConfig): Pair<String?, String?> {
        return try {
            val form = buildString {
                append("grant_type=refresh_token")
                append("&client_id=").append(URLEncoder.encode(config.clientId.trim(), "UTF-8"))
                append("&refresh_token=").append(URLEncoder.encode(config.refreshToken.trim(), "UTF-8"))
                if (config.clientSecret.isNotBlank()) {
                    append("&client_secret=").append(URLEncoder.encode(config.clientSecret.trim(), "UTF-8"))
                }
            }.toByteArray(Charsets.UTF_8)

            val conn = (URL(OAUTH_TOKEN_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 20_000
                setFixedLengthStreamingMode(form.size)
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            conn.outputStream.use { it.write(form) }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            conn.disconnect()

            if (code in 200..299) {
                val tok = JSONObject(body).optString("access_token")
                if (tok.isNotBlank()) tok to null else null to "No access_token in OAuth response"
            } else {
                null to "OAuth refresh failed (HTTP $code): ${extractGoogleApiError(body)}"
            }
        } catch (t: Throwable) {
            null to "OAuth refresh error: ${t.message}"
        }
    }

    private fun copyUriToTempFile(context: Context, uri: Uri): File? {
        return runCatching {
            val out = File(context.cacheDir, "yt_upload_${System.currentTimeMillis()}.mp4")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(out).use { fos -> input.copyTo(fos, 64 * 1024) }
            } ?: return null
            out
        }.getOrNull()
    }

    private fun readResponseBody(conn: HttpURLConnection): String {
        val stream = runCatching {
            if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        }.getOrNull() ?: return ""
        return runCatching { stream.bufferedReader(Charsets.UTF_8).use { it.readText() } }.getOrDefault("")
    }

    private fun extractGoogleApiError(body: String): String {
        if (body.isBlank()) return "Empty response"
        return runCatching {
            val obj = JSONObject(body)
            val errObj = obj.optJSONObject("error")
            if (errObj != null) {
                errObj.optString("message").ifBlank { errObj.toString() }
            } else {
                obj.optString("error_description").ifBlank { body.take(220) }
            }
        }.getOrElse { body.take(220) }
    }
}
