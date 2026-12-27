package io.github.dawncraft.desktopaddons.api

import io.github.dawncraft.desktopaddons.data.Sentence
import io.github.dawncraft.desktopaddons.util.apiCall
import io.github.dawncraft.desktopaddons.util.apiJson
import io.github.dawncraft.desktopaddons.util.encodeToRequestBody
import io.github.dawncraft.desktopaddons.util.getJson
import io.github.dawncraft.desktopaddons.util.httpClient
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

object SentenceApi {
    suspend fun getSentence(source: Sentence.Source, sid: String): Sentence? = apiCall {
        when (source) {
            Sentence.Source.Hitokoto -> httpClient.getJson<Hitokoto>("https://v1.hitokoto.cn/").toSentence()
            Sentence.Source.Dawncraft -> {
                if (sid.isBlank()) {
                    DawnApi.call("sentence").requireData<DawnSentence>().toSentence()
                } else {
                    val id = sid.trim().toIntOrNull() ?: return@apiCall null
                    fetchSentences(id - 1, 1).firstOrNull()
                }
            }
        }
    }.getOrNull()

    suspend fun getSentences(id: Int, count: Int): List<Sentence>? =
        apiCall { fetchSentences(id, count) }.getOrNull()

    private fun fetchSentences(id: Int, count: Int): List<Sentence> =
        DawnApi.call("sentence/get?id=$id&count=$count")
            .requireData<List<DawnSentence>>()
            .map { it.toSentence() }

    suspend fun addSentence(
        sentence: String,
        author: String,
        from: String,
    ): Pair<Boolean, String> = apiCall {
        val body = apiJson.encodeToRequestBody(NewSentence(sentence, author, from.ifEmpty { null }))
        val response = DawnApi.call("sentence/add", body)
        (response.code == 0) to response.msg
    }.getOrElse { false to it.localizedMessage.orEmpty() }

    @Serializable
    private data class NewSentence(val sentence: String, val author: String, val from: String? = null)

    @Serializable
    private data class Hitokoto(
        val id: Int,
        val uuid: String,
        val hitokoto: String,
        @SerialName("from_who") val author: String? = null,
        val from: String? = null,
        val creator: String? = null,
    ) {
        fun toSentence() = Sentence(
            id = id,
            uuid = uuid,
            sentence = hitokoto,
            author = author,
            from = from?.ifEmpty { null },
            source = Sentence.Source.Hitokoto,
            committer = creator,
        )
    }

    @Serializable
    private data class DawnSentence(
        val id: Int,
        val sentence: String,
        val author: String? = null,
        val from: String? = null,
        val committerName: String? = null,
    ) {
        fun toSentence() = Sentence(
            id = id,
            uuid = id.toString(),
            sentence = sentence,
            author = author,
            from = from,
            source = Sentence.Source.Dawncraft,
            committer = committerName,
        )
    }
}
