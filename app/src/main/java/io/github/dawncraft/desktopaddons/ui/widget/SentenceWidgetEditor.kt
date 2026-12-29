package io.github.dawncraft.desktopaddons.ui.widget

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.api.SentenceApi
import io.github.dawncraft.desktopaddons.data.Sentence
import io.github.dawncraft.desktopaddons.ui.component.DawnCard
import io.github.dawncraft.desktopaddons.ui.component.DawnDropdownPreference
import io.github.dawncraft.desktopaddons.ui.component.DawnTextField
import io.github.dawncraft.desktopaddons.ui.component.ItemIcon
import io.github.dawncraft.desktopaddons.util.toast
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Link

@Composable
fun SentenceWidgetEditorContent(
    source: Sentence.Source,
    sid: String,
    sentence: Sentence?,
    isLoading: Boolean,
    onSourceChange: (Sentence.Source) -> Unit,
    onSidChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    previewHeight: Dp = 156.dp,
    wrapInCards: Boolean = true,
) {
    val sources = stringArrayResource(R.array.sentence_sources).toList()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SentenceWidgetPreviewBox(
            sentence = sentence,
            isLoading = isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight),
        )

        val dropdown: @Composable () -> Unit = {
            DawnDropdownPreference(
                items = sources,
                selectedIndex = source.ordinal,
                title = stringResource(R.string.sentence_source),
                startAction = { ItemIcon(MiuixIcons.Symbol.Link) },
                onSelectedIndexChange = { idx ->
                    onSourceChange(Sentence.Source.entries[idx])
                },
            )
        }

        if (wrapInCards) {
            DawnCard(modifier = Modifier.fillMaxWidth()) { dropdown() }
        } else {
            dropdown()
        }

        if (source == Sentence.Source.Dawncraft) {
            val sidField: @Composable () -> Unit = {
                DawnTextField(
                    value = sid,
                    onValueChange = onSidChange,
                    label = stringResource(R.string.sentence_number_hint),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (wrapInCards) {
                DawnCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(14.dp),
                ) { sidField() }
            } else {
                sidField()
            }
        }
    }
}

sealed interface SentenceConfigValidation {
    data class Valid(val source: Sentence.Source, val sid: String, val sentence: Sentence?) : SentenceConfigValidation
    data object Invalid : SentenceConfigValidation
}

suspend fun validateSentenceWidgetConfig(
    context: Context,
    source: Sentence.Source,
    rawSid: String,
    previewSentence: Sentence?,
): SentenceConfigValidation {
    val sid = rawSid.trim()
    if (sid.isEmpty()) {
        val target = previewSentence?.copy(source = source, uuid = "") ?: Sentence(source = source)
        return SentenceConfigValidation.Valid(source, "", target)
    }
    if (source != Sentence.Source.Dawncraft) {
        context.toast(R.string.sentence_get_not_implemented)
        return SentenceConfigValidation.Invalid
    }
    val found = SentenceApi.getSentence(source, sid)
    if (found == null) {
        context.toast(R.string.sentence_not_found)
        return SentenceConfigValidation.Invalid
    }
    return SentenceConfigValidation.Valid(source, sid, found)
}
