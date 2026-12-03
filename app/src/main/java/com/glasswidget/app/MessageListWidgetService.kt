package com.glasswidget.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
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
        val isLight = WidgetPrefs.isLightTheme(context)

        views.setTextViewText(R.id.item_msg_sender, item.sender)
        views.setTextViewText(R.id.item_msg_content, item.latestContent)
        views.setTextViewText(R.id.item_msg_time, timeFmt.format(Date(item.timestamp)))

        views.setTextColor(R.id.item_msg_sender, if (isLight) Color.parseColor("#0F172A") else Color.WHITE)
        views.setTextColor(R.id.item_msg_content, if (isLight) Color.parseColor("#334155") else Color.parseColor("#E6FFFFFF"))
        views.setTextColor(R.id.item_msg_time, if (isLight) Color.parseColor("#64748B") else Color.parseColor("#99FFFFFF"))

        if (item.appTag == "ZALO") {
            views.setTextViewText(R.id.item_msg_badge, "Z")
            views.setInt(R.id.item_msg_badge, "setBackgroundResource", R.drawable.bg_icon_zalo)
        } else {
            views.setTextViewText(R.id.item_msg_badge, "M")
            views.setInt(R.id.item_msg_badge, "setBackgroundResource", R.drawable.bg_icon_mess)
        }

        // Thẻ xếp ngăn 3 tầng kiểu màn hình khóa iOS khi có >= 2 tin
        if (item.messageCount > 1) {
            views.setViewVisibility(R.id.item_msg_count, View.VISIBLE)
            views.setViewVisibility(R.id.item_msg_stack_hint, View.VISIBLE)
            views.setTextViewText(R.id.item_msg_count, "${item.messageCount} thông báo")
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

        // Truyền đầy đủ thông tin để mở popup Xem Trước Ngăn Xếp iOS
        val fillInIntent = Intent().apply {
            putExtra(MessagePreviewActivity.EXTRA_NOTIFICATION_KEY, item.notificationKey)
            putExtra(MessagePreviewActivity.EXTRA_APP_TAG, item.appTag)
            putExtra(MessagePreviewActivity.EXTRA_PACKAGE_NAME, item.packageName)
            putExtra(MessagePreviewActivity.EXTRA_SENDER, item.sender)
        }
        views.setOnClickFillInIntent(R.id.item_msg_root, fillInIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = false
}
