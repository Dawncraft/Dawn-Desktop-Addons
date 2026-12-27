import io.github.dawncraft.desktopaddons.wallpaper.data.WallpaperAssetImporter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WallpaperAssetImporterTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun modelArchiveKeepsNestedDependenciesAndSkipsUnrelatedFiles() {
        val dest = temp.newFolder()
        val model = byteArrayOf(1, 2, 3)
        val buffer = byteArrayOf(0, -1, 3)
        val texture = byteArrayOf(4, 7)
        val archive = zipOf(
            "scene\\Model.GLTF" to model,
            "scene\\buffers/mesh.bin" to buffer,
            "scene/textures/base.KTX2" to texture,
            "scene/.cache/hidden.png" to texture,
            "__MACOSX/scene/base.png" to texture,
            "scene/model.moc3" to model,
        )

        WallpaperAssetImporter.unzipSafely(archive, dest, WallpaperAssetImporter::isAllowedModel3DEntry)

        assertArrayEquals(model, File(dest, "scene/Model.GLTF").readBytes())
        assertArrayEquals(buffer, File(dest, "scene/buffers/mesh.bin").readBytes())
        assertArrayEquals(texture, File(dest, "scene/textures/base.KTX2").readBytes())
        assertEquals(
            setOf("scene/Model.GLTF", "scene/buffers/mesh.bin", "scene/textures/base.KTX2"),
            dest.walkTopDown().filter { it.isFile }.map { it.relativeTo(dest).invariantSeparatorsPath }.toSet(),
        )
    }

    @Test
    fun backslashTraversalCannotWriteToSiblingDirectoryWithSamePrefix() {
        val dest = temp.newFolder("scene")
        val sibling = temp.newFolder("scene-backup")
        val archive = zipOf("..\\scene-backup\\model.glb" to byteArrayOf(1))

        assertThrows(SecurityException::class.java) {
            WallpaperAssetImporter.unzipSafely(archive, dest, WallpaperAssetImporter::isAllowedModel3DEntry)
        }
        assertFalse(File(sibling, "model.glb").exists())
    }

    @Test
    fun cubismModelsRequireTexturesInTheirOwnDirectory() {
        File(temp.root, "texture.png").writeText("unrelated texture")
        for (extension in listOf("moc", "moc3")) {
            val modelDir = temp.newFolder(extension)
            File(modelDir, "model.$extension").writeText("model")
        }

        assertNull(WallpaperAssetImporter.parseLive2DDirectory(temp.root))
    }

    @Test
    fun invalidCubism5PackageFallsBackToValidCubism2Package() {
        val cubism5Dir = temp.newFolder("cubism5")
        File(cubism5Dir, "model.model3.json").writeText("{invalid json}")
        File(cubism5Dir, "model.moc3").writeText("model without textures")
        val cubism2Dir = temp.newFolder("cubism2")
        File(cubism2Dir, "model.moc").writeText("model")
        File(cubism2Dir, "texture.png").writeText("texture")

        val (baseDir, meta) = requireNotNull(WallpaperAssetImporter.parseLive2DDirectory(temp.root))

        assertEquals(cubism2Dir, baseDir)
        assertEquals(2, meta.cubismVersion)
        assertEquals("model.moc", meta.mocFile)
        assertEquals(listOf("texture.png"), meta.textureFiles)
    }

    @Test
    fun cubism2ManifestKeepsIdleFirstAndDeduplicatesReferencedFiles() {
        val modelDir = temp.newFolder("model")
        for (name in listOf("model.moc", "tex.png", "idle.mtn", "tap.mtn", "smile.exp", "unused.mtn")) {
            File(modelDir, name).writeText(name)
        }
        File(modelDir, "model.json").writeText(
            """
            {
              "model": "model.moc",
              "textures": ["missing.png", "tex.png"],
              "motions": {
                "Tap": [{"file":"tap.mtn"}, {"file":"idle.mtn"}, {"file":"missing.mtn"}],
                "Idle": [{"file":"idle.mtn"}]
              },
              "expressions": [{"file":"smile.exp"}, {"file":"smile.exp"}],
              "physics": "missing.json"
            }
            """.trimIndent(),
        )

        val (_, meta) = requireNotNull(WallpaperAssetImporter.parseLive2DDirectory(temp.root))

        assertEquals(listOf("tex.png"), meta.textureFiles)
        assertEquals(listOf("idle.mtn", "tap.mtn"), meta.motionFiles)
        assertEquals(listOf("smile.exp"), meta.expressionFiles)
        assertNull(meta.physicsFile)
    }

    @Test
    fun cubism5ManifestSkipsIncompleteEntriesWithoutScanningUnlistedFiles() {
        for (name in listOf("model.moc3", "tex.png", "unused.png", "tap.motion3.json", "unused.exp3.json")) {
            temp.newFile(name)
        }
        temp.newFile("model.model3.json").writeText(
            """
            {
              "FileReferences": {
                "Moc": "model.moc3",
                "Textures": [null, "tex.png"],
                "Motions": {
                  "Idle": null,
                  "Tap": [null, {}, {"File":"tap.motion3.json", "FadeInTime":0.5}]
                },
                "Expressions": null
              }
            }
            """.trimIndent(),
        )

        val (_, meta) = requireNotNull(WallpaperAssetImporter.parseLive2DDirectory(temp.root))

        assertEquals("model.model3.json", meta.modelJsonFile)
        assertEquals(listOf("tex.png"), meta.textureFiles)
        assertEquals(listOf("tap.motion3.json"), meta.motionFiles)
        assertTrue(meta.expressionFiles.isEmpty())
    }

    @Test
    fun parseLive2DDirectoryWithoutModelJson() {
        val tempDir = Files.createTempDirectory("l2d_scan").toFile()
        try {
            File(tempDir, "model.moc").writeBytes(byteArrayOf(1, 2, 3))
            File(tempDir, "texture_00.png").writeBytes(byteArrayOf(4, 5))
            File(tempDir, "texture_01.png").writeBytes(byteArrayOf(6, 7))
            File(tempDir, "action").mkdirs()
            File(tempDir, "action/idle.mtn").writeText("motion")
            File(tempDir, "action/happy.mtn").writeText("motion")
            File(tempDir, "expression").mkdirs()
            File(tempDir, "expression/smile.exp").writeText("{}")
            File(tempDir, "physics.json").writeText("{}")

            val parsed = WallpaperAssetImporter.parseLive2DDirectory(tempDir)
            assertNotNull(parsed)
            val (_, meta) = parsed!!
            assertEquals("model.moc", meta.mocFile)
            assertEquals(listOf("texture_00.png", "texture_01.png"), meta.textureFiles)
            assertEquals("action/idle.mtn", meta.motionFiles.first())
            assertEquals(listOf("expression/smile.exp"), meta.expressionFiles)
            assertEquals("physics.json", meta.physicsFile)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test(expected = SecurityException::class)
    fun unzipBlocksPathTraversal() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("../evil.txt"))
            zos.write("bad".toByteArray())
            zos.closeEntry()
        }
        val tempDir = Files.createTempDirectory("zip_test").toFile()
        try {
            WallpaperAssetImporter.unzipSafely(ByteArrayInputStream(baos.toByteArray()), tempDir)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun parseCubism5Model3JsonDirectory() {
        val tempDir = Files.createTempDirectory("l2d_c5").toFile()
        try {
            File(tempDir, "Hiyori.moc3").writeBytes(byteArrayOf(1, 2, 3))
            File(tempDir, "Hiyori.2048").mkdirs()
            File(tempDir, "Hiyori.2048/texture_00.png").writeBytes(byteArrayOf(4, 5))
            File(tempDir, "motions").mkdirs()
            File(tempDir, "motions/tap.motion3.json").writeText("{}")
            File(tempDir, "motions/idle.motion3.json").writeText("{}")
            File(tempDir, "expressions").mkdirs()
            File(tempDir, "expressions/happy.exp3.json").writeText("{}")
            File(tempDir, "Hiyori.physics3.json").writeText("{}")
            File(tempDir, "Hiyori.pose3.json").writeText("{}")
            File(tempDir, "Hiyori.model3.json").writeText(
                """
                {
                    "Version": 3,
                    "FileReferences": {
                        "Moc": "Hiyori.moc3",
                        "Textures": ["Hiyori.2048/texture_00.png"],
                        "Physics": "Hiyori.physics3.json",
                        "Pose": "Hiyori.pose3.json",
                        "Expressions": [{"Name": "Happy", "File": "expressions/happy.exp3.json"}],
                        "Motions": {
                            "TapBody": [{"File": "motions/tap.motion3.json"}],
                            "Idle": [{"File": "motions/idle.motion3.json"}]
                        }
                    }
                }
                """.trimIndent(),
            )

            val parsed = WallpaperAssetImporter.parseLive2DDirectory(tempDir)
            assertNotNull(parsed)
            val (_, meta) = parsed!!
            assertEquals(5, meta.cubismVersion)
            assertEquals("Hiyori.model3.json", meta.modelJsonFile)
            assertEquals("Hiyori.moc3", meta.mocFile)
            assertEquals(listOf("Hiyori.2048/texture_00.png"), meta.textureFiles)
            assertEquals("motions/idle.motion3.json", meta.motionFiles.first())
            assertEquals(listOf("expressions/happy.exp3.json"), meta.expressionFiles)
            assertEquals("Hiyori.physics3.json", meta.physicsFile)
            assertEquals("Hiyori.pose3.json", meta.poseFile)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun parseCubism5FallbackWithoutModel3Json() {
        val tempDir = Files.createTempDirectory("l2d_c5_fallback").toFile()
        try {
            File(tempDir, "avatar.moc3").writeBytes(byteArrayOf(1, 2, 3))
            File(tempDir, "texture_00.png").writeBytes(byteArrayOf(4, 5))
            File(tempDir, "idle.motion3.json").writeText("{}")
            File(tempDir, "smile.exp3.json").writeText("{}")
            File(tempDir, "avatar.physics3.json").writeText("{}")
            File(tempDir, "avatar.pose3.json").writeText("{}")

            val parsed = WallpaperAssetImporter.parseLive2DDirectory(tempDir)
            assertNotNull(parsed)
            val (_, meta) = parsed!!
            assertEquals(5, meta.cubismVersion)
            assertEquals(null, meta.modelJsonFile)
            assertEquals("avatar.moc3", meta.mocFile)
            assertEquals(listOf("idle.motion3.json"), meta.motionFiles)
            assertEquals(listOf("smile.exp3.json"), meta.expressionFiles)
            assertEquals("avatar.physics3.json", meta.physicsFile)
            assertEquals("avatar.pose3.json", meta.poseFile)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun parseCubism5IgnoresMacOsJunkAndUtf8Bom() {
        val tempDir = Files.createTempDirectory("l2d_c5_bom").toFile()
        try {
            File(tempDir, "__MACOSX/Model").mkdirs()
            File(tempDir, "__MACOSX/Model/._Model.model3.json").writeBytes(byteArrayOf(0, 5, 22, 7))
            File(tempDir, "Model").mkdirs()
            File(tempDir, "Model/._Model.moc3").writeBytes(byteArrayOf(0, 5, 22, 7))
            File(tempDir, "Model/Model.moc3").writeBytes(byteArrayOf(1, 2, 3))
            File(tempDir, "Model/tex.png").writeBytes(byteArrayOf(4, 5))
            File(tempDir, "Model/Model.model3.json").writeText(
                "\uFEFF" + """{"Version":3,"FileReferences":{"Moc":"Model.moc3","Textures":["tex.png"]}}""",
            )

            val parsed = WallpaperAssetImporter.parseLive2DDirectory(tempDir)
            assertNotNull(parsed)
            val (_, meta) = parsed!!
            assertEquals(5, meta.cubismVersion)
            assertEquals("Model.model3.json", meta.modelJsonFile)
            assertEquals("Model.moc3", meta.mocFile)
            assertEquals(listOf("tex.png"), meta.textureFiles)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun unzipWhitelistSkipsDisallowedFilesAndBlocksJsonTraversal() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun add(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray())
                zos.closeEntry()
            }
            add("__MACOSX/Model/._Model.model3.json", "junk")
            add("Model/.DS_Store", "junk")
            add("Model/readme.txt", "text")
            add("Model/voice.wav", "audio")
            add("Model/source.psd", "psd")
            add("Model/Model.moc3", "moc")
            add("Model/tex.png", "png")
            add(
                "Model/Model.model3.json",
                """{"Version":3,"FileReferences":{"Moc":"Model.moc3","Textures":["tex.png","../escape.png"]}}""",
            )
        }
        val tempDir = Files.createTempDirectory("l2d_wl").toFile()
        try {
            File(tempDir, "escape.png").writeText("outside")
            val extractDir = File(tempDir, "sub").apply { mkdirs() }
            WallpaperAssetImporter.unzipSafely(
                ByteArrayInputStream(baos.toByteArray()),
                extractDir,
                WallpaperAssetImporter::isAllowedLive2DEntry,
            )
            assertTrue(File(extractDir, "Model/Model.moc3").isFile)
            assertTrue(File(extractDir, "Model/tex.png").isFile)
            assertEquals(false, File(extractDir, "__MACOSX").exists())
            assertEquals(false, File(extractDir, "Model/.DS_Store").exists())
            assertEquals(false, File(extractDir, "Model/readme.txt").exists())
            assertEquals(false, File(extractDir, "Model/voice.wav").exists())
            assertEquals(false, File(extractDir, "Model/source.psd").exists())

            val parsed = WallpaperAssetImporter.parseLive2DDirectory(extractDir)
            assertNotNull(parsed)
            assertEquals(listOf("tex.png"), parsed!!.second.textureFiles)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun parseCubism2ModelJsonHandlesBackslashesAndBom() {
        val tempDir = Files.createTempDirectory("l2d_c2_json").toFile()
        try {
            File(tempDir, "textures").mkdirs()
            File(tempDir, "textures/tex_00.png").writeBytes(byteArrayOf(1, 2))
            File(tempDir, "model.moc").writeBytes(byteArrayOf(3, 4))
            File(tempDir, "model.json").writeText(
                "\uFEFF" + """{"model":"model.moc","textures":["textures\\tex_00.png"]}""",
            )
            val parsed = WallpaperAssetImporter.parseLive2DDirectory(tempDir)
            assertNotNull(parsed)
            val (_, meta) = parsed!!
            assertEquals(2, meta.cubismVersion)
            assertEquals(listOf("textures/tex_00.png"), meta.textureFiles)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun zipOf(vararg entries: Pair<String, ByteArray>): InputStream {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            for ((path, content) in entries) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content)
                zip.closeEntry()
            }
        }
        return bytes.toByteArray().inputStream()
    }
}
