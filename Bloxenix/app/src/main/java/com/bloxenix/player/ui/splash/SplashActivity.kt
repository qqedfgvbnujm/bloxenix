package com.bloxenix.player.ui.splash

import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bloxenix.player.R
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.nointernet.NoInternetActivity
import com.bloxenix.player.util.NetworkUtils
import com.bloxenix.player.util.ThemeManager

class SplashActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var navigated = false
    private var currentAttempt = 0
    private val maxAttempts = 5

    private lateinit var tvStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try { SessionManager.stopImpersonating(this) } catch (_: Throwable) {}
        setContentView(R.layout.activity_splash)

        tvStatus = findViewById(R.id.tvSplashStatus)
        tvStatus.text = "Loading app assets"

        setupTitle()
        setupRotationAnimation()

        handler.postDelayed({
            tvStatus.text = "Launching app"
            attemptConnection()
        }, 800L)
    }

    private fun setupTitle() {
        val titleView = findViewById<TextView>(R.id.tvSplashTitle)
        val text = getString(R.string.app_name)
        val spannable = SpannableString(text)
        val firstXIndex = text.indexOfFirst { it == 'x' || it == 'X' }
        if (firstXIndex >= 0) {
            spannable.setSpan(
                ForegroundColorSpan(ThemeManager.getCachedAccentColor(this)),
                firstXIndex,
                firstXIndex + 1,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        titleView.text = spannable
    }

    private fun setupRotationAnimation() {
        val icon = findViewById<ImageView>(R.id.ivSplashIcon)
        if (icon != null) {
            val animator = ObjectAnimator.ofFloat(icon, "rotation", 0f, 360f).apply {
                duration = 2000L
                repeatCount = ObjectAnimator.INFINITE
                interpolator = LinearInterpolator()
            }
            animator.start()
        }
    }

    private fun attemptConnection() {
        if (navigated) return
        currentAttempt++

        if (NetworkUtils.isInternetAvailable(this)) {
            proceedToNextScreen()
        } else {
            if (currentAttempt < maxAttempts) {
                tvStatus.text = "Reconnecting (Attempt #$currentAttempt)"
                handler.postDelayed({ attemptConnection() }, 1000L)
            } else {
                navigated = true
                startActivity(Intent(this, NoInternetActivity::class.java))
                finish()
            }
        }
    }

    private fun proceedToNextScreen() {
        if (navigated) return
        navigated = true

        val destination = if (SessionManager.isLoggedIn(this)) {
            "com.bloxenix.player.ui.main.MainActivity"
        } else {
            "com.bloxenix.player.ui.auth.AuthActivity"
        }

        try {
            val clazz = Class.forName(destination)
            val nextIntent = Intent(this, clazz)
            if (intent?.data != null) {
                nextIntent.data = intent.data
                nextIntent.action = intent.action
            }
            startActivity(nextIntent)
        } catch (_: ClassNotFoundException) { }
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
