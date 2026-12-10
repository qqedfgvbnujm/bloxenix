package com.bloxenix.player.ui.auth

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.MotionEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import com.bloxenix.player.BuildConfig
import com.bloxenix.player.R
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.custom.CustomDatePickerDialog
import com.bloxenix.player.util.ThemeManager
import com.bloxenix.player.util.UsernameUtils
import java.util.Calendar

class AuthActivity : AppCompatActivity() {

    private lateinit var tabLogIn: TextView
    private lateinit var tabSignUp: TextView
    private lateinit var authSwitcher: android.widget.ViewSwitcher
    private lateinit var tvError: TextView
    
    private val loginIdx = 0
    private val signUpIdx = 1

    private lateinit var etLoginUsername: EditText
    private lateinit var etLoginPassword: EditText
    private lateinit var btnLogIn: Button

    private lateinit var etSignUpUsername: EditText
    private lateinit var etSignUpEmail: EditText
    private lateinit var btnSetBirthDate: Button
    private lateinit var etSignUpPassword: EditText
    private lateinit var etSignUpConfirmPassword: EditText
    private lateinit var btnSignUp: Button
    private lateinit var btnGuestLogIn: Button
    private lateinit var btnSkipAuth: Button

    private var selectedBirthDateMillis: Long = 0L

    private val errorDismissHandler = Handler(Looper.getMainLooper())
    private val errorDismissRunnable = Runnable { clearError() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.applyToActivity(this)
        setContentView(R.layout.activity_auth)

        bindViews()
        setupTabs()
        setupBirthDatePicker()
        setupPasswordToggles()
        setupTextWatchers()
        setupActions()
        setupAdminSecretTrigger()
        setupThemeCycleButton()
        animateThemeHint()
    }

    private fun setupThemeCycleButton() {
        val xButton = findViewById<View>(R.id.btnThemeCycleX)
        if (xButton is android.widget.ImageView) {
            xButton.imageTintList = android.content.res.ColorStateList.valueOf(ThemeManager.getCachedAccentColor(this))
        }

        xButton?.setOnClickListener {
            com.bloxenix.player.ui.custom.ThemeCustomizationDialog.show(this)
        }
    }

    override fun onPause() {
        findViewById<com.bloxenix.player.ui.custom.DynamicDecorationView>(R.id.authDecorationView)?.pauseAnimation()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        ThemeManager.applyToActivity(this)
        val xButton = findViewById<View>(R.id.btnThemeCycleX)
        if (xButton is android.widget.ImageView) {
            xButton.imageTintList = android.content.res.ColorStateList.valueOf(ThemeManager.getCachedAccentColor(this))
        }
        val hideAnimation = getSharedPreferences("bloxenix_theme_prefs", MODE_PRIVATE)
            .getBoolean("hide_main_animation", false)
        val decView = findViewById<com.bloxenix.player.ui.custom.DynamicDecorationView>(R.id.authDecorationView)
        if (hideAnimation) {
            decView?.visibility = View.GONE
            decView?.pauseAnimation()
        } else {
            decView?.visibility = View.VISIBLE
            decView?.resumeAnimation()
        }
    }

    private fun animateThemeHint() {
        val hint = findViewById<TextView>(R.id.tvThemeHint) ?: return
        hint.postDelayed({
            hint.animate()
                .translationX(80f)
                .alpha(0f)
                .duration = 800L
            hint.postDelayed({ hint.visibility = View.GONE }, 850L)
        }, 2500L)
    }

