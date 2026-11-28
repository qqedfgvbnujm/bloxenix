package com.bloxenix.player.ui.exp

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.CustomMenuDialog
import com.bloxenix.player.util.Constants
import com.google.android.material.switchmaterial.SwitchMaterial

class LuckyWheelActivity : BaseActivity() {

    private lateinit var tvSpinPasses: TextView
    private lateinit var btnCloseWheel: ImageButton

    // Wheel 1
    private lateinit var spinnerPrizeOption1: TextView
    private lateinit var luckyWheelView1: ExpWheelView
    private lateinit var btnSpin1: Button
    private lateinit var switchAutoSpin1: SwitchMaterial

    // Wheel 2 (Level 50)
    private lateinit var spinnerPrizeOption2: TextView
    private lateinit var luckyWheelView2: ExpWheelView
    private lateinit var btnSpin2: Button
    private lateinit var tvLockWheel2: TextView
    private lateinit var switchAutoSpin2: SwitchMaterial

    // Wheel 3 (Level 150)
    private lateinit var spinnerPrizeOption3: TextView
    private lateinit var luckyWheelView3: ExpWheelView
    private lateinit var btnSpin3: Button
    private lateinit var tvLockWheel3: TextView
    private lateinit var switchAutoSpin3: SwitchMaterial

