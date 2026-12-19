package com.gympro.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gympro.app.data.reminder.NotificationHelper
import com.gympro.app.presentation.navigation.GymProNavigation
import com.gympro.app.presentation.navigation.Routes
import com.gympro.app.presentation.theme.GymProTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    /** Screen requested by a tapped reminder notification (consumed once by the navigation host). */
    private var launchRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) launchRoute = intent?.getStringExtra(NotificationHelper.EXTRA_ROUTE)?.takeIf(Routes::isNotificationTarget)
        setContent {
            GymProTheme {
                GymProNavigation(launchRoute = launchRoute, onLaunchRouteHandled = { launchRoute = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(NotificationHelper.EXTRA_ROUTE)?.takeIf(Routes::isNotificationTarget)?.let { launchRoute = it }
    }
}
