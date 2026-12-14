package com.siddu.remote.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import android.widget.Toast
import com.siddu.remote.R
import com.siddu.remote.SidduRemoteApp
import com.siddu.remote.remote.RemoteCommand
import com.siddu.remote.remote.SendResult
import com.siddu.remote.remote.userMessage
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Home-screen widget built on plain RemoteViews.
 *
 * Every button has its own broadcast PendingIntent aimed at this receiver by explicit component, so a
 * tap never starts an activity. The broadcast hands the command to the shared [com.siddu.remote.remote.RemoteController],
 * which transmits on a background thread while [goAsync] keeps the process alive until the IR driver
 * returns. No service, no boot receiver and no periodic update are needed: after a reboot or process
 * death the launcher simply asks the provider for fresh RemoteViews and the buttons work again.
 */
class RemoteWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildViews(context))
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle,
    ) {
        // Resizing keeps the same weighted layout; re-applying the views keeps every PendingIntent intact.
        appWidgetManager.updateAppWidget(appWidgetId, buildViews(context))
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_SEND_COMMAND) {
            handleCommand(context, intent)
            return
        }
        super.onReceive(context, intent)
    }

    private fun handleCommand(context: Context, intent: Intent) {
        val command = RemoteCommand.fromName(intent.getStringExtra(EXTRA_COMMAND)) ?: return
        val appContext = context.applicationContext
        val pending = goAsync()
        val finished = AtomicBoolean(false)
        val finish = { if (finished.compareAndSet(false, true)) pending?.finish() }
        try {
            SidduRemoteApp.graph(appContext).controller.send(command) { result ->
                showFeedback(appContext, result)
                finish()
            }
        } catch (t: Throwable) {
            finish()
        }
    }

    private fun showFeedback(context: Context, result: SendResult) {
        // Success is silent (the TV is the feedback); problems get a short toast so a tap is never a mystery.
        if (result is SendResult.Sent || result is SendResult.Debounced) return
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, result.userMessage(), Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val ACTION_SEND_COMMAND = "com.siddu.remote.widget.SEND_COMMAND"
        const val EXTRA_COMMAND = "command"

        /** The intent a widget button fires: an explicit broadcast to this receiver, never an activity. */
        fun commandIntent(context: Context, command: RemoteCommand): Intent =
            Intent(context, RemoteWidgetProvider::class.java).apply {
                action = ACTION_SEND_COMMAND
                putExtra(EXTRA_COMMAND, command.name)
            }

        /** One distinct, immutable PendingIntent per command (request code = ordinal + 1). */
        fun pendingIntentFor(context: Context, command: RemoteCommand): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                command.ordinal + 1,
                commandIntent(context, command),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_remote)
            val hidden = try {
                SidduRemoteApp.graph(context).settings.widgetHidden()
            } catch (_: Throwable) {
                emptySet()
            }
            for (entry in WidgetButtons.all) {
                views.setOnClickPendingIntent(entry.viewId, pendingIntentFor(context, entry.command))
                views.setViewVisibility(
                    entry.viewId,
                    if (entry.command.name in hidden) android.view.View.GONE else android.view.View.VISIBLE,
                )
            }
            return views
        }

        /** Re-renders every placed Sharp TV widget, e.g. after buttons were hidden or shown. */
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(android.content.ComponentName(context, RemoteWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(context)
            for (id in ids) manager.updateAppWidget(id, views)
        }
    }
}
