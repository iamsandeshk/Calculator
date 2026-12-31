package com.iamsandeshk.calculator.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.iamsandeshk.calculator.MainActivity
import com.iamsandeshk.calculator.R
import com.iamsandeshk.calculator.data.Settings

/** A keypad that calculates on the home screen. */
class CalculatorWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = views(context, load(context))
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_KEY) return super.onReceive(context, intent)
        val key = intent.getStringExtra(EXTRA_KEY) ?: return
        val state = load(context).press(key)
        prefs(context).edit().putString("expression", state.expression).putBoolean("finished", state.finished)
            .putString("answer", state.lastAnswer).apply()
        val manager = AppWidgetManager.getInstance(context)
        manager.updateAppWidget(manager.getAppWidgetIds(ComponentName(context, CalculatorWidget::class.java)), views(context, state))
    }

    companion object {
        const val ACTION_KEY = "com.iamsandeshk.calculator.WIDGET_KEY"
        const val EXTRA_KEY = "key"

        val keys = mapOf(
            R.id.k0 to "0", R.id.k1 to "1", R.id.k2 to "2", R.id.k3 to "3", R.id.k4 to "4", R.id.k5 to "5", R.id.k6 to "6",
            R.id.k7 to "7", R.id.k8 to "8", R.id.k9 to "9", R.id.kdot to ".", R.id.kadd to "+", R.id.ksub to "−",
            R.id.kmul to "×", R.id.kdiv to "÷", R.id.keq to "=", R.id.kclear to "C", R.id.kback to "⌫",
        )

        private fun prefs(context: Context) = context.getSharedPreferences("widget", Context.MODE_PRIVATE)

        private fun load(context: Context) = prefs(context).run {
            WidgetState(getString("expression", "").orEmpty(), getBoolean("finished", false), getString("answer", "").orEmpty())
        }

        fun views(context: Context, state: WidgetState) = RemoteViews(context.packageName, R.layout.widget).apply {
            setTextViewText(R.id.expression, state.expression.ifEmpty { " " })
            setTextViewText(R.id.answer, state.answer(Settings().grouping))
            for ((id, key) in keys) {
                val intent = Intent(context, CalculatorWidget::class.java).setAction(ACTION_KEY).putExtra(EXTRA_KEY, key)
                    .setData(Uri.fromParts("key", key, null))
                setOnClickPendingIntent(id, PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            }
            setOnClickPendingIntent(R.id.display, PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        }
    }
}
