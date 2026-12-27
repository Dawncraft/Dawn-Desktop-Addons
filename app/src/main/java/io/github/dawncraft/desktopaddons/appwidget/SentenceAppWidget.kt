package io.github.dawncraft.desktopaddons.appwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import androidx.annotation.ChecksSdkIntAtLeast
import io.github.dawncraft.desktopaddons.AppStorage
import io.github.dawncraft.desktopaddons.DAApplication
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.api.SentenceApi
import io.github.dawncraft.desktopaddons.data.Sentence
import io.github.dawncraft.desktopaddons.data.SentenceWidgetConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SentenceAppWidget : AppWidgetProvider() {
    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        val configs = oldWidgetIds.map(AppStorage::getWidgetConfig)
        configs.forEachIndexed { index, config ->
            if (config != null) AppStorage.saveWidgetConfig(config.copy(id = newWidgetIds[index]))
        }
        oldWidgetIds.filterNot { it in newWidgetIds }.forEach(AppStorage::deleteWidgetConfig)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val manager = AppWidgetManager.getInstance(context)
            val options = Bundle().apply { putBoolean(AppWidgetManager.OPTION_APPWIDGET_RESTORE_COMPLETED, true) }
            newWidgetIds.forEach { manager.updateAppWidgetOptions(it, options) }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        val configs = appWidgetIds.asIterable().mapNotNull { id ->
            val config = AppStorage.getWidgetConfig(id)
            if (config != null) return@mapNotNull config
            if (appWidgetManager.getAppWidgetInfo(id) == null) return@mapNotNull null
            SentenceWidgetConfig(id).also(AppStorage::saveWidgetConfig)
        }
        if (configs.isEmpty()) return

        val pendingResult = goAsync()
        DAApplication.appScope.launch(Dispatchers.IO) {
            try {
                for (config in configs) {
                    val sentence = SentenceApi.getSentence(config.source, config.sid)
                    if (AppStorage.getWidgetConfig(config.id) == config) {
                        updateAppWidget(context, appWidgetManager, config, sentence)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach(AppStorage::deleteWidgetConfig)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_REFRESH && intent.action != ACTION_PINNED) return
        val extras = intent.extras ?: return
        if (!extras.containsKey(AppWidgetManager.EXTRA_APPWIDGET_ID)) return
        val appWidgetId = extras.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID)
        val manager = AppWidgetManager.getInstance(context)
        if (intent.action == ACTION_PINNED || AppStorage.getWidgetConfig(appWidgetId) == null) {
            if (manager.getAppWidgetInfo(appWidgetId) == null) return
            val sourceName = extras.getString(EXTRA_SENTENCE_SOURCE)
            val source = Sentence.Source.entries.firstOrNull { it.name == sourceName } ?: Sentence.Source.Hitokoto
            val sid = extras.getString(EXTRA_SENTENCE_ID).orEmpty()
            AppStorage.saveWidgetConfig(SentenceWidgetConfig(appWidgetId, source, sid))
        }
        onUpdate(context, manager, intArrayOf(appWidgetId))
    }

    companion object {
        const val ACTION_REFRESH = "desktopaddons.intent.action.REFRESH"
        const val ACTION_PINNED = "desktopaddons.intent.action.PINNED"
        const val EXTRA_SENTENCE_SOURCE = "sentenceSource"
        const val EXTRA_SENTENCE_ID = "sentenceId"

        fun createViews(context: Context, sentence: Sentence?): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.app_widget_sentence)
            if (sentence != null) {
                views.setTextViewText(R.id.textViewSentence, sentence.sentence)
                val attribution = sentence.attribution()
                views.setTextViewText(R.id.textViewFrom, if (attribution.isEmpty()) "" else "——$attribution")
            }
            return views
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            config: SentenceWidgetConfig,
            sentence: Sentence?,
        ) {
            val views = createViews(context, sentence)
            val intent = Intent(context, SentenceAppWidget::class.java).apply {
                action = ACTION_REFRESH
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, config.id)
                putExtra(EXTRA_SENTENCE_SOURCE, config.source.name)
                putExtra(EXTRA_SENTENCE_ID, config.sid)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                config.id,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.layoutSentenceWidget, pendingIntent)
            appWidgetManager.updateAppWidget(config.id, views)
        }

        fun notifyUpdate(context: Context, appWidgetIds: IntArray) {
            val intent = Intent(context, SentenceAppWidget::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, appWidgetIds)
            }
            context.sendBroadcast(intent)
        }

        @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.O)
        fun isPinSupported(context: Context): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

        fun requestPin(context: Context, sentence: Sentence?): Boolean {
            if (!isPinSupported(context)) return false
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, SentenceAppWidget::class.java)
            val extras = Bundle().apply {
                putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, createViews(context, sentence))
            }
            val intent = Intent(context, SentenceAppWidget::class.java).apply {
                action = ACTION_PINNED
                if (sentence != null) {
                    putExtra(EXTRA_SENTENCE_SOURCE, sentence.source.name)
                    putExtra(EXTRA_SENTENCE_ID, if (sentence.source == Sentence.Source.Dawncraft) sentence.uuid else "")
                }
            }
            val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val callback = PendingIntent.getBroadcast(
                context,
                0,
                intent,
                mutableFlag or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            return appWidgetManager.requestPinAppWidget(componentName, extras, callback)
        }
    }
}
