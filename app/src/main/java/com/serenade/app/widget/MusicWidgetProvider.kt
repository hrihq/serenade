package com.serenade.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

/**
 * Lima varian widget Serenade. Semua berbagi satu mesin state
 * ([WidgetUpdater]) yang tersambung langsung ke playback engine.
 */
abstract class MusicWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateAll(context)
    }

    override fun onEnabled(context: Context) {
        WidgetUpdater.updateAll(context)
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray?, newWidgetIds: IntArray?) {
        WidgetUpdater.updateAll(context)
    }
}

class SmallWidgetProvider : MusicWidgetProvider()
class MediumWidgetProvider : MusicWidgetProvider()
class WideWidgetProvider : MusicWidgetProvider()
class CompactWidgetProvider : MusicWidgetProvider()
class NowPlayingWidgetProvider : MusicWidgetProvider()