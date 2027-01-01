package io.github.dawncraft.desktopaddons.ui.widget

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.appwidget.SentenceAppWidget
import io.github.dawncraft.desktopaddons.ui.component.DawnTopAppBar
import io.github.dawncraft.desktopaddons.ui.component.DawnTopBarIconButton
import io.github.dawncraft.desktopaddons.ui.component.adaptiveHorizontalPadding
import io.github.dawncraft.desktopaddons.ui.theme.rememberScreenBackdrop
import io.github.dawncraft.desktopaddons.ui.theme.screenBackdrop
import io.github.dawncraft.desktopaddons.util.toast
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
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

    val scrollState = rememberScrollState()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberScreenBackdrop()
    val horizontalPadding = adaptiveHorizontalPadding(minPadding = 16.dp)

    Scaffold(
        topBar = {
            DawnTopAppBar(
                title = stringResource(R.string.widget_sentence_card_title),
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                isContentScrolled = scrollState.canScrollBackward,
                onBack = onBack,
                actions = {
                    DawnTopBarIconButton(
                        symbol = MiuixIcons.Symbol.Refresh,
                        onClick = { viewModel.refreshSentence() },
                        contentDescription = stringResource(R.string.widget_refresh),
                        plainModifier = Modifier.padding(end = 12.dp),
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .screenBackdrop(backdrop)
                .padding(bottom = innerPadding.calculateBottomPadding() + 12.dp),
        ) {
            SentenceWidgetEditorContent(
                modifier = Modifier
                    .weight(1f)
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .verticalScroll(scrollState)
                    .padding(horizontal = horizontalPadding)
                    .padding(top = innerPadding.calculateTopPadding() + 12.dp, bottom = 12.dp),
                source = state.source,
                sid = state.sid,
                sentence = state.sentence,
                isLoading = state.isLoading,
                onSourceChange = viewModel::selectSource,
                onSidChange = viewModel::updateSid,
                previewHeight = 176.dp,
            )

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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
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
