package com.example.data.repository

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.UUID

sealed interface UploadState {
    data class Progress(val fraction: Float, val fileName: String) : UploadState
    data class Success(
        val downloadUrl: String,
        val fileName: String,
        val fileSize: Long,
        val mimeType: String,
    ) : UploadState
    data class Error(val message: String) : UploadState
}

enum class MediaCategory(val maxBytes: Long, val folderName: String) {
    AVATAR(20L * 1024L * 1024L, "avatars"),
    GROUP_AVATAR(20L * 1024L * 1024L, "groups"),
    GALLERY(20L * 1024L * 1024L, "gallery"),
    IMAGE(20L * 1024L * 1024L, "images"),
    VIDEO(15L * 1024L * 1024L, "videos"),
    DOCUMENT(10L * 1024L * 1024L, "documents"),
    AUDIO(10L * 1024L * 1024L, "audio"),
}

data class LocalFileInfo(
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
)

class StorageRepository {

    private fun getFirestore(context: Context): FirebaseFirestore =
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )

    fun inspectUri(context: Context, uri: Uri, fallbackMime: String): LocalFileInfo {
        if (uri.scheme == "file") {
            val file = File(uri.path.orEmpty())
            val ext = file.extension.lowercase()
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: fallbackMime
            return LocalFileInfo(
                name = file.name.ifBlank { "media_${System.currentTimeMillis()}" },
                sizeBytes = file.length(),
                mimeType = mime,
            )
        }

        var name = "file_${System.currentTimeMillis()}"
        var size = -1L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) {
                    name = cursor.getString(nameIndex) ?: name
                }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    size = cursor.getLong(sizeIndex)
                }
            }
        }
        val mime = context.contentResolver.getType(uri) ?: fallbackMime
        if (size < 0L) {
            size = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }
        return LocalFileInfo(name = name, sizeBytes = size.coerceAtLeast(0L), mimeType = mime)
    }

    fun uploadFile(
        context: Context,
        uri: Uri,
        storagePath: String,
        category: MediaCategory,
        fallbackMime: String,
        participantUids: List<String> = emptyList(),
        highQualityImages: Boolean = false,
    ): Flow<UploadState> = flow {
        val info = try {
            inspectUri(context, uri, fallbackMime)
        } catch (e: Exception) {
            emit(UploadState.Error(e.localizedMessage ?: "Unable to read selected file."))
            return@flow
        }

        if (info.sizeBytes <= 0L) {
            emit(UploadState.Error("Selected file is empty."))
            return@flow
        }
        if (info.sizeBytes > category.maxBytes) {
            val maxMb = category.maxBytes / (1024 * 1024)
            val actualMb = String.format("%.1f", info.sizeBytes / (1024.0 * 1024.0))
            emit(UploadState.Error("File is ${actualMb} MB, exceeding the ${maxMb} MB limit."))
            return@flow
        }

        emit(UploadState.Progress(fraction = 0.08f, fileName = info.name))

        if (category == MediaCategory.AVATAR || category == MediaCategory.GROUP_AVATAR || category == MediaCategory.GALLERY || category == MediaCategory.IMAGE) {
            val isAvatar = category == MediaCategory.AVATAR || category == MediaCategory.GROUP_AVATAR
            val isGallery = category == MediaCategory.GALLERY
            val maxDim = when {
                isAvatar -> 320
                isGallery -> 640
                highQualityImages -> 1280
                else -> 960
            }
            val targetMaxBytes = when {
                isAvatar -> 35 * 1024
                isGallery -> 85 * 1024
                highQualityImages -> 340 * 1024
                else -> 185 * 1024
            }
            val compressed = compressImageToJpeg(context, uri, maxDim, targetMaxBytes)
            val finalBytes = compressed ?: readAllBytes(context, uri)
            if (finalBytes == null || finalBytes.isEmpty()) {
                emit(UploadState.Error("Unable to read image bytes."))
                return@flow
            }
            if (finalBytes.size > MAX_INLINE_RAW_BYTES) {
                emit(UploadState.Error("Image is too large even after compression."))
                return@flow
            }
            val mime = if (compressed != null) "image/jpeg" else info.mimeType
            val fileName = if (compressed != null && !info.name.endsWith(".jpg", true) && !info.name.endsWith(".jpeg", true)) {
                info.name.substringBeforeLast(".") + ".jpg"
            } else {
                info.name
            }
            val b64 = Base64.encodeToString(finalBytes, Base64.NO_WRAP)
            val dataUri = "data:$mime;base64,$b64"
            emit(UploadState.Progress(fraction = 1f, fileName = fileName))
            emit(
                UploadState.Success(
                    downloadUrl = dataUri,
                    fileName = fileName,
                    fileSize = finalBytes.size.toLong(),
                    mimeType = mime,
                )
            )
            return@flow
        }

        // Video, Voice (Audio), or Document: inline data URI if <= 420 KB, otherwise chunked in Firestore
        val rawBytes = readAllBytes(context, uri)
        if (rawBytes == null || rawBytes.isEmpty()) {
            emit(UploadState.Error("Unable to read selected file."))
            return@flow
        }

        if (rawBytes.size <= MAX_INLINE_RAW_BYTES) {
            val b64 = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
            val dataUri = "data:${info.mimeType};base64,$b64"
            emit(UploadState.Progress(fraction = 1f, fileName = info.name))
            emit(
                UploadState.Success(
                    downloadUrl = dataUri,
                    fileName = info.name,
                    fileSize = rawBytes.size.toLong(),
                    mimeType = info.mimeType,
                )
            )
            return@flow
        }

        // Tier 2: Free Chunked Firestore Storage under conversations/{id}/media/... or storyMedia/{mediaId}/chunks/...
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(UploadState.Error("Please sign in again before sending media."))
            return@flow
        }
        val conversationId = extractConversationId(storagePath)
        val isStoryMedia = storagePath.trim('/').startsWith("storyMedia")
        if ((!isStoryMedia && conversationId.isNullOrBlank()) || participantUids.isEmpty()) {
            emit(UploadState.Error("Media destination is not ready for large upload."))
            return@flow
        }

        val db = getFirestore(context)
        val mediaId = UUID.randomUUID().toString().replace("-", "").take(20)
        val totalChunks = (rawBytes.size + CHUNK_RAW_BYTES - 1) / CHUNK_RAW_BYTES
        if (totalChunks > MAX_CHUNKS) {
            emit(UploadState.Error("File exceeds maximum chunk count."))
            return@flow
        }

        try {
            val chunksRef = if (isStoryMedia) {
                db.collection("storyMedia")
                    .document(mediaId)
                    .collection("chunks")
            } else {
                db.collection("conversations")
                    .document(conversationId!!)
                    .collection("media")
                    .document(mediaId)
                    .collection("chunks")
            }

            for (index in 0 until totalChunks) {
                val start = index * CHUNK_RAW_BYTES
                val end = minOf(start + CHUNK_RAW_BYTES, rawBytes.size)
                val slice = rawBytes.copyOfRange(start, end)
                val chunkB64 = Base64.encodeToString(slice, Base64.NO_WRAP)

                val chunkPayload = mutableMapOf<String, Any>(
                    "senderId" to uid,
                    "chunkIndex" to index,
                    "totalChunks" to totalChunks,
                    "data" to chunkB64,
                    "mimeType" to info.mimeType,
                    "fileName" to info.name.take(255),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                if (isStoryMedia) {
                    chunkPayload["visibleToUids"] = (participantUids + uid).distinct().take(500)
                } else {
                    chunkPayload["participantUids"] = participantUids
                }
                chunksRef.document(index.toString()).set(chunkPayload).await()

                val progress = ((index + 1).toFloat() / totalChunks.toFloat()).coerceIn(0.05f, 0.98f)
                emit(UploadState.Progress(fraction = progress, fileName = info.name))
            }

            val mediaRefUri = if (isStoryMedia) {
                "$STORY_MEDIA_SCHEME_PREFIX$mediaId"
            } else {
                "$MEDIA_SCHEME_PREFIX$conversationId/media/$mediaId"
            }
            emit(UploadState.Progress(fraction = 1f, fileName = info.name))
            emit(
                UploadState.Success(
                    downloadUrl = mediaRefUri,
                    fileName = info.name,
                    fileSize = rawBytes.size.toLong(),
                    mimeType = info.mimeType,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val errPath = if (isStoryMedia) "storyMedia/$mediaId/chunks" else "conversations/$conversationId/media/$mediaId/chunks"
            handleFirestoreError(e, OperationType.CREATE, errPath)
            emit(UploadState.Error(e.localizedMessage ?: "Failed to upload media."))
        }
    }.flowOn(Dispatchers.IO)

    suspend fun resolveMediaToCacheFile(
        context: Context,
        mediaUrl: String,
        suggestedName: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val cacheDir = File(context.cacheDir, CACHE_FOLDER).apply { mkdirs() }
            val safeExt = suggestedName.substringAfterLast('.', "").take(10)
                .replace(Regex("[^a-zA-Z0-9]"), "")
                .ifBlank { guessExtFromUrl(mediaUrl) }
            val cacheKey = sha256Short(mediaUrl)
            val targetFile = File(cacheDir, if (safeExt.isNotBlank()) "$cacheKey.$safeExt" else cacheKey)
            if (targetFile.exists() && targetFile.length() > 0L) {
                return@withContext Result.success(targetFile)
            }

            when {
                mediaUrl.startsWith("data:") -> {
                    val commaIndex = mediaUrl.indexOf(',')
                    if (commaIndex <= 0) {
                        return@withContext Result.failure(IllegalArgumentException("Invalid inline media payload."))
                    }
                    val b64 = mediaUrl.substring(commaIndex + 1)
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    targetFile.writeBytes(bytes)
                    Result.success(targetFile)
                }

                mediaUrl.startsWith(MEDIA_SCHEME_PREFIX) -> {
                    val uid = Firebase.auth.currentUser?.uid
                        ?: return@withContext Result.failure(IllegalStateException("Sign in required to load media."))
                    val remainder = mediaUrl.removePrefix(MEDIA_SCHEME_PREFIX)
                    val parts = remainder.split("/")
                    if (parts.size < 3 || parts[1] != "media") {
                        return@withContext Result.failure(IllegalArgumentException("Malformed media URI."))
                    }
                    val conversationId = parts[0]
                    val mediaId = parts[2]
                    val db = getFirestore(context)
                    val snap = db.collection("conversations")
                        .document(conversationId)
                        .collection("media")
                        .document(mediaId)
                        .collection("chunks")
                        .whereArrayContains("participantUids", uid)
                        .get()
                        .await()

                    val sortedDocs = snap.documents.sortedBy { it.getLong("chunkIndex") ?: 0L }
                    if (sortedDocs.isEmpty()) {
                        return@withContext Result.failure(IllegalStateException("Media chunks not found."))
                    }
                    targetFile.outputStream().use { out ->
                        sortedDocs.forEach { doc ->
                            val chunkB64 = doc.getString("data").orEmpty()
                            if (chunkB64.isNotEmpty()) {
                                out.write(Base64.decode(chunkB64, Base64.DEFAULT))
                            }
                        }
                    }
                    Result.success(targetFile)
                }

                mediaUrl.startsWith(STORY_MEDIA_SCHEME_PREFIX) -> {
                    val uid = Firebase.auth.currentUser?.uid
                        ?: return@withContext Result.failure(IllegalStateException("Sign in required to load story video."))
                    val mediaId = mediaUrl.removePrefix(STORY_MEDIA_SCHEME_PREFIX).trim('/')
                    if (mediaId.isBlank()) {
                        return@withContext Result.failure(IllegalArgumentException("Malformed story media URI."))
                    }
                    val db = getFirestore(context)
                    val snap = db.collection("storyMedia")
                        .document(mediaId)
                        .collection("chunks")
                        .whereArrayContains("visibleToUids", uid)
                        .get()
                        .await()

                    val sortedDocs = snap.documents.sortedBy { it.getLong("chunkIndex") ?: 0L }
                    if (sortedDocs.isEmpty()) {
                        return@withContext Result.failure(IllegalStateException("Story video chunks not found."))
                    }
                    targetFile.outputStream().use { out ->
                        sortedDocs.forEach { doc ->
                            val chunkB64 = doc.getString("data").orEmpty()
                            if (chunkB64.isNotEmpty()) {
                                out.write(Base64.decode(chunkB64, Base64.DEFAULT))
                            }
                        }
                    }
                    Result.success(targetFile)
                }

                else -> Result.failure(IllegalArgumentException("Unsupported offline media URL."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveMediaToDownloads(
        context: Context,
        url: String,
        fileName: String,
        mimeType: String?,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val safeName = fileName.ifBlank { "shongi_file_${System.currentTimeMillis()}" }
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")

            if (url.startsWith("http://") || url.startsWith("https://")) {
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val request = DownloadManager.Request(Uri.parse(url))
                    .setTitle(safeName)
                    .setDescription("Downloading file from SHONGI")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
                if (!mimeType.isNullOrBlank()) {
                    request.setMimeType(mimeType)
                }
                dm.enqueue(request)
                return@withContext Result.success("Downloading $safeName...")
            }

            val cached = resolveMediaToCacheFile(context, url, safeName).getOrThrow()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType ?: "application/octet-stream")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/SHONGI")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Could not create Downloads entry."))
                resolver.openOutputStream(itemUri)?.use { out ->
                    cached.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                Result.success("Saved to Downloads/SHONGI/$safeName")
            } else {
                val destDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                destDir.mkdirs()
                val dest = File(destDir, safeName)
                cached.copyTo(dest, overwrite = true)
                Result.success("Saved $safeName")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractConversationId(storagePath: String): String? {
        val parts = storagePath.trim('/').split('/')
        return if (parts.size >= 2 && parts[0] == "conversations") parts[1] else null
    }

    private fun readAllBytes(context: Context, uri: Uri): ByteArray? {
        if (uri.scheme == "file") {
            val f = File(uri.path.orEmpty())
            return if (f.exists()) f.readBytes() else null
        }
        return context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    }

    private fun compressImageToJpeg(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int,
        targetMaxBytes: Int,
    ): ByteArray? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxDimensionPx * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = openStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: return null

            val rotationDeg = readExifRotationDegrees(context, uri)
            val oriented = if (rotationDeg != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDeg) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val w = oriented.width
            val h = oriented.height
            val scale = minOf(1f, maxDimensionPx.toFloat() / maxOf(w, h).toFloat())
            val scaled = if (scale < 0.99f) {
                val nw = (w * scale).toInt().coerceAtLeast(1)
                val nh = (h * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(oriented, nw, nh, true).also {
                    if (it != oriented) oriented.recycle()
                }
            } else {
                oriented
            }

            val baos = ByteArrayOutputStream()
            var resultBytes: ByteArray = ByteArray(0)
            for (quality in listOf(84, 72, 60, 48, 36, 26)) {
                baos.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                resultBytes = baos.toByteArray()
                if (resultBytes.size <= targetMaxBytes) break
            }
            scaled.recycle()
            resultBytes.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        return runCatching {
            openStream(context, uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
    }

    private fun openStream(context: Context, uri: Uri) =
        if (uri.scheme == "file") File(uri.path.orEmpty()).inputStream()
        else context.contentResolver.openInputStream(uri)

    private fun guessExtFromUrl(url: String): String {
        if (url.startsWith("data:")) {
            val mime = url.substringAfter("data:").substringBefore(";").lowercase()
            return when {
                mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                mime.contains("png") -> "png"
                mime.contains("mp4") && mime.startsWith("audio") -> "m4a"
                mime.contains("mp4") -> "mp4"
                mime.contains("pdf") -> "pdf"
                else -> "bin"
            }
        }
        return ""
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    companion object {
        const val MEDIA_SCHEME_PREFIX = "siamchat-media://conversations/"
        const val STORY_MEDIA_SCHEME_PREFIX = "siamchat-media://storyMedia/"
        private const val CACHE_FOLDER = "media_cache"
        private const val MAX_INLINE_RAW_BYTES = 420 * 1024
        private const val CHUNK_RAW_BYTES = 420 * 1024
        private const val MAX_CHUNKS = 55

        fun decodeInlineDataUri(url: String?): ByteArray? {
            if (url.isNullOrBlank() || !url.startsWith("data:")) return null
            val comma = url.indexOf(',')
            if (comma <= 0) return null
            return runCatching {
                Base64.decode(url.substring(comma + 1), Base64.DEFAULT)
            }.getOrNull()
        }

        fun calculateCacheBytes(context: Context): Long {
            val dirs = listOf(
                File(context.cacheDir, CACHE_FOLDER),
                File(context.cacheDir, "image_cache"),
            )
            var total = 0L
            dirs.forEach { dir ->
                if (dir.exists()) {
                    dir.walkTopDown().filter { it.isFile }.forEach { total += it.length() }
                }
            }
            context.cacheDir.listFiles()?.filter { it.isFile && it.name.startsWith("voice_") }
                ?.forEach { total += it.length() }
            return total
        }

        fun clearMediaCache(context: Context) {
            File(context.cacheDir, CACHE_FOLDER).deleteRecursively()
            File(context.cacheDir, "image_cache").deleteRecursively()
            context.cacheDir.listFiles()?.filter { it.isFile && it.name.startsWith("voice_") }
                ?.forEach { it.delete() }
        }
    }
}
