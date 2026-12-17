package com.sarim.smotion.storage

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * v15.2 Direct YouTube Channel Uploader.
 *
 * Supports:
 * 1. 1-Tap Google OAuth 2.0 PKCE Login (opens browser -> redirects to com.sarim.smotion:/oauth2redirect
 *    -> exchanges authorization code for Access + Refresh tokens automatically).
 * 2. Direct YouTube Data API v3 Resumable Upload (chunked PUT with live % progress, Title,
 *    Description, Tags, Privacy, Made-for-Kids, Scheduled Publish `publishAt`, and Custom
 *    Thumbnail upload via `thumbnails.set`).
 * 3. 1-Tap Instant Upload via the official YouTube Android app (zero Google Cloud setup).
 */
object YouTubeDirectUploader {

    private const val TAG = "YouTubeUploader"
    private const val PREFS_NAME = "smotion_youtube_oauth_v1"
    private const val KEY_ACCESS_TOKEN = "access_token"
    private const val KEY_REFRESH_TOKEN = "refresh_token"
    private const val KEY_CLIENT_ID = "client_id"
    private const val KEY_CLIENT_SECRET = "client_secret"
    private const val KEY_PKCE_VERIFIER = "pkce_verifier"

    const val OAUTH_REDIRECT_URI = "com.sarim.smotion:/oauth2redirect"
    private const val OAUTH_AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth"
    private const val OAUTH_TOKEN_URL = "https://oauth2.googleapis.com/token"
    private const val OAUTH_SCOPE = "https://www.googleapis.com/auth/youtube.upload"

    private const val RESUMABLE_INIT_URL =
        "https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status"
    private const val THUMBNAIL_UPLOAD_BASE =
        "https://www.googleapis.com/upload/youtube/v3/thumbnails/set?uploadType=media&videoId="
    private const val CHUNK_BYTES = 1024 * 1024 // 1 MB (multiple of 256 KB)
    private const val MAX_THUMBNAIL_BYTES = 1_900_000 // YouTube strict limit is 2 MB

