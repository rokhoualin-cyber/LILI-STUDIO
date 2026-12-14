package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.model.SubscriptionDraft
import com.example.qr.QrCodeUtils
import com.example.ui.Lili8kApp

class MainActivity : ComponentActivity() {

    private var incomingDraft by mutableStateOf<SubscriptionDraft?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        handleIncomingIntent(intent)
        setContent {
            Lili8kApp(
                incomingSubscriptionDraft = incomingDraft,
                onConsumeIncomingDraft = { incomingDraft = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val dataString = intent?.dataString ?: return
        val draft = QrCodeUtils.parseSubscriptionPayload(dataString)
        if (draft != null) {
            incomingDraft = draft
        }
    }
}