    private val autoSpinHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lucky_wheel)

        tvSpinPasses = findViewById(R.id.tvSpinPasses)
        btnCloseWheel = findViewById(R.id.btnCloseWheel)

        spinnerPrizeOption1 = findViewById(R.id.spinnerPrizeOption1)
        luckyWheelView1 = findViewById(R.id.luckyWheelView1)
        btnSpin1 = findViewById(R.id.btnSpinLuckyWheel1)
        switchAutoSpin1 = findViewById(R.id.switchAutoSpin1)

        spinnerPrizeOption2 = findViewById(R.id.spinnerPrizeOption2)
        luckyWheelView2 = findViewById(R.id.luckyWheelView2)
        btnSpin2 = findViewById(R.id.btnSpinLuckyWheel2)
        tvLockWheel2 = findViewById(R.id.tvLockWheel2)
        switchAutoSpin2 = findViewById(R.id.switchAutoSpin2)

        spinnerPrizeOption3 = findViewById(R.id.spinnerPrizeOption3)
        luckyWheelView3 = findViewById(R.id.luckyWheelView3)
        btnSpin3 = findViewById(R.id.btnSpinLuckyWheel3)
        tvLockWheel3 = findViewById(R.id.tvLockWheel3)
        switchAutoSpin3 = findViewById(R.id.switchAutoSpin3)

        btnCloseWheel.setOnClickListener { finish() }

        setupSelectors()
        setupAutoSpinListeners()
        loadUserPassesAndLevels()
    }

    private fun setupSelectors() {
        fun setupSpinner(tv: TextView, wheel: ExpWheelView) {
            tv.text = wheel.currentPrizeOption.label
            tv.setOnClickListener {
                val options = PrizeOption.entries.map { option ->
                    option.label to {
                        wheel.setPrizeOption(option)
                        tv.text = option.label
                    }
                }
                CustomMenuDialog(this, "Select Target Reward", options).show()
            }
        }

        setupSpinner(spinnerPrizeOption1, luckyWheelView1)
        setupSpinner(spinnerPrizeOption2, luckyWheelView2)
        setupSpinner(spinnerPrizeOption3, luckyWheelView3)

        btnSpin1.setOnClickListener { spinWheel(1, luckyWheelView1, 5500L, 1) }
        btnSpin2.setOnClickListener { spinWheel(2, luckyWheelView2, 4000L, 2) }
        btnSpin3.setOnClickListener { spinWheel(3, luckyWheelView3, 2000L, 3) }
    }

    private fun setupAutoSpinListeners() {
        switchAutoSpin1.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && btnSpin1.isEnabled && btnSpin1.visibility == View.VISIBLE) {
                spinWheel(1, luckyWheelView1, 5500L, 1)
            }
        }
        switchAutoSpin2.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && btnSpin2.isEnabled && btnSpin2.visibility == View.VISIBLE) {
                spinWheel(2, luckyWheelView2, 4000L, 2)
            }
        }
        switchAutoSpin3.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && btnSpin3.isEnabled && btnSpin3.visibility == View.VISIBLE) {
                spinWheel(3, luckyWheelView3, 2000L, 3)
            }
        }
    }

    private fun loadUserPassesAndLevels() {
        SessionManager.getCurrentUserProfile(forceRefresh = true) { user ->
            if (user == null) return@getCurrentUserProfile
            val lvl = user.level()
            val passes = if (user.isAdmin) "Spin Passes: ∞ (Admin)" else "Spin Passes: ${user.spinPasses}"
            tvSpinPasses.text = passes

            if (user.isAdmin || lvl >= 50) {
                btnSpin2.visibility = View.VISIBLE
                spinnerPrizeOption2.visibility = View.VISIBLE
                switchAutoSpin2.visibility = View.VISIBLE
                tvLockWheel2.visibility = View.GONE
            } else {
                btnSpin2.visibility = View.GONE
                spinnerPrizeOption2.visibility = View.GONE
                switchAutoSpin2.visibility = View.GONE
                tvLockWheel2.visibility = View.VISIBLE
                tvLockWheel2.text = "Unlock new wheel on level 50"
            }

            if (user.isAdmin || lvl >= 150) {
                btnSpin3.visibility = View.VISIBLE
                spinnerPrizeOption3.visibility = View.VISIBLE
                switchAutoSpin3.visibility = View.VISIBLE
                tvLockWheel3.visibility = View.GONE
            } else {
                btnSpin3.visibility = View.GONE
                spinnerPrizeOption3.visibility = View.GONE
                switchAutoSpin3.visibility = View.GONE
                tvLockWheel3.visibility = View.VISIBLE
                tvLockWheel3.text = "Unlock new wheel on level 150"
            }
        }
    }

    private fun spinWheel(wheelNumber: Int, wheelView: ExpWheelView, durationMs: Long, multiplier: Int) {
        SessionManager.getCurrentUserProfile { user ->
            if (user == null) return@getCurrentUserProfile
            if (!user.isAdmin && user.spinPasses <= 0) {
                when (wheelNumber) {
                    1 -> switchAutoSpin1.isChecked = false
                    2 -> switchAutoSpin2.isChecked = false
                    3 -> switchAutoSpin3.isChecked = false
                }
                return@getCurrentUserProfile
            }

            val spinBtn = when (wheelNumber) {
                1 -> btnSpin1
                2 -> btnSpin2
                else -> btnSpin3
            }

            spinBtn.isEnabled = false
            wheelView.spinWheel(durationMs) { won ->
                spinBtn.isEnabled = true

                val uid = user.id
                val updates = mutableMapOf<String, Any>()
                if (!user.isAdmin) {
                    updates["spinPasses"] = (user.spinPasses - 1).coerceAtLeast(0)
                }

                if (won) {
                    when (wheelView.currentPrizeOption) {
                        PrizeOption.EXP_100 -> {
                            updates["experience"] = user.experience + (100L * multiplier)
                        }
                        PrizeOption.BLOXYS_25 -> {
                            updates["bloxys"] = user.bloxys + (25.0 * multiplier)
                        }
                        PrizeOption.SUBSCRIPTION_1M -> {
                            val months = 30L * 24L * 60L * 60L * 1000L * multiplier
                            val newEnd = if (user.subscriptionEndDate > System.currentTimeMillis()) user.subscriptionEndDate + months else System.currentTimeMillis() + months
                            updates["isSubscribed"] = true
                            updates["subscriptionEndDate"] = newEnd
                        }
                    }
                }

                FirebaseClient.updateRecord(
                    collection = Constants.COLLECTION_USERS,
                    id = uid,
                    dataMap = updates,
                    onSuccess = {
                        SessionManager.clearCache()
                        loadUserPassesAndLevels()
                        checkAndScheduleAutoSpin(wheelNumber, wheelView, durationMs, multiplier)
                    },
                    onError = {
                        loadUserPassesAndLevels()
                        checkAndScheduleAutoSpin(wheelNumber, wheelView, durationMs, multiplier)
                    }
                )
            }
        }
    }

    private fun checkAndScheduleAutoSpin(wheelNumber: Int, wheelView: ExpWheelView, durationMs: Long, multiplier: Int) {
        val autoSpinSwitch = when (wheelNumber) {
            1 -> switchAutoSpin1
            2 -> switchAutoSpin2
            else -> switchAutoSpin3
        }
        if (autoSpinSwitch.isChecked && !isFinishing && !isDestroyed) {
            autoSpinHandler.postDelayed({
                if (autoSpinSwitch.isChecked && !isFinishing && !isDestroyed) {
                    spinWheel(wheelNumber, wheelView, durationMs, multiplier)
                }
            }, 1000L)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        autoSpinHandler.removeCallbacksAndMessages(null)
    }
}
