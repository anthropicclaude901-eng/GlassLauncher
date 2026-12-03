package com.glasslauncher.system

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Thin wrapper over AppWidgetHost so third-party widgets can live on the widgets page. */
@Singleton
class WidgetHostManager @Inject constructor(@ApplicationContext private val ctx: Context) {
    val host = AppWidgetHost(ctx, 1024)
    val awm: AppWidgetManager = AppWidgetManager.getInstance(ctx)

    fun providers(): List<AppWidgetProviderInfo> =
        awm.installedProviders.sortedBy { it.loadLabel(ctx.packageManager).lowercase() }

    fun allocate(): Int = host.allocateAppWidgetId()
    fun bindIfAllowed(id: Int, p: AppWidgetProviderInfo): Boolean = awm.bindAppWidgetIdIfAllowed(id, p.provider)
    fun info(id: Int): AppWidgetProviderInfo? = awm.getAppWidgetInfo(id)
    fun delete(id: Int) = runCatching { host.deleteAppWidgetId(id) }

    fun createView(activityCtx: Context, id: Int): AppWidgetHostView? {
        val info = awm.getAppWidgetInfo(id) ?: return null
        return host.createView(activityCtx, id, info)
    }
}
