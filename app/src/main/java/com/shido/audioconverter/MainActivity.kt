package com.shido.audioconverter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.shido.audioconverter.ui.navigation.NavGraph
import com.shido.audioconverter.ui.theme.AudioConverterTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        
        // Keep the splash screen on-screen for a minimum duration to make it smooth
        var keepOnScreen = true
        splashScreen.setKeepOnScreenCondition { keepOnScreen }
        
        // Simple handler to dismiss splash after 1.5 seconds
        window.decorView.postDelayed({
            keepOnScreen = false
        }, 1500)

        setContent {
            AudioConverterTheme {
                NavGraph()
            }
        }
    }
}
