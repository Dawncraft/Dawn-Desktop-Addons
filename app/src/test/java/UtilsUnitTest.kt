import io.github.dawncraft.desktopaddons.util.formatFileSize
import org.junit.Assert.assertEquals
import org.junit.Test

class UtilsUnitTest {
    @Test
    fun formatSizeFormatsBytesAndMegabytes() {
        assertEquals("512.0B", 512.0.formatFileSize())
        assertEquals("1.00KB", 1024L.formatFileSize())
        assertEquals("2.50MB", (2.5 * 1024 * 1024).formatFileSize())
    }
}
