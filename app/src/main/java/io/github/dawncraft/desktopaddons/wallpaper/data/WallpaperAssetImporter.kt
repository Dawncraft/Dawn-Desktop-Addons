package io.github.dawncraft.desktopaddons.wallpaper.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import io.github.dawncraft.desktopaddons.AppStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream

object WallpaperAssetImporter {
    private const val ASSETS_DIR = "wallpaper_assets"
    private const val THUMBS_DIR = "scene_thumbs"
    private val ALLOWED_LIVE2D_EXTENSIONS = setOf("moc", "moc3", "mtn", "exp", "json", "png", "webp", "jpg", "jpeg")
    private val ALLOWED_MODEL3D_ZIP_EXTENSIONS = setOf("glb", "gltf", "bin", "png", "webp", "jpg", "jpeg", "ktx", "ktx2")
    private val ALLOWED_IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "bmp", "gif", "hdr")
    private val ALLOWED_VIDEO_EXTENSIONS = setOf("mp4", "webm", "mkv", "mov", "m4v")

    fun thumbsDir(context: Context): File = File(context.filesDir, THUMBS_DIR).apply { mkdirs() }

    fun thumbnailFile(context: Context, sceneId: String): File = File(thumbsDir(context), "$sceneId.webp")

    private fun assetsRoot(context: Context): File = File(context.filesDir, ASSETS_DIR).apply { mkdirs() }

    suspend fun importModel3D(context: Context, uri: Uri): Result<ImportedAsset> = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val targetDir = File(assetsRoot(context), id).apply { mkdirs() }
        runCatching {
            val rawName = queryDisplayName(context, uri) ?: "model.glb"
            val ext = rawName.substringAfterLast('.', "").lowercase()
            val modelFile = when (ext) {
                "zip" -> {
                    context.contentResolver.openInputStream(uri)?.use {
                        unzipSafely(it, targetDir, ::isAllowedModel3DEntry)
                    } ?: error("Cannot open stream")
                    targetDir.walkTopDown()
                        .firstOrNull { it.isFile && it.extension.lowercase() in setOf("glb", "gltf") }
                        ?: error("No .glb or .gltf found in zip")
                }
                "glb", "gltf" -> {
                    val out = File(targetDir, sanitizeFileName(rawName))
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        out.outputStream().use { input.copyTo(it) }
                    } ?: error("Cannot open stream")
                    out
                }
                else -> error("Unsupported 3D format: .$ext")
            }
            val asset = ImportedAsset(
                id = id,
                name = rawName.substringBeforeLast('.').ifBlank { "3D Model" },
                kind = AssetKind.MODEL_3D,
                path = modelFile.absolutePath,
                createdAt = System.currentTimeMillis(),
            )
            appendAsset(asset)
            asset
        }.onFailure {
            targetDir.deleteRecursively()
        }
    }

    suspend fun importImage(context: Context, uri: Uri): Result<ImportedAsset> = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val targetDir = File(assetsRoot(context), id).apply { mkdirs() }
        runCatching {
            val rawName = queryDisplayName(context, uri) ?: "image.png"
            val ext = resolveExtension(context, uri, rawName)
            if (ext !in ALLOWED_IMAGE_EXTENSIONS) error("Unsupported image format: .$ext")
            val out = File(targetDir, "image.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { input.copyTo(it) }
            } ?: error("Cannot open stream")
            val asset = ImportedAsset(
                id = id,
                name = rawName.substringBeforeLast('.').ifBlank { "Image" },
                kind = AssetKind.IMAGE_2D,
                path = out.absolutePath,
                previewPath = out.absolutePath,
                createdAt = System.currentTimeMillis(),
            )
            appendAsset(asset)
            asset
        }.onFailure {
            targetDir.deleteRecursively()
        }
    }

    suspend fun importVideo(context: Context, uri: Uri): Result<ImportedAsset> = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val targetDir = File(assetsRoot(context), id).apply { mkdirs() }
        runCatching {
            val rawName = queryDisplayName(context, uri) ?: "video.mp4"
            val ext = resolveExtension(context, uri, rawName)
            if (ext !in ALLOWED_VIDEO_EXTENSIONS) error("Unsupported video format: .$ext")
            val out = File(targetDir, "video.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { input.copyTo(it) }
            } ?: error("Cannot open stream")
            val previewPath = extractVideoThumbnail(out, File(targetDir, "preview.webp"))
            val asset = ImportedAsset(
                id = id,
                name = rawName.substringBeforeLast('.').ifBlank { "Video" },
                kind = AssetKind.VIDEO,
                path = out.absolutePath,
                previewPath = previewPath,
                createdAt = System.currentTimeMillis(),
            )
            appendAsset(asset)
            asset
        }.onFailure {
            targetDir.deleteRecursively()
        }
    }

    private fun extractVideoThumbnail(videoFile: File, outFile: File): String? {
        val retriever = MediaMetadataRetriever()
        return runCatching {
            retriever.setDataSource(videoFile.absolutePath)
            val frame = retriever.getFrameAtTime(0) ?: return null
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            outFile.outputStream().use { frame.compress(format, 85, it) }
            frame.recycle()
            outFile.absolutePath
        }.getOrNull().also {
            try { retriever.release() } catch (_: Throwable) {}
        }
    }

    suspend fun importLive2DZip(context: Context, uri: Uri): Result<ImportedAsset> = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val targetDir = File(assetsRoot(context), id).apply { mkdirs() }
        runCatching {
            val rawName = queryDisplayName(context, uri) ?: "live2d.zip"
            context.contentResolver.openInputStream(uri)?.use {
                unzipSafely(it, targetDir, ::isAllowedLive2DEntry)
            } ?: error("Cannot open stream")
            val (baseDir, meta) = parseLive2DDirectory(targetDir)
                ?: error("No Live2D .moc/.moc3 and textures found in archive")
            val preview = meta.textureFiles.firstOrNull()?.let { File(baseDir, it).absolutePath }
            val asset = ImportedAsset(
                id = id,
                name = rawName.substringBeforeLast('.').ifBlank { "Live2D" },
                kind = AssetKind.LIVE2D,
                path = baseDir.absolutePath,
                previewPath = preview,
                live2dMeta = meta,
                createdAt = System.currentTimeMillis(),
            )
            appendAsset(asset)
            asset
        }.onFailure {
            targetDir.deleteRecursively()
        }
    }

    fun renameAsset(assetId: String, newName: String) {
        val updated = AppStorage.loadImportedAssets().map {
            if (it.id == assetId) it.copy(name = newName) else it
        }
        AppStorage.saveImportedAssets(updated)
    }

    fun deleteAsset(context: Context, assetId: String) {
        val remaining = AppStorage.loadImportedAssets().filterNot { it.id == assetId }
        AppStorage.saveImportedAssets(remaining)
        File(assetsRoot(context), assetId).deleteRecursively()
    }

    internal fun unzipSafely(
        input: InputStream,
        destDir: File,
        isAllowedEntry: (String) -> Boolean = { true },
    ) {
        val canonicalDest = destDir.canonicalPath + File.separator
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val entryName = entry.name.replace('\\', '/')
                val outFile = File(destDir, entryName)
                if (!outFile.canonicalPath.startsWith(canonicalDest)) {
                    throw SecurityException("Zip path traversal blocked: ${entry.name}")
                }
                if (!entry.isDirectory && isAllowedEntry(entryName)) {
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().use { zis.copyTo(it) }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    internal fun isAllowedLive2DEntry(entryPath: String): Boolean =
        isAllowedArchivePath(entryPath, ALLOWED_LIVE2D_EXTENSIONS)

    internal fun isAllowedModel3DEntry(entryPath: String): Boolean =
        isAllowedArchivePath(entryPath, ALLOWED_MODEL3D_ZIP_EXTENSIONS)

    private fun isAllowedArchivePath(entryPath: String, allowedExtensions: Set<String>): Boolean {
        val segments = entryPath.replace('\\', '/').split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return false
        if (segments.any { it == "__MACOSX" || it.startsWith(".") }) return false
        val fileName = segments.last()
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in allowedExtensions
    }

    internal fun parseLive2DDirectory(rootDir: File): Pair<File, Live2DPackageMeta>? {
        val files = rootDir.walkTopDown()
            .filter { it.isFile && isAllowedLive2DEntry(it.relativeTo(rootDir).invariantSeparatorsPath) }
            .toSet()
        return Live2DParser(files).parse()
    }

    private fun appendAsset(asset: ImportedAsset) {
        val updated = listOf(asset) + AppStorage.loadImportedAssets()
        AppStorage.saveImportedAssets(updated)
    }

    private fun resolveExtension(context: Context, uri: Uri, rawName: String): String {
        val fromName = rawName.substringAfterLast('.', "").lowercase()
        if (fromName.isNotEmpty()) return fromName
        val mime = context.contentResolver.getType(uri) ?: return ""
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.lowercase().orEmpty()
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun sanitizeFileName(name: String): String =
        name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
}
