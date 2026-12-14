package com.siddu.remote.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import android.widget.Toast
import com.siddu.remote.R
import com.siddu.remote.SidduRemoteApp
import com.siddu.remote.fire.FireApps
import com.siddu.remote.fire.FireButton
import com.siddu.remote.fire.FireCell
import com.siddu.remote.fire.FireCellAction
import com.siddu.remote.fire.FireGrid
import com.siddu.remote.fire.FireResult
import com.siddu.remote.fire.userMessage
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Fire TV home-screen widget (RemoteViews). The rows are built at update time from the user's
 * customized layout, and every cell has its own explicit broadcast PendingIntent, so a tap never
 * opens an activity. [goAsync] keeps the process alive while the ADB command runs on a background thread.
 */
class FireWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildViews(context)
        for (id in appWidgetIds) appWidgetManager.updateAppWidget(id, views)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        appWidgetManager.updateAppWidget(appWidgetId, buildViews(context))
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_FIRE) {
            handle(context, intent)
            return
        }
        super.onReceive(context, intent)
    }

    private fun handle(context: Context, intent: Intent) {
        val type = intent.getStringExtra(EXTRA_TYPE)
        val key = intent.getStringExtra(EXTRA_KEY) ?: return
        val label = intent.getStringExtra(EXTRA_LABEL).orEmpty()
        val appContext = context.applicationContext

        val pending = goAsync()
        val finished = AtomicBoolean(false)
        val finish = { if (finished.compareAndSet(false, true)) pending?.finish() }
        // A receiver may only run for ~10 s; release it before the system does.
        Handler(Looper.getMainLooper()).postDelayed({ finish() }, MAX_WAIT_MS)

        val onResult: (FireResult) -> Unit = { result ->
            showFeedback(appContext, result)
            finish()
        }
        val controller = SidduRemoteApp.graph(appContext).fireController
        try {
            when (type) {
                TYPE_KEY -> {
                    val button = FireButton.fromName(key)
                    if (button == null) finish() else controller.press(button, onResult)
                }

                TYPE_APP ->
                    if (FireApps.isValidPackage(key)) {
                        controller.launch(key, label.ifBlank { FireApps.labelFor(key) }, onResult)
                    } else {
                        finish()
                    }

                else -> finish()
            }
        } catch (t: Throwable) {
            finish()
        }
    }

    private fun showFeedback(context: Context, result: FireResult) {
        // Success is silent (the TV is the feedback); problems get a short toast.
        if (result is FireResult.Done || result is FireResult.Dropped) return
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, result.userMessage(), Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        const val ACTION_FIRE = "com.siddu.remote.widget.SEND_FIRE"
        const val EXTRA_TYPE = "type"
        const val EXTRA_KEY = "key"
        const val EXTRA_LABEL = "label"
        const val TYPE_KEY = "K"
        const val TYPE_APP = "A"
        private const val MAX_WAIT_MS = 9_000L

        fun intentFor(context: Context, target: FireCellAction): Intent {
            val intent = Intent(context, FireWidgetProvider::class.java)
            intent.action = ACTION_FIRE
            when (target) {
                is FireCellAction.Key -> {
                    intent.putExtra(EXTRA_TYPE, TYPE_KEY)
                    intent.putExtra(EXTRA_KEY, target.button.name)
                    intent.putExtra(EXTRA_LABEL, target.button.label)
                }

                is FireCellAction.App -> {
                    intent.putExtra(EXTRA_TYPE, TYPE_APP)
                    intent.putExtra(EXTRA_KEY, target.packageName)
                    intent.putExtra(EXTRA_LABEL, target.label)
                }
            }
            return intent
        }

        /** Stable, distinct request code per target (PendingIntents ignore extras when matching). */
        fun requestCodeFor(action: FireCellAction): Int = when (action) {
            is FireCellAction.Key -> "$TYPE_KEY:${action.button.name}".hashCode()
            is FireCellAction.App -> "$TYPE_APP:${action.packageName}".hashCode()
        }

        fun pendingIntentFor(context: Context, action: FireCellAction): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                requestCodeFor(action),
                intentFor(context, action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        fun buildViews(context: Context): RemoteViews {
            val layout = SidduRemoteApp.graph(context).fireSettings.widgetLayout()
            val views = RemoteViews(context.packageName, R.layout.widget_fire)
            views.removeAllViews(R.id.fire_rows)
            val rows = FireGrid.widgetRows(layout)
            if (rows.isEmpty()) {
                views.addView(R.id.fire_rows, RemoteViews(context.packageName, R.layout.widget_fire_empty))
                return views
            }
            for (cells in rows) {
                val row = RemoteViews(context.packageName, R.layout.widget_fire_row)
                for (cell in cells) row.addView(R.id.fr_row, cellViews(context, cell))
                views.addView(R.id.fire_rows, row)
            }
            return views
        }

        private fun cellViews(context: Context, cell: FireCell?): RemoteViews {
            if (cell == null) return RemoteViews(context.packageName, R.layout.widget_fire_blank)
            val layoutRes = when {
                (cell.action as? FireCellAction.Key)?.button == FireButton.OK -> R.layout.widget_fire_cell_accent
                cell.action is FireCellAction.App -> when (FireApps.brandOf(cell.action.packageName)) {
                    FireApps.Brand.YOUTUBE -> R.layout.widget_fire_cell_youtube
                    FireApps.Brand.HOTSTAR -> R.layout.widget_fire_cell_hotstar
                    FireApps.Brand.OTHER -> R.layout.widget_fire_cell_app
                }
                iconFor(cell) != null -> R.layout.widget_fire_cell_icon
                else -> R.layout.widget_fire_cell
            }
            val views = RemoteViews(context.packageName, layoutRes)
            val icon = if (layoutRes == R.layout.widget_fire_cell_icon) iconFor(cell) else null
            if (icon != null) {
                views.setImageViewResource(R.id.fc_label, icon)
            } else {
                views.setTextViewText(R.id.fc_label, cell.label)
            }
            views.setContentDescription(R.id.fc_label, cell.description)
            views.setOnClickPendingIntent(R.id.fc_label, pendingIntentFor(context, cell.action))
            return views
        }

        private fun iconFor(cell: FireCell): Int? =
            (cell.action as? FireCellAction.Key)?.button?.let { com.siddu.remote.ui.FireIcons.forButton(it) }

        /** Re-renders every placed Fire TV widget, e.g. after the layout was customized. */
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, FireWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(context)
            for (id in ids) manager.updateAppWidget(id, views)
        }
    }
}
