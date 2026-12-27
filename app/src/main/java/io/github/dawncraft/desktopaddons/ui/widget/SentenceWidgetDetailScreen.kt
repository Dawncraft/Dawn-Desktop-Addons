package io.github.dawncraft.desktopaddons.ui.widget

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.appwidget.SentenceAppWidget
import io.github.dawncraft.desktopaddons.util.toast
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Pin
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SentenceWidgetDetailScreen(
    onBack: () -> Unit,
    viewModel: WidgetViewModel = viewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsState()
    val canPin = SentenceAppWidget.isPinSupported(context)
    var isSubmitting by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = stringResource(R.string.widget_sentence_card_title),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.padding(start = 12.dp),
                    ) {
                        Symbol(symbol = MiuixIcons.Symbol.Back, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshSentence() },
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Symbol(
                            symbol = MiuixIcons.Symbol.Refresh,
                            contentDescription = stringResource(R.string.widget_refresh),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            SentenceWidgetEditorContent(
                source = state.source,
                sid = state.sid,
                sentence = state.sentence,
                isLoading = state.isLoading,
                onSourceChange = viewModel::selectSource,
                onSidChange = viewModel::updateSid,
                previewHeight = 176.dp,
            )

            Spacer(modifier = Modifier.weight(1f))

            if (canPin) {
                Button(
                    enabled = !isSubmitting,
                    onClick = {
                        isSubmitting = true
                        scope.launch {
                            val result = validateSentenceWidgetConfig(
                                context = context,
                                source = state.source,
                                rawSid = state.sid,
                                previewSentence = state.sentence,
                            )
                            isSubmitting = false
                            if (result is SentenceConfigValidation.Valid) {
                                if (!SentenceAppWidget.requestPin(context, result.sentence)) {
                                    context.toast(R.string.sentence_pin_failed)
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Symbol(
                        symbol = MiuixIcons.Symbol.Pin,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.widget_add_to_home),
                        color = MiuixTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}
