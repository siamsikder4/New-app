package com.example.data.repository

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.google.firebase.Firebase
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.io.File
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
    AVATAR(10L * 1024L * 1024L, "avatars"),
    GROUP_AVATAR(10L * 1024L * 1024L, "groups"),
    IMAGE(15L * 1024L * 1024L, "images"),
    VIDEO(50L * 1024L * 1024L, "videos"),
    DOCUMENT(25L * 1024L * 1024L, "documents"),
    AUDIO(15L * 1024L * 1024L, "audio"),
}

data class LocalFileInfo(
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
)

class StorageRepository {
    private val storage = Firebase.storage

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
    ): Flow<UploadState> = callbackFlow {
        val info = try {
            inspectUri(context, uri, fallbackMime)
        } catch (e: Exception) {
            trySend(UploadState.Error(e.localizedMessage ?: "Unable to read selected file."))
            close()
            return@callbackFlow
        }

        if (info.sizeBytes <= 0L) {
            trySend(UploadState.Error("Selected file is empty."))
            close()
            return@callbackFlow
        }
        if (info.sizeBytes > category.maxBytes) {
            val maxMb = category.maxBytes / (1024 * 1024)
            trySend(UploadState.Error("File exceeds maximum allowed size of ${maxMb} MB."))
            close()
            return@callbackFlow
        }

        val safeName = info.name.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").take(120)
        val uniqueName = "${UUID.randomUUID().toString().take(8)}_$safeName"
        val ref = storage.reference.child("$storagePath/$uniqueName")
        val metadata = StorageMetadata.Builder()
            .setContentType(info.mimeType)
            .build()

        val uploadTask = ref.putFile(uri, metadata)
        uploadTask.addOnProgressListener { snapshot ->
            val total = snapshot.totalByteCount
            val fraction = if (total > 0) {
                (snapshot.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            trySend(UploadState.Progress(fraction = fraction, fileName = info.name))
        }.addOnSuccessListener {
            ref.downloadUrl.addOnSuccessListener { downloadUri ->
                trySend(
                    UploadState.Success(
                        downloadUrl = downloadUri.toString(),
                        fileName = info.name,
                        fileSize = info.sizeBytes,
                        mimeType = info.mimeType,
                    )
                )
                close()
            }.addOnFailureListener { urlError ->
                trySend(
                    UploadState.Error(
                        urlError.localizedMessage
                            ?: "Upload finished, but failed to retrieve download URL."
                    )
                )
                close()
            }
        }.addOnFailureListener { error ->
            val message = error.localizedMessage ?: "Firebase Storage upload failed. Ensure Firebase Storage is enabled in Firebase Console."
            trySend(UploadState.Error(message))
            close()
        }

        awaitClose {
            if (uploadTask.isInProgress) {
                uploadTask.cancel()
            }
        }
    }

    fun enqueueDownload(
        context: Context,
        url: String,
        fileName: String,
        mimeType: String?,
    ): Result<Long> {
        return try {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val safeName = fileName.ifBlank { "siamchat_file_${System.currentTimeMillis()}" }
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle(safeName)
                .setDescription("Downloading file from SiamChat")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
            if (!mimeType.isNullOrBlank()) {
                request.setMimeType(mimeType)
            }
            val downloadId = dm.enqueue(request)
            Result.success(downloadId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
