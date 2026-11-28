package com.bloxenix.player.util

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.bloxenix.player.R

object AppOnboardingHelper {

    private const val PREFS_NAME = "bloxenix_prefs"
    private const val KEY_SEEN_ONBOARDING = "has_seen_onboarding"

    fun checkAndShowOnboardingIfNeeded(activity: Activity) {
        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val seen = prefs.getBoolean(KEY_SEEN_ONBOARDING, false)
        if (seen) return

        DialogQueueManager.enqueue {
            startWalkthrough(activity) {
                prefs.edit().putBoolean(KEY_SEEN_ONBOARDING, true).apply()
                TelegramChannelHelper.showDialog(activity)
            }
        }
    }

    fun prepareForNewAccount(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SEEN_ONBOARDING, false).apply()
    }

    private fun startWalkthrough(activity: Activity, onComplete: () -> Unit) {
        showTourStep(
            activity,
            targetViewId = R.id.btnSearch,
            stepTitle = "Step 1: Search & Notifications",
            stepDescription = "Use the top search button to find games, and the bell icon to check latest app notifications.",
            onNext = {
                showTourStep(
                    activity,
                    targetViewId = R.id.playerCard,
                    stepTitle = "Step 2: Your 3D Avatar Profile",
                    stepDescription = "Here is your interactive 3D avatar card. Tap it to view your full profile and stats.",
                    onNext = {
                        showTourStep(
                            activity,
                            targetViewId = R.id.btnMore,
                            stepTitle = "Step 3: Studio & More Menu",
                            stepDescription = "Access the 3D Studio level editor, AI assistant, Lucky Wheel, Giveaways, and settings.",
                            onNext = {
                                showGameplaySimulationStep(activity, onComplete)
                            }
                        )
                    }
                )
            }
        )
    }

    private fun showTourStep(activity: Activity, targetViewId: Int, stepTitle: String, stepDescription: String, onNext: () -> Unit) {
        val root = activity.findViewById<android.view.ViewGroup>(android.R.id.content) ?: return
        val targetView = activity.findViewById<View>(targetViewId)

        val overlay = object : FrameLayout(activity) {
            override fun dispatchDraw(canvas: android.graphics.Canvas) {
                super.dispatchDraw(canvas)
                if (targetView != null) {
                    val loc = intArrayOf(0, 0)
                    targetView.getLocationInWindow(loc)
                    val x = loc[0] + (targetView.width / 2f)
                    val y = loc[1] + (targetView.height / 2f)
                    val radius = maxOf(targetView.width, targetView.height) * 0.9f

                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#CC000000")
                    }
                    val clearPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
                    }

                    // Draw dark overlay with spotlight cutout circle around target button
                    val saveCount = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                    canvas.drawCircle(x, y, radius, clearPaint)
                    canvas.restoreToCount(saveCount)
                } else {
                    canvas.drawColor(Color.parseColor("#CC000000"))
                }
            }
        }.apply {
            layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
            setWillNotDraw(false)
            isClickable = true
            isFocusable = true
        }

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_card_rounded)
            setPadding(40, 40, 40, 40)
            val params = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER
                leftMargin = 48
                rightMargin = 48
            }
            layoutParams = params
        }

        val tvTitle = TextView(activity).apply {
            text = stepTitle
            setTextColor(activity.getColor(R.color.text_primary))
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 16)
        }
        card.addView(tvTitle)

        val tvDesc = TextView(activity).apply {
            text = stepDescription
            setTextColor(activity.getColor(R.color.text_secondary))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        card.addView(tvDesc)

        val btnNext = Button(activity).apply {
            text = "Next ➔"
            setOnClickListener {
                root.removeView(overlay)
                onNext()
            }
        }
        card.addView(btnNext)

        overlay.addView(card)
        root.addView(overlay)
    }

    private fun showGameplaySimulationStep(activity: Activity, onComplete: () -> Unit) {
        val root = activity.findViewById<android.view.ViewGroup>(android.R.id.content) ?: return
        val overlay = FrameLayout(activity).apply {
            layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#E60B0B12"))
            isClickable = true
            isFocusable = true
        }

        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            val params = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER
            }
            layoutParams = params
        }

        val tvTitle = TextView(activity).apply {
            text = "Step 4: Gameplay Mode Walkthrough"
            setTextColor(activity.getColor(R.color.text_primary))
            textSize = 20f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 16)
            gravity = Gravity.CENTER
        }
        content.addView(tvTitle)

        val tvDesc = TextView(activity).apply {
            text = "When playing 3D games in Bloxenix:\n\n• Use the left Joystick to move around.\n• Use the Jump button on the right to jump over obstacles.\n• Tap the Emote wheel to express emotions with other players.\n• Use Voice Chat to talk in proximity!"
            setTextColor(activity.getColor(R.color.text_secondary))
            textSize = 14f
            setPadding(0, 0, 0, 32)
        }
        content.addView(tvDesc)

        val btnFinish = Button(activity).apply {
            text = "Finish Walkthrough"
            setOnClickListener {
                root.removeView(overlay)
                android.widget.Toast.makeText(activity, "Walkthrough completed!", android.widget.Toast.LENGTH_SHORT).show()
                DialogQueueManager.onDialogDismissed()
                onComplete()
            }
        }
        content.addView(btnFinish)

        overlay.addView(content)
        root.addView(overlay)
    }
}
