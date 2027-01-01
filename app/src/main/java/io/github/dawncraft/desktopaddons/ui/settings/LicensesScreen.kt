package io.github.dawncraft.desktopaddons.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.data.loadLicenses
import io.github.dawncraft.desktopaddons.ui.component.DawnCard
import io.github.dawncraft.desktopaddons.ui.component.DawnTopAppBar
import io.github.dawncraft.desktopaddons.ui.component.adaptiveHorizontalPadding
import io.github.dawncraft.desktopaddons.ui.theme.rememberScreenBackdrop
import io.github.dawncraft.desktopaddons.ui.theme.screenBackdrop
import io.github.dawncraft.desktopaddons.util.openUrl
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val notices = remember(context) { context.loadLicenses() }

    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberScreenBackdrop()
    val horizontalPadding = adaptiveHorizontalPadding()

    Scaffold(
        topBar = {
            DawnTopAppBar(
                title = stringResource(R.string.library_licenses),
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                isContentScrolled = listState.canScrollBackward,
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .screenBackdrop(backdrop)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
                start = horizontalPadding,
                end = horizontalPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(notices, key = { it.name }) { notice ->
                DawnCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(16.dp),
                    pressFeedbackType = PressFeedbackType.Sink,
                    onClick = {
                        if (notice.url.isNotEmpty()) {
                            context.openUrl(notice.url)
                        }
                    },
                ) {
                    Text(text = notice.name, style = MiuixTheme.textStyles.title4)
                    if (notice.copyright.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = notice.copyright,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (notice.license.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = notice.license,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
