package io.github.dawncraft.desktopaddons.wallpaper.data

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNames
import java.io.File

@OptIn(ExperimentalSerializationApi::class)
internal class Live2DParser(private val files: Set<File>) {
    @Serializable
    private data class Model3Config(
        @SerialName("FileReferences") val references: FileReferences,
    )

    @Serializable
    private data class FileReferences(
        @JsonNames("Moc") val model: String,
        @JsonNames("Textures") val textures: List<String?>,
        @JsonNames("Motions") val motions: Map<String, List<FileEntry?>?> = emptyMap(),
        @JsonNames("Expressions") val expressions: List<FileEntry?> = emptyList(),
        @JsonNames("Physics") val physics: String? = null,
        @SerialName("Pose") val pose: String? = null,
    )

    @Serializable
    private data class FileEntry(
        @JsonNames("File") val file: String? = null,
    )

    fun parse(): Pair<File, Live2DPackageMeta>? =
        parseVersion(cubism5 = true) ?: parseVersion(cubism5 = false)

    private fun parseVersion(cubism5: Boolean): Pair<File, Live2DPackageMeta>? {
        val suffix = if (cubism5) ".model3.json" else ".model.json"
        val manifest = files.firstOrNull {
            it.name.endsWith(suffix, ignoreCase = true) ||
                (!cubism5 && it.name.equals("model.json", ignoreCase = true))
        }
        if (manifest != null) {
            parseManifest(manifest, cubism5)?.let { return it }
        }

        val extension = if (cubism5) "moc3" else "moc"
        val model = files.firstOrNull { it.extension.equals(extension, ignoreCase = true) } ?: return null
        return scanFiles(model, cubism5)
    }

    private fun parseManifest(manifest: File, cubism5: Boolean): Pair<File, Live2DPackageMeta>? {
        val baseDir = manifest.parentFile ?: return null
        val references = runCatching {
            val text = manifest.readText().removePrefix("\uFEFF")
            if (cubism5) {
                json.decodeFromString<Model3Config>(text).references
            } else {
                json.decodeFromString<FileReferences>(text)
            }
        }.getOrNull() ?: return null

        val basePath = baseDir.canonicalPath + File.separator
        fun resolve(path: String?): String? {
            val normalized = path?.replace('\\', '/')?.trim() ?: return null
            val file = File(baseDir, normalized)
            if (file !in files || !file.canonicalPath.startsWith(basePath)) return null
            return normalized
        }

        val moc = resolve(references.model) ?: return null
        val textures = references.textures.mapNotNull(::resolve)
        if (textures.isEmpty()) return null

        val motions = references.motions.entries
            .sortedByDescending { it.key.contains("idle", ignoreCase = true) }
            .flatMap { it.value.orEmpty() }
            .mapNotNull { resolve(it?.file) }
            .distinct()
        val expressions = references.expressions.mapNotNull { resolve(it?.file) }.distinct()
        return baseDir to Live2DPackageMeta(
            mocFile = moc,
            textureFiles = textures,
            motionFiles = motions,
            expressionFiles = expressions,
            physicsFile = resolve(references.physics),
            poseFile = if (cubism5) resolve(references.pose) else null,
            modelJsonFile = if (cubism5) manifest.name else null,
            cubismVersion = if (cubism5) 5 else 2,
        )
    }

    private fun scanFiles(model: File, cubism5: Boolean): Pair<File, Live2DPackageMeta>? {
        val baseDir = model.parentFile ?: return null
        val scoped = files.filter { it.startsWith(baseDir) }
        val sorted = scoped.sortedBy { it.name.lowercase() }
        fun relative(file: File) = file.relativeTo(baseDir).invariantSeparatorsPath

        val textures = sorted.filter { it.extension.lowercase() in TEXTURE_EXTENSIONS }.map(::relative)
        if (textures.isEmpty()) return null

        val motionSuffix = if (cubism5) ".motion3.json" else ".mtn"
        val motions = sorted
            .filter { it.name.endsWith(motionSuffix, ignoreCase = true) }
            .sortedByDescending { it.name.contains("idle", ignoreCase = true) }
            .map(::relative)
        val expressions = sorted.filter {
            if (cubism5) it.name.endsWith(".exp3.json", ignoreCase = true)
            else it.extension.equals("exp", ignoreCase = true) || it.name.endsWith(".exp.json", ignoreCase = true)
        }.map(::relative)
        val physics = scoped.firstOrNull {
            if (cubism5) it.name.endsWith(".physics3.json", ignoreCase = true)
            else it.name.contains("physics", ignoreCase = true) && it.extension.equals("json", ignoreCase = true)
        }
        val pose = scoped.firstOrNull { cubism5 && it.name.endsWith(".pose3.json", ignoreCase = true) }
        return baseDir to Live2DPackageMeta(
            mocFile = model.name,
            textureFiles = textures,
            motionFiles = motions,
            expressionFiles = expressions,
            physicsFile = physics?.let(::relative),
            poseFile = pose?.let(::relative),
            cubismVersion = if (cubism5) 5 else 2,
        )
    }

    private companion object {
        val TEXTURE_EXTENSIONS = setOf("png", "webp", "jpg", "jpeg")
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
    }
}
