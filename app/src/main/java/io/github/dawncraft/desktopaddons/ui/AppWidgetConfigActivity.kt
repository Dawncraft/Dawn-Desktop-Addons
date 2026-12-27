package io.github.dawncraft.desktopaddons.ui

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.api.SentenceApi
import io.github.dawncraft.desktopaddons.appwidget.SentenceAppWidget
import io.github.dawncraft.desktopaddons.data.Sentence
import io.github.dawncraft.desktopaddons.data.SentenceWidgetConfig
import io.github.dawncraft.desktopaddons.ui.theme.DawnTheme
import io.github.dawncraft.desktopaddons.ui.widget.SentenceConfigValidation
import io.github.dawncraft.desktopaddons.ui.widget.SentenceWidgetEditorContent
import io.github.dawncraft.desktopaddons.ui.widget.validateSentenceWidgetConfig
import io.github.dawncraft.desktopaddons.util.toast
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.window.WindowDialog

class AppWidgetConfigActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val extras = intent.extras
        if (extras == null || !extras.containsKey(AppWidgetManager.EXTRA_APPWIDGET_ID)) {
            toast(R.string.invalid_app_widget)
            finish()
            return
        }
        appWidgetId = extras.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(RESULT_CANCELED, resultIntent())

        setContent {
            val uiSettings by AppStorage.uiSettings.collectAsState()
            DawnTheme(uiSettings = uiSettings) {
                SentenceWidgetConfigDialog(
                    appWidgetId = appWidgetId,
                    onDismiss = { finish() },
                    onConfirmed = { config ->
                        AppStorage.saveWidgetConfig(config)
                        SentenceAppWidget.notifyUpdate(this, intArrayOf(appWidgetId))
                        setResult(RESULT_OK, resultIntent())
                        finish()
                    },
                )
            }
        }
    }

    private fun resultIntent(): Intent =
        Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)

    @Composable
    private fun SentenceWidgetConfigDialog(
        appWidgetId: Int,
        onDismiss: () -> Unit,
        onConfirmed: (SentenceWidgetConfig) -> Unit,
    ) {
        val initial = remember(appWidgetId) {
            AppStorage.getWidgetConfig(appWidgetId) ?: SentenceWidgetConfig(appWidgetId)
        }
        val scope = rememberCoroutineScope()
        var source by remember { mutableStateOf(initial.source) }
        var sid by remember { mutableStateOf(initial.sid) }
        var preview by remember(source) { mutableStateOf<Sentence?>(null) }
        var isLoading by remember { mutableStateOf(false) }
        var isChecking by remember { mutableStateOf(false) }

        LaunchedEffect(source) {
            isLoading = true
            preview = SentenceApi.getSentence(source, sid)
            isLoading = false
        }

        WindowDialog(
            show = true,
            title = stringResource(R.string.sentence_app_widget_config),
            onDismissRequest = onDismiss,
        ) {
            SentenceWidgetEditorContent(
                source = source,
                sid = sid,
                sentence = preview,
                isLoading = isLoading,
                onSourceChange = {
                    source = it
                    sid = ""
                },
                onSidChange = { sid = it },
                previewHeight = 124.dp,
                wrapInCards = false,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(12.dp))
                TextButton(
                    text = stringResource(android.R.string.ok),
                    enabled = !isChecking,
                    onClick = {
                        isChecking = true
                        scope.launch {
                            val result = validateSentenceWidgetConfig(
                                context = this@AppWidgetConfigActivity,
                                source = source,
                                rawSid = sid,
                                previewSentence = preview,
                            )
                            isChecking = false
                            if (result is SentenceConfigValidation.Valid) {
                                onConfirmed(SentenceWidgetConfig(appWidgetId, result.source, result.sid))
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
