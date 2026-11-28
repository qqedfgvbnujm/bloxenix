package com.bloxenix.player.ui.custom

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.bloxenix.player.R
import com.bloxenix.player.util.IconManager
import com.bloxenix.player.util.ThemeManager

object ThemeCustomizationDialog {

    private val mainColors = listOf("#E53935", "#FB8C00", "#FDD835", "#43A047", "#00ACC1", "#1E88E5", "#8E24AA")

    fun show(activity: Activity) {
        val density = activity.resources.displayMetrics.density

        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((16 * density).toInt(), (12 * density).toInt(), (16 * density).toInt(), (12 * density).toInt())
        }

        // Section 1: Main Theme Color Selector
        val tvColorTitle = TextView(activity).apply {
            text = "Select Main Theme Color"
            setTextColor(activity.getColor(R.color.text_primary))
            textSize = 15f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, (12 * density).toInt())
        }
        layout.addView(tvColorTitle)

        val swatchesContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (16 * density).toInt())
        }

        val swatchSize = (36 * density).toInt()
        val swatchMargin = (4 * density).toInt()

        for (hex in mainColors) {
            val swatch = View(activity)
            val params = LinearLayout.LayoutParams(swatchSize, swatchSize).apply {
                setMargins(swatchMargin, swatchMargin, swatchMargin, swatchMargin)
            }
            swatch.layoutParams = params
            swatch.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(hex))
            }
            swatch.setOnClickListener {
                ThemeManager.cacheAccentColor(activity, hex)
                IconManager.updateIcon(activity, hex)
                ThemeManager.applyToActivity(activity)
                Toast.makeText(activity, "Main color updated!", Toast.LENGTH_SHORT).show()
                activity.recreate()
            }
            swatchesContainer.addView(swatch)
        }
        layout.addView(swatchesContainer)

        // Section 2: Background Animation Toggle
        val animRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, (12 * density).toInt(), 0, (16 * density).toInt())
        }

        val tvAnimLabel = TextView(activity).apply {
            text = "Disable Background Animation"
            setTextColor(activity.getColor(R.color.text_primary))
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        animRow.addView(tvAnimLabel)

        val prefs = activity.getSharedPreferences("bloxenix_theme_prefs", Context.MODE_PRIVATE)
        val switchAnim = Switch(activity).apply {
            isChecked = prefs.getBoolean("hide_main_animation", false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("hide_main_animation", checked).apply()
                activity.findViewById<DynamicDecorationView>(R.id.authDecorationView)?.apply {
                    visibility = if (checked) View.GONE else View.VISIBLE
                    if (checked) pauseAnimation() else resumeAnimation()
                }
                activity.findViewById<DynamicDecorationView>(R.id.mainDecorationView)?.apply {
                    visibility = if (checked) View.GONE else View.VISIBLE
                    if (checked) pauseAnimation() else resumeAnimation()
                }
            }
        }
        animRow.addView(switchAnim)
        layout.addView(animRow)

        // Section 3: Instant Auth & App Plugins
        val tvPluginTitle = TextView(activity).apply {
            text = "Active Auth & App Plugins"
            setTextColor(activity.getColor(R.color.text_primary))
            textSize = 15f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, (12 * density).toInt(), 0, (8 * density).toInt())
        }
        layout.addView(tvPluginTitle)

        val btnBrowsePlugins = Button(activity).apply {
            text = "Browse Plugins"
            tag = "secondary"
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            setOnClickListener {
                val intent = Intent(activity, com.bloxenix.player.ui.plugins.PluginsActivity::class.java)
                intent.putExtra("extra_hide_create_button", true)
                activity.startActivity(intent)
            }
        }
        layout.addView(btnBrowsePlugins)

        AppCustomDialog(
            context = activity,
            title = "Theme & Plugin Settings",
            message = null,
            positiveText = "Close",
            onPositive = {}
        ).apply { customView = layout }.show()
    }
}
