package com.bloxenix.player.ui.custom

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.bloxenix.player.R
import com.bloxenix.player.util.ThemeManager

class AppCustomDialog(
    context: Context,
    private val title: String,
    private val message: String?,
    private val positiveText: String = "OK",
    private val negativeText: String? = null,
    private val onPositive: () -> Unit,
    private val onNegative: (() -> Unit)? = null,
    private val negativeIsPrimary: Boolean = false,
    private val requireHoldToConfirm: Boolean = false,
    private val holdTimerSeconds: Int = 5
) : Dialog(context, R.style.Theme_Bloxenix) {

    var customView: View? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setCanceledOnTouchOutside(true)
        setCancelable(true)
        window?.attributes?.windowAnimations = android.R.style.Animation_Dialog
        window?.setBackgroundDrawableResource(android.R.color.transparent)
        window?.setGravity(Gravity.CENTER)

        val displayMetrics = context.resources.displayMetrics
        val width = (displayMetrics.widthPixels * 0.88f).toInt()
        val maxWidth = (450 * displayMetrics.density).toInt()
        val finalWidth = if (width > maxWidth) maxWidth else width

        window?.setLayout(
            finalWidth,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        setContentView(R.layout.dialog_app_custom)

        findViewById<TextView>(R.id.tvCustomDialogTitle).text = title
        val tvMsg = findViewById<TextView>(R.id.tvCustomDialogMessage)
        if (!message.isNullOrBlank()) {
            tvMsg.text = message
            tvMsg.visibility = View.VISIBLE
        } else {
            tvMsg.visibility = View.GONE
        }

        val container = findViewById<FrameLayout>(R.id.customDialogContentContainer)
        if (customView != null) {
            container.addView(customView)
            container.visibility = View.VISIBLE
        } else {
            container.visibility = View.GONE
        }

        val btnPos = findViewById<Button>(R.id.btnCustomDialogPositive)
        val parentGroup = btnPos.parent as? ViewGroup

        if (requireHoldToConfirm && parentGroup != null) {
            btnPos.visibility = View.GONE
            val holdView = HoldToDeleteButtonView(context)
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                weight = 1f
            }
            holdView.layoutParams = lp
            holdView.setup(
                initialTimerSeconds = holdTimerSeconds,
                holdDurationMs = 5000L,
                drainDurationMs = 1000L,
                normalText = positiveText,
                holdText = "Hold to Confirm (5s)",
                completedText = "Confirmed...",
                onConfirm = {
                    dismiss()
                    onPositive()
                }
            )
            parentGroup.addView(holdView)
        } else {
            btnPos.text = positiveText
            btnPos.setOnClickListener {
                com.bloxenix.player.util.HapticUtils.vibrate(it)
                dismiss()
                onPositive()
            }
        }

        val btnNeg = findViewById<Button>(R.id.btnCustomDialogNegative)
        if (!negativeText.isNullOrBlank()) {
            btnNeg.text = negativeText
            btnNeg.visibility = View.VISIBLE
            btnNeg.setOnClickListener {
                com.bloxenix.player.util.HapticUtils.vibrate(it)
                dismiss()
                onNegative?.invoke()
            }
        } else {
            btnNeg.visibility = View.GONE
        }

        (context as? Activity)?.let { act ->
            ThemeManager.applyToActivity(act)
        }
        ThemeManager.applyToDialog(this)
    }
}
