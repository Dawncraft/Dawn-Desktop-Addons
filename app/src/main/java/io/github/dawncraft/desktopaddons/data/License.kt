package io.github.dawncraft.desktopaddons.data

import android.content.Context
import android.util.Xml
import io.github.dawncraft.desktopaddons.R
import org.xmlpull.v1.XmlPullParser

data class LicenseNotice(
    val name: String,
    val url: String,
    val copyright: String,
    val license: String,
)

fun Context.loadLicenses(): List<LicenseNotice> {
    val notices = mutableListOf<LicenseNotice>()
    resources.openRawResource(R.raw.licenses).use { stream ->
        val parser = Xml.newPullParser()
        parser.setInput(stream, "UTF-8")
        var event = parser.eventType
        var name = ""
        var url = ""
        var copyright = ""
        var license = ""
        var currentTag: String? = null
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    if (currentTag == "notice") {
                        name = ""
                        url = ""
                        copyright = ""
                        license = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text.trim()
                    if (text.isNotEmpty()) {
                        when (currentTag) {
                            "name" -> name = text
                            "url" -> url = text
                            "copyright" -> copyright = text
                            "license" -> license = text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "notice" && name.isNotEmpty()) {
                        notices.add(LicenseNotice(name, url, copyright, license))
                    }
                    currentTag = null
                }
            }
            event = parser.next()
        }
    }
    return notices
}
