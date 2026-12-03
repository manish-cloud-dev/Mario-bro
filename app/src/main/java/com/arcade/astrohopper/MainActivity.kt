package com.arcade.astrohopper

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.arcade.astrohopper.model.ScreenState
import com.arcade.astrohopper.ui.PlatformerView

class MainActivity : AppCompatActivity() {

    private lateinit var gameView: PlatformerView

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        gameView = PlatformerView(this) { finishAndRemoveTask() }
        setContentView(gameView)
    }

    override fun onPause() {
        super.onPause()
        if (gameView.screenState == ScreenState.PLAYING) {
            gameView.screenState = ScreenState.PAUSED
        }
    }
}