    private fun bindViews() {
        tabLogIn = findViewById(R.id.tabLogIn)
        tabSignUp = findViewById(R.id.tabSignUp)
        authSwitcher = findViewById(R.id.authSwitcher)
        tvError = findViewById(R.id.tvAuthError)

        etLoginUsername = findViewById(R.id.etLoginUsername)
        etLoginPassword = findViewById(R.id.etLoginPassword)
        btnLogIn = findViewById(R.id.btnLogIn)

        etSignUpUsername = findViewById(R.id.etSignUpUsername)
        UsernameUtils.applyUsernameFilter(etSignUpUsername)

        etSignUpEmail = findViewById(R.id.etSignUpEmail)
        btnSetBirthDate = findViewById(R.id.btnSetBirthDate)
        etSignUpPassword = findViewById(R.id.etSignUpPassword)
        etSignUpConfirmPassword = findViewById(R.id.etSignUpConfirmPassword)
        btnSignUp = findViewById(R.id.btnSignUp)
        btnGuestLogIn = findViewById(R.id.btnGuestLogIn)
        btnSkipAuth = findViewById(R.id.btnSkipAuth)

        val switchAuthAnim = findViewById<android.widget.Switch>(R.id.switchHideAnimationAuth)
        val decorView = findViewById<com.bloxenix.player.ui.custom.DynamicDecorationView>(R.id.authDecorationView)
        val prefs = getSharedPreferences("bloxenix_theme_prefs", MODE_PRIVATE)
        val hideAnim = prefs.getBoolean("hide_main_animation", false)
        switchAuthAnim?.isChecked = hideAnim
        decorView?.visibility = if (hideAnim) View.GONE else View.VISIBLE

        switchAuthAnim?.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("hide_main_animation", checked).apply()
            decorView?.visibility = if (checked) View.GONE else View.VISIBLE
        }
    }

    private fun setupTabs() {
        tabLogIn.setOnClickListener { switchTab(loginIdx) }
        tabSignUp.setOnClickListener { switchTab(signUpIdx) }
        switchTab(loginIdx)
    }

    private fun switchTab(index: Int) {
        clearError()
        authSwitcher.displayedChild = index
        val activeColor = ThemeManager.getCachedAccentColor(this)
        val inactiveColor = getColor(R.color.text_secondary)

        if (index == loginIdx) {
            tabLogIn.setTextColor(activeColor)
            tabSignUp.setTextColor(inactiveColor)
        } else {
            tabSignUp.setTextColor(activeColor)
            tabLogIn.setTextColor(inactiveColor)
        }
    }

    private fun setupBirthDatePicker() {
        btnSetBirthDate.setOnClickListener {
            val calendar = Calendar.getInstance()
            if (selectedBirthDateMillis > 0L) {
                calendar.timeInMillis = selectedBirthDateMillis
            }

            CustomDatePickerDialog(
                context = this,
                initialYear = calendar.get(Calendar.YEAR),
                initialMonth = calendar.get(Calendar.MONTH),
                initialDay = calendar.get(Calendar.DAY_OF_MONTH),
                onDateSelected = { year, month, day ->
                    val selectedCal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, day)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }

                    selectedBirthDateMillis = selectedCal.timeInMillis
                    btnSetBirthDate.text = String.format("%02d/%02d/%04d", day, month + 1, year)
                    validateSignUpForm()
                }
            ).show()
        }
    }

    private fun setupPasswordToggles() {
        etLoginPassword.setupPasswordVisibilityToggle()
        etSignUpPassword.setupPasswordVisibilityToggle()
        etSignUpConfirmPassword.setupPasswordVisibilityToggle()
    }

    private fun EditText.setupPasswordVisibilityToggle() {
        var isPasswordVisible = false
        fun updateIcon() {
            val iconRes = if (isPasswordVisible) R.drawable.ic_eye_off else R.drawable.ic_eye
            val icon = androidx.appcompat.content.res.AppCompatResources.getDrawable(context, iconRes)
            setCompoundDrawablesWithIntrinsicBounds(null, null, icon, null)
        }
        updateIcon()
        setOnTouchListener { v, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                v.performClick()
                val drawableRight = compoundDrawables[2]
                if (drawableRight != null) {
                    val iconWidth = drawableRight.bounds.width()
                    if (event.rawX >= (right - iconWidth - paddingRight)) {
                        isPasswordVisible = !isPasswordVisible
                        if (isPasswordVisible) {
                            transformationMethod = android.text.method.HideReturnsTransformationMethod.getInstance()
                        } else {
                            transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
                        }
                        updateIcon()
                        setSelection(text?.length ?: 0)
                        return@setOnTouchListener true
                    }
                }
            }
            false
        }
    }

    private fun setupTextWatchers() {
        val loginWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                validateLoginForm()
            }
            override fun afterTextChanged(s: Editable?) {}
        }
        etLoginUsername.addTextChangedListener(loginWatcher)
        etLoginPassword.addTextChangedListener(loginWatcher)

        val signUpWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                validateSignUpForm()
            }
            override fun afterTextChanged(s: Editable?) {}
        }
        etSignUpUsername.addTextChangedListener(signUpWatcher)
        etSignUpEmail.addTextChangedListener(signUpWatcher)
        etSignUpPassword.addTextChangedListener(signUpWatcher)
        etSignUpConfirmPassword.addTextChangedListener(signUpWatcher)
    }

    private fun validateLoginForm() {
        val username = etLoginUsername.text.toString().trim()
        val password = etLoginPassword.text.toString()
        btnLogIn.isEnabled = username.isNotEmpty() && password.isNotEmpty()
    }

    private fun validateSignUpForm() {
        val username = etSignUpUsername.text.toString().trim()
        val email = etSignUpEmail.text.toString().trim()
        val password = etSignUpPassword.text.toString()
        val confirmPassword = etSignUpConfirmPassword.text.toString()

        val isValid = UsernameUtils.isValidUsername(username) &&
                email.isNotEmpty() &&
                selectedBirthDateMillis > 0L &&
                password.isNotEmpty() &&
                confirmPassword.isNotEmpty() &&
                password == confirmPassword

        btnSignUp.isEnabled = isValid
    }

    private fun navigateToMain() {
        val nextIntent = Intent(this, com.bloxenix.player.ui.main.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            if (intent?.data != null) {
                data = intent.data
                action = intent.action
            }
        }
        startActivity(nextIntent)
        finish()
    }

    private fun setupActions() {
        btnLogIn.setOnClickListener {
            val username = etLoginUsername.text.toString().trim()
            val password = etLoginPassword.text.toString()
            btnLogIn.isEnabled = false
            requestTurnstileToken(
                onVerified = { token ->
                    SessionManager.logIn(
                        context = this,
                        identifier = username,
                        password = password,
                        captchaToken = token,
                        onSuccess = {
                            btnLogIn.isEnabled = true
                            navigateToMain()
                        },
                        onError = { message ->
                            btnLogIn.isEnabled = true
                            showError(message)
                        }
                    )
                },
                onCancel = { btnLogIn.isEnabled = true }
            )
        }

        btnSignUp.setOnClickListener {
            val username = etSignUpUsername.text.toString().trim()
            val email = etSignUpEmail.text.toString().trim()
            val password = etSignUpPassword.text.toString()
            val confirmPassword = etSignUpConfirmPassword.text.toString()

            if (!UsernameUtils.isValidUsername(username)) {
                showError("Username must be 3-20 characters long and contain only lowercase letters, numbers, or underscores")
                return@setOnClickListener
            }
            if (password != confirmPassword) {
                showError("Passwords do not match")
                return@setOnClickListener
            }

            btnSignUp.isEnabled = false
            requestTurnstileToken(
                onVerified = { token ->
                    SessionManager.signUp(
                        context = this,
                        username = username,
                        password = password,
                        email = email,
                        birthDateMillis = selectedBirthDateMillis,
                        captchaToken = token,
                        onSuccess = {
                            btnSignUp.isEnabled = true
                            if (SessionManager.requiresEmailConfirmation) {
                                switchTab(loginIdx)
                                showError("Account created. Verify your email, then sign in.")
                            } else {
                                navigateToMain()
                            }
                        },
                        onError = { message ->
                            btnSignUp.isEnabled = true
                            showError(message)
                        }
                    )
                },
                onCancel = { btnSignUp.isEnabled = true }
            )
        }

        btnSkipAuth.setOnClickListener {
            SessionManager.startLocalTestSession(this)
            navigateToMain()
        }

        btnGuestLogIn.setOnClickListener {
            btnGuestLogIn.isEnabled = false
            requestTurnstileToken(
                onVerified = { token ->
                    SessionManager.loginAsGuest(
                        context = this,
                        captchaToken = token,
                        onSuccess = {
                            btnGuestLogIn.isEnabled = true
                            navigateToMain()
                        },
                        onError = { message ->
                            btnGuestLogIn.isEnabled = true
                            showError(message)
                        }
                    )
                },
                onCancel = { btnGuestLogIn.isEnabled = true }
            )
        }
    }

    private fun requestTurnstileToken(onVerified: (String) -> Unit, onCancel: () -> Unit) {
        val siteKey = BuildConfig.TURNSTILE_SITE_KEY
        if (siteKey.isBlank() || siteKey.startsWith("YOUR_")) {
            showError("Cloudflare Turnstile site key is not configured.")
            onCancel()
            return
        }

        val webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        lateinit var dialog: AlertDialog
        var completed = false
        webView.addJavascriptInterface(object {
            @JavascriptInterface
            fun onToken(token: String) {
                if (completed || token.isBlank() || token.length > 2048) return
                completed = true
                runOnUiThread {
                    dialog.dismiss()
                    webView.stopLoading()
                    webView.destroy()
                    onVerified(token)
                }
            }

            @JavascriptInterface
            fun onError(message: String) {
                if (completed) return
                completed = true
                runOnUiThread {
                    dialog.dismiss()
                    webView.stopLoading()
                    webView.destroy()
                    showError(message.take(160))
                    onCancel()
                }
            }
        }, "BloxenixCaptcha")

        dialog = AlertDialog.Builder(this)
            .setTitle("Security check")
            .setView(webView)
            .setNegativeButton("Cancel") { _, _ ->
                if (!completed) {
                    completed = true
                    webView.stopLoading()
                    webView.destroy()
                    onCancel()
                }
            }
            .create()
        dialog.setOnCancelListener {
            if (!completed) {
                completed = true
                webView.stopLoading()
                webView.destroy()
                onCancel()
            }
        }
        dialog.show()
        webView.webViewClient = WebViewClient()
        val captchaUrl = "https://bloxenix.netlify.app/captcha.html?sitekey=" + Uri.encode(siteKey)
        webView.loadUrl(captchaUrl)
    }

    private fun setupAdminSecretTrigger() {
        var tapCount = 0
        findViewById<View>(R.id.ivBrandIcon)?.setOnClickListener {
            tapCount++
            if (tapCount >= 5) {
                tapCount = 0
                val intent = Intent(this, com.bloxenix.player.ui.admin.ActivationCodeActivity::class.java)
                startActivity(intent)
            }
        }
    }

    private fun showError(message: String) {
        errorDismissHandler.removeCallbacks(errorDismissRunnable)
        tvError.text = message
        tvError.visibility = View.VISIBLE
        errorDismissHandler.postDelayed(errorDismissRunnable, 4000L)
    }

    private fun clearError() {
        errorDismissHandler.removeCallbacks(errorDismissRunnable)
        tvError.text = ""
        tvError.visibility = View.GONE
    }
}
