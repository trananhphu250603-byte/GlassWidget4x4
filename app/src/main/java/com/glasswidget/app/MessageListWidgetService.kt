package com.glasswidget.app

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MessageListWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return MessageStackFactory(applicationContext)
    }
}

private class MessageStackFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<DisplayMessageItem> = emptyList()
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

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
        val views = RemoteViews(context.packageName, R.layout.item_msg_stack)
        if (position !in items.indices) return views

        val item = items[position]
        views.setTextViewText(R.id.item_msg_sender, item.sender)
        views.setTextViewText(R.id.item_msg_content, item.previewBody)
        views.setTextViewText(R.id.item_msg_time, timeFmt.format(Date(item.timestamp)))

        if (item.appTag == "ZALO") {
            views.setTextViewText(R.id.item_msg_badge, "Z")
            views.setInt(R.id.item_msg_badge, "setBackgroundResource", R.drawable.bg_icon_zalo)
        } else {
            views.setTextViewText(R.id.item_msg_badge, "M")
            views.setInt(R.id.item_msg_badge, "setBackgroundResource", R.drawable.bg_icon_mess)
        }

        // Hiệu ứng ngăn xếp rõ ràng khi có >= 2 tin nhắn từ cùng 1 người
        if (item.messageCount > 1) {
            views.setViewVisibility(R.id.item_msg_count, View.VISIBLE)
            views.setTextViewText(R.id.item_msg_count, "${item.messageCount} tin")
            views.setInt(R.id.item_msg_card, "setBackgroundResource", R.drawable.bg_msg_stack_card)
        } else {
            views.setViewVisibility(R.id.item_msg_count, View.GONE)
            views.setInt(R.id.item_msg_card, "setBackgroundResource", R.drawable.bg_msg_row)
        }

        val fillInIntent = Intent().apply {
            putExtra(ChatLaunchActivity.EXTRA_NOTIFICATION_KEY, item.notificationKey)
            putExtra(ChatLaunchActivity.EXTRA_PACKAGE_NAME, item.packageName)
        }
        views.setOnClickFillInIntent(R.id.item_msg_root, fillInIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = false
}