    private val _oauthEvents = MutableSharedFlow<String>(replay = 1, extraBufferCapacity = 4)
    val oauthEvents: SharedFlow<String> = _oauthEvents.asSharedFlow()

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
     * Starts a 1-tap Google OAuth 2.0 PKCE browser login flow using custom URI redirect
     * `com.sarim.smotion:/oauth2redirect`. Requires a Google Cloud Android/Desktop OAuth Client ID.
     */
    fun startGoogleOAuthLogin(context: Context, clientId: String, clientSecret: String = ""): Pair<Boolean, String> {
        val cleanId = clientId.trim()
        if (cleanId.isBlank()) {
            return false to "Enter your Google OAuth Client ID first, then tap Sign in with Google."
        }
        return try {
            val randomBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
            val verifier = Base64.encodeToString(randomBytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
            val challenge = Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

            val existing = loadOAuthConfig(context)
            saveOAuthConfig(
                context,
                existing.copy(
                    clientId = cleanId,
                    clientSecret = clientSecret.trim().ifBlank { existing.clientSecret }
                )
            )
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PKCE_VERIFIER, verifier)
                .apply()

            val authUrl = buildString {
                append(OAUTH_AUTH_URL)
                append("?client_id=").append(URLEncoder.encode(cleanId, "UTF-8"))
                append("&redirect_uri=").append(URLEncoder.encode(OAUTH_REDIRECT_URI, "UTF-8"))
                append("&response_type=code")
                append("&scope=").append(URLEncoder.encode(OAUTH_SCOPE, "UTF-8"))
                append("&access_type=offline")
                append("&prompt=consent")
                append("&code_challenge=").append(URLEncoder.encode(challenge, "UTF-8"))
                append("&code_challenge_method=S256")
            }

            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)
            true to "Opened Google Sign-In in browser. Approve access to return to Smotion."
        } catch (t: Throwable) {
            SmotionLogStore.e(TAG, "OAuth launch failed: ${t.message}", t)
            false to "Could not open browser for Google Sign-In: ${t.message}"
        }
    }

    /**
     * Handles the `com.sarim.smotion:/oauth2redirect?code=...` callback from MainActivity and
     * exchanges the code + PKCE verifier for Access & Refresh tokens.
     */
    suspend fun handleOAuthRedirectUri(context: Context, uri: Uri?): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            if (uri == null || uri.scheme != "com.sarim.smotion") {
                return@withContext false to "Ignored non-OAuth URI"
            }
            val err = uri.getQueryParameter("error")
            if (!err.isNullOrBlank()) {
                val msg = "Google Sign-In cancelled or denied: $err"
                _oauthEvents.tryEmit(msg)
                return@withContext false to msg
            }
            val code = uri.getQueryParameter("code")
            if (code.isNullOrBlank()) {
                val msg = "Google Sign-In redirect did not include an authorization code."
                _oauthEvents.tryEmit(msg)
                return@withContext false to msg
            }

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val verifier = prefs.getString(KEY_PKCE_VERIFIER, "")?.trim().orEmpty()
            val cfg = loadOAuthConfig(context)
            if (cfg.clientId.isBlank() || verifier.isBlank()) {
                val msg = "Missing OAuth Client ID or PKCE session. Please tap Sign in with Google again."
                _oauthEvents.tryEmit(msg)
                return@withContext false to msg
            }

            try {
                val form = buildString {
                    append("grant_type=authorization_code")
                    append("&code=").append(URLEncoder.encode(code, "UTF-8"))
                    append("&client_id=").append(URLEncoder.encode(cfg.clientId, "UTF-8"))
                    append("&redirect_uri=").append(URLEncoder.encode(OAUTH_REDIRECT_URI, "UTF-8"))
                    append("&code_verifier=").append(URLEncoder.encode(verifier, "UTF-8"))
                    if (cfg.clientSecret.isNotBlank()) {
                        append("&client_secret=").append(URLEncoder.encode(cfg.clientSecret, "UTF-8"))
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
                val status = conn.responseCode
                val body = readResponseBody(conn)
                conn.disconnect()

                if (status in 200..299) {
                    val json = JSONObject(body)
                    val newAccess = json.optString("access_token").trim()
                    val newRefresh = json.optString("refresh_token").trim().ifBlank { cfg.refreshToken }
                    if (newAccess.isNotBlank()) {
                        saveOAuthConfig(
                            context,
                            cfg.copy(accessToken = newAccess, refreshToken = newRefresh)
                        )
                        prefs.edit().remove(KEY_PKCE_VERIFIER).apply()
                        val okMsg = "Connected to YouTube! Access & Refresh tokens saved securely on device."
                        SmotionLogStore.i(TAG, okMsg)
                        _oauthEvents.tryEmit(okMsg)
                        return@withContext true to okMsg
                    }
                }
                val failMsg = "Google token exchange failed (HTTP $status): ${extractGoogleApiError(body)}"
                SmotionLogStore.e(TAG, failMsg)
                _oauthEvents.tryEmit(failMsg)
                false to failMsg
            } catch (t: Throwable) {
                val failMsg = "Google token exchange error: ${t.message}"
                SmotionLogStore.e(TAG, failMsg, t)
                _oauthEvents.tryEmit(failMsg)
                false to failMsg
            }
        }

    /**
     * Converts a local date (`YYYY-MM-DD`) and time (`HH:MM`) to YouTube's required ISO-8601 UTC
     * `publishAt` format (`YYYY-MM-DD'T'HH:mm:ss'Z'`). Returns null if blank or invalid.
     */
    fun parseLocalScheduleToUtcIso(dateYmd: String, timeHm: String): Pair<String?, String?> {
        val d = dateYmd.trim()
        val t = timeHm.trim()
        if (d.isBlank() || t.isBlank()) return null to "Enter schedule date (YYYY-MM-DD) and time (HH:MM)."
        return runCatching {
            val localFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getDefault()
            }
            val parsed = localFmt.parse("$d $t")
                ?: return null to "Invalid schedule format. Use YYYY-MM-DD and HH:MM (24h)."
            val minFutureMs = System.currentTimeMillis() + 5 * 60 * 1000L
            if (parsed.time < minFutureMs) {
                return null to "Scheduled time must be at least 5 minutes in the future."
            }
            val utcFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            utcFmt.format(parsed) to null
        }.getOrElse {
            null to "Invalid schedule format. Use YYYY-MM-DD and HH:MM (24h)."
        }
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
     * Direct YouTube Data API v3 Resumable Upload directly to the authenticated user's channel,
     * with optional scheduled `publishAtIso` (UTC ISO-8601) and optional custom thumbnail upload.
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
        publishAtIso: String? = null,
        thumbnailUri: Uri? = null,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): YouTubeUploadResult = withContext(Dispatchers.IO) {
        if (!config.hasAnyCredential()) {
            return@withContext YouTubeUploadResult(
                success = false,
                message = "Sign in with Google or enter a YouTube OAuth Access Token first."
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
            val tagList = buildList<String> {
                var totalTagChars = 0
                for (raw in tagsCsv.split(",")) {
                    val clean = raw.trim()
                        .removePrefix("#")
                        .replace("<", "")
                        .replace(">", "")
                        .trim()
                        .take(60)
                    if (clean.isBlank() || any { it.equals(clean, ignoreCase = true) }) continue
                    // YouTube Data API v3 enforces a strict 500-char combined tags limit
                    val addedCost = clean.length + (if (clean.contains(" ")) 2 else 0) + (if (isNotEmpty()) 1 else 0)
                    if (totalTagChars + addedCost > 480 || size >= 25) break
                    add(clean)
                    totalTagChars += addedCost
                }
            }

            // YouTube requires privacyStatus="private" whenever publishAt is specified
            val effectivePrivacy = if (!publishAtIso.isNullOrBlank()) "private" else privacy.apiValue

            val metadataJson = JSONObject().apply {
                put("snippet", JSONObject().apply {
                    put("title", cleanTitle)
                    put("description", cleanDesc)
                    put("categoryId", "22")
                    if (tagList.isNotEmpty()) {
                        put("tags", JSONArray(tagList))
                    }
                })
                put("status", JSONObject().apply {
                    put("privacyStatus", effectivePrivacy)
                    put("selfDeclaredMadeForKids", madeForKids)
                    if (!publishAtIso.isNullOrBlank()) {
                        put("publishAt", publishAtIso)
                    }
                })
            }.toString()

            onProgress(0.08f, "Starting YouTube resumable upload session...")
            var initResult = startResumableSession(token, totalBytes, metadataJson)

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
                    var code = -1
                    var body = ""
                    var chunkErr: Throwable? = null
                    for (attempt in 1..3) {
                        try {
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
                            code = conn.responseCode
                            body = readResponseBody(conn)
                            conn.disconnect()
                            chunkErr = null
                            if (code == 308 || code in 200..299) break
                            if (code !in listOf(429, 500, 502, 503, 504) || attempt == 3) break
                        } catch (t: Throwable) {
                            chunkErr = t
                            if (attempt == 3) break
                        }
                        onProgress(
                            (0.10f + 0.80f * (offset.toFloat() / totalBytes.toFloat())).coerceIn(0.10f, 0.90f),
                            "Network hiccup — retrying chunk (attempt ${attempt + 1}/3)..."
                        )
                        kotlinx.coroutines.delay(attempt * 1500L)
                    }
                    if (chunkErr != null) {
                        return@withContext YouTubeUploadResult(
                            success = false,
                            message = "Upload interrupted after 3 retries: ${chunkErr.message}"
                        )
                    }

                    offset += filled
                    val frac = 0.10f + 0.80f * (offset.toFloat() / totalBytes.toFloat())
                    val mbDone = offset / (1024.0 * 1024.0)
                    val mbTotal = totalBytes / (1024.0 * 1024.0)
                    onProgress(
                        frac.coerceIn(0.10f, 0.90f),
                        String.format(java.util.Locale.US, "Uploading to YouTube: %.1f / %.1f MB", mbDone, mbTotal)
                    )

                    if (code == 308) {
                        continue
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

            if (finalResponseBody.isBlank()) {
                return@withContext YouTubeUploadResult(
                    success = false,
                    message = "Upload stream ended before YouTube confirmed completion. Please retry."
                )
            }
            val videoId = runCatching { JSONObject(finalResponseBody).optString("id") }.getOrNull()
                ?.takeIf { it.isNotBlank() }
            val watchUrl = videoId?.let { "https://youtube.com/watch?v=$it" }

            var thumbNote = ""
            if (videoId != null && thumbnailUri != null) {
                onProgress(0.94f, "Uploading custom thumbnail...")
                val (thumbOk, thumbMsg) = uploadCustomThumbnail(context, videoId, thumbnailUri, token)
                thumbNote = if (thumbOk) " • Custom thumbnail set!" else " • Thumbnail warning: $thumbMsg"
            }

            val scheduleNote = if (!publishAtIso.isNullOrBlank()) " • Scheduled for $publishAtIso" else ""
            onProgress(1f, "Uploaded to YouTube!")
            SmotionLogStore.i(TAG, "Direct YouTube upload succeeded: videoId=$videoId$scheduleNote$thumbNote")
            YouTubeUploadResult(
                success = true,
                videoId = videoId,
                watchUrl = watchUrl,
                message = buildString {
                    append("Uploaded to your YouTube channel!")
                    if (watchUrl != null) append(" ($watchUrl)")
                    append(scheduleNote)
                    append(thumbNote)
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

    private fun uploadCustomThumbnail(
        context: Context,
        videoId: String,
        thumbnailUri: Uri,
        accessToken: String
    ): Pair<Boolean, String> {
        return try {
            val jpegBytes = prepareThumbnailJpegBytes(context, thumbnailUri)
                ?: return false to "Could not read thumbnail image"
            val url = "$THUMBNAIL_UPLOAD_BASE${URLEncoder.encode(videoId, "UTF-8")}"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 25_000
                readTimeout = 45_000
                setFixedLengthStreamingMode(jpegBytes.size)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "image/jpeg")
            }
            conn.outputStream.use { it.write(jpegBytes) }
            val code = conn.responseCode
            val body = readResponseBody(conn)
            conn.disconnect()
            if (code in 200..299) {
                true to "OK"
            } else {
                false to "HTTP $code: ${extractGoogleApiError(body)}"
            }
        } catch (t: Throwable) {
            false to (t.message ?: "Thumbnail upload error")
        }
    }

    private fun prepareThumbnailJpegBytes(context: Context, uri: Uri): ByteArray? {
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it)
        } ?: return null
        return try {
            val maxEdge = 1280
            val scaled = if (maxOf(rawBitmap.width, rawBitmap.height) > maxEdge) {
                val ratio = maxEdge.toFloat() / maxOf(rawBitmap.width, rawBitmap.height).toFloat()
                Bitmap.createScaledBitmap(
                    rawBitmap,
                    (rawBitmap.width * ratio).toInt().coerceAtLeast(320),
                    (rawBitmap.height * ratio).toInt().coerceAtLeast(180),
                    true
                )
            } else {
                rawBitmap
            }
            var quality = 90
            var bytes: ByteArray
            do {
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                bytes = baos.toByteArray()
                quality -= 10
            } while (bytes.size > MAX_THUMBNAIL_BYTES && quality >= 40)
            if (scaled !== rawBitmap) scaled.recycle()
            bytes
        } finally {
            runCatching { if (!rawBitmap.isRecycled) rawBitmap.recycle() }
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
