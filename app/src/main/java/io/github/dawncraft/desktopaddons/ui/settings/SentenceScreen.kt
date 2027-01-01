package io.github.dawncraft.desktopaddons.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.appwidget.SentenceAppWidget
import io.github.dawncraft.desktopaddons.data.Sentence
import io.github.dawncraft.desktopaddons.ui.component.DawnCard
import io.github.dawncraft.desktopaddons.ui.component.DawnDialog
import io.github.dawncraft.desktopaddons.ui.component.DawnDialogButton
import io.github.dawncraft.desktopaddons.ui.component.DawnFloatingActionButton
import io.github.dawncraft.desktopaddons.ui.component.DawnTextField
import io.github.dawncraft.desktopaddons.ui.component.DawnTopAppBar
import io.github.dawncraft.desktopaddons.ui.component.adaptiveHorizontalPadding
import io.github.dawncraft.desktopaddons.ui.theme.rememberScreenBackdrop
import io.github.dawncraft.desktopaddons.ui.theme.screenBackdrop
import io.github.dawncraft.desktopaddons.util.copyToClipboard
import io.github.dawncraft.desktopaddons.util.toast
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
fun SentenceScreen(
    onBack: () -> Unit,
    viewModel: SentenceViewModel = viewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val canPin = SentenceAppWidget.isPinSupported(context)
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberScreenBackdrop()
    val horizontalPadding = adaptiveHorizontalPadding()

    var selectedSentence by remember { mutableStateOf<Sentence?>(null) }
    var showDetailDialog by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var inputSentence by remember { mutableStateOf("") }
    var inputAuthor by remember { mutableStateOf("") }
    var inputFrom by remember { mutableStateOf("") }

    val shouldLoadMore by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 3
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && !state.isLoading && !state.isEnd && !state.loadFailed) {
            viewModel.loadMore()
        }
    }

    LaunchedEffect(state.loadFailed) {
        if (state.loadFailed) {
            context.toast(R.string.get_sentences_failed)
        }
    }

    Scaffold(
        topBar = {
            DawnTopAppBar(
                title = stringResource(R.string.fragment_sentence),
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                isContentScrolled = listState.canScrollBackward,
                onBack = onBack,
            )
        },
        floatingActionButton = {
            DawnFloatingActionButton(
                onClick = {
                    if (!AppStorage.hasToken()) {
                        context.toast(R.string.sentence_need_login)
                    } else {
                        inputSentence = ""
                        inputAuthor = ""
                        inputFrom = ""
                        showAddDialog = true
                    }
                },
                backdrop = backdrop,
            ) { tint ->
                Symbol(
                    symbol = MiuixIcons.Symbol.Add,
                    contentDescription = stringResource(R.string.add_sentence),
                    tint = tint,
                )
            }
        },
    ) { innerPadding ->
        PullToRefresh(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh() },
            refreshTexts = stringArrayResource(R.array.pull_to_refresh_texts).toList(),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding()),
            modifier = Modifier
                .fillMaxSize()
                .screenBackdrop(backdrop),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 88.dp,
                    start = horizontalPadding,
                    end = horizontalPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            items(state.sentences, key = { it.id }) { sentence ->
                DawnCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(16.dp),
                    pressFeedbackType = PressFeedbackType.Sink,
                    onClick = {
                        selectedSentence = sentence
                        showDetailDialog = true
                    },
                ) {
                    Text(
                        text = sentence.sentence,
                        style = MiuixTheme.textStyles.body1,
                    )
                    val meta = sentence.attribution(" · ")
                    if (meta.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "—— $meta",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.align(Alignment.End),
                        )
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        state.isLoading -> InfiniteProgressIndicator()
                        state.isEnd -> Text(
                            text = stringResource(R.string.no_more_sentences),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        state.loadFailed -> TextButton(
                            text = stringResource(R.string.widget_refresh),
                            onClick = { viewModel.loadMore() },
                        )
                    }
                }
            }
            }
        }

        val detail = selectedSentence
        DawnDialog(
            show = showDetailDialog && detail != null,
            title = detail?.let { stringResource(R.string.sentence_detail, it.id) },
            onDismissRequest = { showDetailDialog = false },
        ) {
            if (detail != null) {
                val authorLabel = stringResource(R.string.sentence_author)
                val fromLabel = stringResource(R.string.sentence_from)
                val divider = stringResource(R.string.divider)
                val declaration = stringResource(R.string.sentence_copy_declaration)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(text = detail.sentence, style = MiuixTheme.textStyles.body1)
                    if (!detail.author.isNullOrEmpty()) {
                        Text(
                            text = "$authorLabel ${detail.author}",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (!detail.from.isNullOrEmpty()) {
                        Text(
                            text = "$fromLabel ${detail.from}",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (!detail.committer.isNullOrEmpty()) {
                        Text(
                            text = "${stringResource(R.string.sentence_committer)} ${detail.committer}",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                val buttonPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DawnDialogButton(
                        text = stringResource(android.R.string.copy),
                        insideMargin = buttonPadding,
                        onClick = {
                            val copied = buildString {
                                appendLine(detail.sentence)
                                if (!detail.author.isNullOrEmpty()) appendLine("$authorLabel${detail.author}")
                                if (!detail.from.isNullOrEmpty()) appendLine("$fromLabel${detail.from}")
                                appendLine(divider)
                                append(declaration)
                            }
                            context.copyToClipboard(copied)
                            context.toast(R.string.sentence_copy_success)
                            showDetailDialog = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (canPin) {
                        DawnDialogButton(
                            text = stringResource(R.string.sentence_pin_short),
                            insideMargin = buttonPadding,
                            onClick = {
                                if (!SentenceAppWidget.requestPin(context, detail)) {
                                    context.toast(R.string.sentence_pin_failed)
                                }
                                showDetailDialog = false
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    DawnDialogButton(
                        text = stringResource(android.R.string.ok),
                        insideMargin = buttonPadding,
                        onClick = { showDetailDialog = false },
                        primary = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        DawnDialog(
            show = showAddDialog,
            title = stringResource(R.string.add_sentence),
            onDismissRequest = { showAddDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DawnTextField(
                    value = inputSentence,
                    onValueChange = { inputSentence = it },
                    label = stringResource(R.string.sentence_hint),
                    modifier = Modifier.fillMaxWidth(),
                )
                DawnTextField(
                    value = inputAuthor,
                    onValueChange = { inputAuthor = it },
                    label = stringResource(R.string.sentence_author_hint),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                DawnTextField(
                    value = inputFrom,
                    onValueChange = { inputFrom = it },
                    label = stringResource(R.string.sentence_from_hint),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Text(
                    text = stringResource(R.string.sentence_agreement),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    DawnDialogButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = { showAddDialog = false },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    DawnDialogButton(
                        text = stringResource(android.R.string.ok),
                        enabled = !state.isSubmitting,
                        onClick = {
                            viewModel.addSentence(inputSentence, inputAuthor, inputFrom) { success, msg ->
                                if (msg.isNotEmpty()) context.toast(msg)
                                if (success) showAddDialog = false
                            }
                        },
                        primary = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
