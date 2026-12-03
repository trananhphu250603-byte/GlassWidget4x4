package com.glasswidget.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class ChatLaunchActivity : Activity() {

    companion object {
        const val EXTRA_NOTIFICATION_KEY = "extra_notification_key"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val key = intent.getStringExtra(EXTRA_NOTIFICATION_KEY).orEmpty()
        val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()

        val directIntent = MessageStore.getContentIntent(key)
        if (directIntent != null) {
            try {
                directIntent.send()
                finish()
                return
            } catch (_: Exception) {
            }
        }

        val launch = if (pkg.isNotEmpty()) {
            packageManager.getLaunchIntentForPackage(pkg)
        } else {
            null
        }
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launch)
        } else {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            )
        }
        finish()
    }
}
