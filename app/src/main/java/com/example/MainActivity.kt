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
import com.example.core.configureAppCheck
import com.example.notifications.ReminderScheduler
import com.example.ui.OmnixRoot

class MainActivity : ComponentActivity() {

    private var launchRouteState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before rendering Compose UI or ViewModels.
        configureAppCheck(this, intent)
        ReminderScheduler.ensureNotificationChannel(this)
        launchRouteState = intent?.getStringExtra(EXTRA_OMNIX_ROUTE)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        setContent {
            OmnixRoot(
                launchRoute = launchRouteState,
                onConsumedLaunchRoute = { launchRouteState = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
        val requested = intent.getStringExtra(EXTRA_OMNIX_ROUTE)
        if (!requested.isNullOrBlank()) {
            launchRouteState = requested
        }
    }

    companion object {
        const val EXTRA_OMNIX_ROUTE = "omnix_route"
    }
}
