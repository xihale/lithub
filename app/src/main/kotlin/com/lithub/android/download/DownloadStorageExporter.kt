package com.lithub.android.download

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import com.lithub.android.core.data.download.DownloadFileExporter
import com.lithub.android.core.data.download.DownloadHashUtils
import com.lithub.android.core.model.ExistingDownloadConflict
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

internal class DownloadStorageException(
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

@Singleton
class DownloadStorageExporter
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : DownloadFileExporter {
        suspend fun inspectExistingFile(
            fileName: String,
            expectedSha256: String?,
        ): ExistingDownloadConflict? =
            withContext(Dispatchers.IO) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    inspectViaMediaStore(fileName, expectedSha256)
                } else {
                    inspectLegacy(fileName, expectedSha256)
                }
            }

        override suspend fun export(
            partFile: File,
            fileName: String,
            mimeType: String?,
            overwriteExisting: Boolean,
        ): String =
            withContext(Dispatchers.IO) {
                val resolvedMime = resolveMimeType(fileName, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    exportViaMediaStore(partFile, fileName, resolvedMime, overwriteExisting)
                } else {
                    exportLegacy(partFile, fileName, overwriteExisting)
                }
            }

        @RequiresApi(Build.VERSION_CODES.Q)
        private fun inspectViaMediaStore(
            fileName: String,
            expectedSha256: String?,
        ): ExistingDownloadConflict? {
            val resolver = context.contentResolver
            val projection =
                arrayOf(
                    MediaStore.Downloads._ID,
                    MediaStore.Downloads.SIZE,
                )
            val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.IS_PENDING} = 0"
            val selectionArgs = arrayOf(fileName)
            val sortOrder = "${MediaStore.Downloads.DATE_MODIFIED} DESC"

            val match =
                runCatching {
                    resolver
                        .query(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                            projection,
                            selection,
                            selectionArgs,
                            sortOrder,
                        )?.use { cursor ->
                            if (!cursor.moveToFirst()) return@use null
                            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
                            val id = cursor.getLong(idCol)
                            val size = cursor.getLong(sizeCol)
                            ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id) to size
                        }
                }.getOrNull() ?: return null

            val (uri, sizeBytes) = match
            if (expectedSha256.isNullOrBlank()) {
                return ExistingDownloadConflict(
                    fileName = fileName,
                    existingUri = uri.toString(),
                    existingSizeBytes = sizeBytes,
                    hashVerifiedMatch = false,
                    hashMismatch = false,
                )
            }

            val localSha256 =
                runCatching {
                    resolver.openInputStream(uri)?.use { input ->
                        DownloadHashUtils.computeSha256Hex(input)
                    }
                }.getOrNull()

            return ExistingDownloadConflict(
                fileName = fileName,
                existingUri = uri.toString(),
                existingSizeBytes = sizeBytes,
                hashVerifiedMatch = localSha256 != null && localSha256.equals(expectedSha256, ignoreCase = true),
                hashMismatch = localSha256 != null && !localSha256.equals(expectedSha256, ignoreCase = true),
                expectedSha256 = expectedSha256,
                localSha256 = localSha256,
            )
        }

        @Suppress("DEPRECATION")
        private fun inspectLegacy(
            fileName: String,
            expectedSha256: String?,
        ): ExistingDownloadConflict? {
            val targetDir = resolveLegacyDownloadDir()
            val existing = File(targetDir, fileName)
            if (!existing.isFile) return null

            if (expectedSha256.isNullOrBlank()) {
                return ExistingDownloadConflict(
                    fileName = fileName,
                    existingUri = Uri.fromFile(existing).toString(),
                    existingSizeBytes = existing.length(),
                    hashVerifiedMatch = false,
                    hashMismatch = false,
                )
            }

            val localSha256 =
                runCatching {
                    DownloadHashUtils.computeSha256Hex(existing)
                }.getOrNull()

            return ExistingDownloadConflict(
                fileName = fileName,
                existingUri = Uri.fromFile(existing).toString(),
                existingSizeBytes = existing.length(),
                hashVerifiedMatch = localSha256 != null && localSha256.equals(expectedSha256, ignoreCase = true),
                hashMismatch = localSha256 != null && !localSha256.equals(expectedSha256, ignoreCase = true),
                expectedSha256 = expectedSha256,
                localSha256 = localSha256,
            )
        }

        @RequiresApi(Build.VERSION_CODES.Q)
        private fun exportViaMediaStore(
            partFile: File,
            fileName: String,
            mimeType: String,
            overwriteExisting: Boolean,
        ): String {
            val resolver = context.contentResolver
            if (overwriteExisting) {
                val existingUri = findMediaStoreUriByName(fileName)
                if (existingUri != null) {
                    val overwritten =
                        runCatching {
                            resolver.openOutputStream(existingUri, "wt")?.use { out ->
                                partFile.inputStream().use { input ->
                                    input.copyTo(out, bufferSize = 32 * 1024)
                                }
                            } ?: throw DownloadStorageException("Failed to open existing MediaStore stream")
                            existingUri.toString()
                        }.onFailure { error ->
                            Timber.w(
                                error,
                                "Could not overwrite MediaStore entry %s in place; falling back to new entry",
                                existingUri,
                            )
                        }.getOrNull()
                    if (overwritten != null) {
                        return overwritten
                    }
                }
            }

            val values =
                ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
            val uri =
                resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw DownloadStorageException("Failed to create MediaStore entry for $fileName")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    partFile.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 32 * 1024)
                    }
                } ?: throw DownloadStorageException("Failed to open MediaStore output stream for $fileName")

                val publishValues =
                    ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                resolver.update(uri, publishValues, null, null)
                return uri.toString()
            } catch (e: DownloadStorageException) {
                runCatching { resolver.delete(uri, null, null) }.fold(onSuccess = {}, onFailure = {})
                throw e
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }.fold(onSuccess = {}, onFailure = {})
                throw DownloadStorageException("Failed to export $fileName via MediaStore", e)
            }
        }

        @RequiresApi(Build.VERSION_CODES.Q)
        private fun findMediaStoreUriByName(fileName: String): Uri? {
            val resolver = context.contentResolver
            val projection = arrayOf(MediaStore.Downloads._ID)
            val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.IS_PENDING} = 0"
            return runCatching {
                resolver
                    .query(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        projection,
                        selection,
                        arrayOf(fileName),
                        "${MediaStore.Downloads.DATE_MODIFIED} DESC",
                    )?.use { cursor ->
                        if (!cursor.moveToFirst()) return@use null
                        val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID))
                        ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
                    }
            }.getOrNull()
        }

        @Suppress("DEPRECATION")
        private fun exportLegacy(
            partFile: File,
            fileName: String,
            overwriteExisting: Boolean,
        ): String {
            val targetDir = resolveLegacyDownloadDir()
            val destFile =
                if (overwriteExisting) {
                    File(targetDir, fileName)
                } else {
                    resolveUniqueFile(targetDir, fileName)
                }
            try {
                partFile.inputStream().use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                }
            } catch (e: Exception) {
                throw DownloadStorageException("Failed to export $fileName to legacy storage", e)
            }
            return Uri.fromFile(destFile).toString()
        }

        @Suppress("DEPRECATION")
        private fun resolveLegacyDownloadDir(): File {
            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            return if (publicDir != null && (publicDir.exists() || publicDir.mkdirs()) && publicDir.canWrite()) {
                publicDir
            } else {
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: File(context.filesDir, "downloads").apply { mkdirs() }
            }
        }

        private fun resolveUniqueFile(
            dir: File,
            fileName: String,
        ): File {
            var candidate = File(dir, fileName)
            if (!candidate.exists()) return candidate
            val dotIndex = fileName.lastIndexOf('.')
            val base = if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
            val ext = if (dotIndex > 0) fileName.substring(dotIndex) else ""
            var index = 1
            while (candidate.exists()) {
                candidate = File(dir, "$base ($index)$ext")
                index++
            }
            return candidate
        }

        private fun resolveMimeType(
            fileName: String,
            serverMime: String?,
        ): String {
            if (!serverMime.isNullOrBlank() && serverMime != "application/octet-stream") {
                return serverMime
            }
            val ext = fileName.substringAfterLast('.', "").lowercase()
            val fromExt =
                if (ext.isNotEmpty()) {
                    MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                } else {
                    null
                }
            return fromExt ?: serverMime?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
        }
    }
