package com.tingke.listening

import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.tingke.listening.data.TingkeStore
import com.tingke.listening.data.I18n
import com.tingke.listening.ui.TingkeApp
import com.tingke.listening.ui.theme.TingkeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The XML theme follows the system night mode before app code runs. Once the stored
        // preference is available, match the window behind Compose to the resolved light/dark
        // choice so a manual override does not flash the opposite background; TingkeTheme keeps
        // this background and the system-bar icon contrast in sync with the actual scheme.
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        I18n.setLanguageFromConfiguration(resources.configuration)
        val dark = TingkeStore.state.value.darkMode.resolvesToDark(systemDark)
        window.setBackgroundDrawable(ColorDrawable(if (dark) DARK_WINDOW_BACKGROUND else LIGHT_WINDOW_BACKGROUND))
        enableEdgeToEdge()
        setContent {
            TingkeTheme {
                TingkeApp()
            }
        }
    }

    private companion object {
        val LIGHT_WINDOW_BACKGROUND = 0xFFF5FBF8.toInt()
        val DARK_WINDOW_BACKGROUND = 0xFF0E1513.toInt()
    }
}
