package io.github.dawncraft.desktopaddons.data

import kotlinx.serialization.Serializable

@Serializable
data class SentenceWidgetConfig(
    val id: Int,
    val source: Sentence.Source = Sentence.Source.Hitokoto,
    val sid: String = "",
)
