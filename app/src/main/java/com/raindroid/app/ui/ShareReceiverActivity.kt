package com.raindroid.app.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.raindroid.app.RainDroidApplication
import kotlinx.coroutines.launch

class ShareReceiverActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val referrerPkg = referrer?.host
            if (text.isNotBlank()) {
                val container = (application as RainDroidApplication).container
                lifecycleScope.launch {
                    val saved = container.notesRepository.pinSharedText(
                        subject = subject,
                        text = text,
                        sourcePackage = referrerPkg,
                    )
                    container.widgetSyncCoordinator.requestRefresh("share_receiver_pinned", debounceMs = 0L)
                    Toast.makeText(
                        this@ShareReceiverActivity,
                        "Pinned to RainDroid: ${saved.title}",
                        Toast.LENGTH_SHORT,
                    ).show()
                    finish()
                }
                return
            }
        }
        finish()
    }
}
