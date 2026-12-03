package com.glasswidget.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MessageItemViewBuilder {
    fun build(context: Context, item: DisplayMessageItem): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.item_msg_stack)
        val isLight = WidgetPrefs.isLightTheme(context)
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val baseSp = WidgetPrefs.getMsgTextSize(context).toFloat()

        views.setTextViewText(R.id.item_msg_sender, item.sender)
        views.setTextViewText(R.id.item_msg_content, item.latestContent)
        views.setTextViewText(R.id.item_msg_time, timeFmt.format(Date(item.timestamp)))

        views.setTextViewTextSize(R.id.item_msg_sender, TypedValue.COMPLEX_UNIT_SP, baseSp + 0.5f)
        views.setTextViewTextSize(R.id.item_msg_content, TypedValue.COMPLEX_UNIT_SP, (baseSp - 0.5f).coerceAtLeast(7.5f))
        views.setTextViewTextSize(R.id.item_msg_time, TypedValue.COMPLEX_UNIT_SP, (baseSp - 1.5f).coerceAtLeast(7f))
        views.setTextViewTextSize(R.id.item_msg_count, TypedValue.COMPLEX_UNIT_SP, (baseSp - 1.5f).coerceAtLeast(7.5f))
        views.setTextViewTextSize(R.id.item_msg_stack_hint, TypedValue.COMPLEX_UNIT_SP, (baseSp - 2.2f).coerceAtLeast(7f))

        views.setTextColor(R.id.item_msg_sender, if (isLight) Color.parseColor("#0F172A") else Color.WHITE)
        views.setTextColor(R.id.item_msg_content, if (isLight) Color.parseColor("#334155") else Color.parseColor("#E6FFFFFF"))
        views.setTextColor(R.id.item_msg_time, if (isLight) Color.parseColor("#64748B") else Color.parseColor("#99FFFFFF"))

        val appIconBmp = AppIconHelper.getCircularAppIconBitmap(context, item.packageName, 72)
        if (appIconBmp != null) {
            views.setImageViewBitmap(R.id.item_msg_app_icon, appIconBmp)
        } else {
            views.setImageViewResource(
                R.id.item_msg_app_icon,
                if (item.appTag == "ZALO") R.drawable.bg_icon_zalo else R.drawable.bg_icon_mess
            )
        }

        if (item.messageCount > 1) {
            views.setViewVisibility(R.id.item_msg_count, View.VISIBLE)
            views.setViewVisibility(R.id.item_msg_stack_hint, View.VISIBLE)
            views.setTextViewText(R.id.item_msg_count, "${item.messageCount} tin")
            views.setInt(
                R.id.item_msg_card,
                "setBackgroundResource",
                if (isLight) R.drawable.bg_ios_stack_light else R.drawable.bg_ios_stack_dark
            )
        } else {
            views.setViewVisibility(R.id.item_msg_count, View.GONE)
            views.setViewVisibility(R.id.item_msg_stack_hint, View.GONE)
            views.setInt(
                R.id.item_msg_card,
                "setBackgroundResource",
                if (isLight) R.drawable.bg_msg_row_light else R.drawable.bg_msg_row
            )
        }

        val fillInIntent = Intent().apply {
            putExtra(MessagePreviewActivity.EXTRA_NOTIFICATION_KEY, item.notificationKey)
            putExtra(MessagePreviewActivity.EXTRA_APP_TAG, item.appTag)
            putExtra(MessagePreviewActivity.EXTRA_PACKAGE_NAME, item.packageName)
            putExtra(MessagePreviewActivity.EXTRA_SENDER, item.sender)
        }
        views.setOnClickFillInIntent(R.id.item_msg_root, fillInIntent)
        return views
    }
}

class MessageListWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return MessageStackFactory(applicationContext)
    }
}

private class MessageStackFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<DisplayMessageItem> = emptyList()

    override fun onCreate() {
        items = MessageStore.getDisplayItems(context)
    }

    override fun onDataSetChanged() {
        items = MessageStore.getDisplayItems(context)
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        if (position !in items.indices) {
            return RemoteViews(context.packageName, R.layout.item_msg_stack)
        }
        return MessageItemViewBuilder.build(context, items[position])
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = false
}
