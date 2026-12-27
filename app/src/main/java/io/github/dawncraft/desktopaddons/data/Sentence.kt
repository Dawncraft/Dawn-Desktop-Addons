package io.github.dawncraft.desktopaddons.data

import kotlinx.serialization.Serializable

data class Sentence(
    val id: Int = 0,
    val uuid: String = "",
    val sentence: String = "",
    val author: String? = null,
    val from: String? = null,
    val source: Source = Source.Hitokoto,
    val committer: String? = null,
) {
    fun attribution(separator: String = ", "): String =
        listOfNotNull(author, from).filter { it.isNotEmpty() }.joinToString(separator)

    @Serializable
    enum class Source {
        Hitokoto,
        Dawncraft,
    }
}
