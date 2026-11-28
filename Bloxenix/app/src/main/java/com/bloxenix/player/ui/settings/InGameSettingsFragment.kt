package com.bloxenix.player.ui.settings

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.bloxenix.player.R
import com.bloxenix.player.ui.custom.CustomMenuDialog
import com.bloxenix.player.util.HapticUtils

class InGameSettingsFragment : Fragment() {

    private val fpsOptions = listOf("30 FPS", "60 FPS", "90 FPS", "120 FPS", "Unlimited")
    private val controlModes = listOf("Dynamic Thumbstick", "Classic D-Pad", "Tap to Move", "Follow Camera")

    private fun prefs(): SharedPreferences =
        requireContext().getSharedPreferences("bloxenix_ingame_settings", Context.MODE_PRIVATE)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_ingame_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.let { act -> com.bloxenix.player.util.ThemeManager.applyToActivity(act) }
        val prefs = prefs()

        val seekMaster = view.findViewById<SeekBar>(R.id.seekMasterVolume)
        val seekMusic = view.findViewById<SeekBar>(R.id.seekMusicVolume)
        val seekSfx = view.findViewById<SeekBar>(R.id.seekSfxVolume)
        val seekVoice = view.findViewById<SeekBar>(R.id.seekVoiceVolume)
        val seekGraphics = view.findViewById<SeekBar>(R.id.seekGraphicsQuality)
        val seekCameraSens = view.findViewById<SeekBar>(R.id.seekCameraSensitivity)
        val seekFov = view.findViewById<SeekBar>(R.id.seekFov)

        val switchDebug = view.findViewById<Switch>(R.id.switchDebugWindow)
        val switchVsync = view.findViewById<Switch>(R.id.switchVsync)
        val switchShadows = view.findViewById<Switch>(R.id.switchShadows)
        val switch3dFaces = view.findViewById<Switch>(R.id.switch3dFaces)
        val switchAntiAliasing = view.findViewById<Switch>(R.id.switchAntiAliasing)
        val switchShowFpsPing = view.findViewById<Switch>(R.id.switchShowFpsPing)
        val switchAutoJump = view.findViewById<Switch>(R.id.switchAutoJump)
        val switchShiftLock = view.findViewById<Switch>(R.id.switchShiftLock)

        val tvMaxFps = view.findViewById<TextView>(R.id.spinnerMaxFps)
        val tvControlMode = view.findViewById<TextView>(R.id.spinnerControlMode)
        val tvHaptics = view.findViewById<TextView>(R.id.spinnerInGameHaptics)

        val curFps = prefs.getString("maxFps", "60 FPS") ?: "60 FPS"
        val curControlMode = prefs.getString("controlMode", "Dynamic Thumbstick") ?: "Dynamic Thumbstick"
        val curHapticMode = HapticUtils.getHapticMode(requireContext())

        tvMaxFps?.text = curFps
        tvControlMode?.text = curControlMode
        tvHaptics?.text = curHapticMode.title

        tvHaptics?.setOnClickListener {
            val options = com.bloxenix.player.util.HapticMode.entries.map { mode ->
                mode.title to {
                    HapticUtils.setHapticMode(requireContext(), mode)
                    tvHaptics.text = mode.title
                    HapticUtils.vibrate(tvHaptics)
                }
            }
            CustomMenuDialog(requireContext(), "Haptics", options).show()
        }

        tvMaxFps?.setOnClickListener {
            val options = fpsOptions.map { fps ->
                fps to {
                    tvMaxFps.text = fps
                    prefs.edit().putString("maxFps", fps).apply()
                }
            }
            CustomMenuDialog(requireContext(), "Maximum FPS", options).show()
        }

        tvControlMode?.setOnClickListener {
            val options = controlModes.map { mode ->
                mode to {
                    tvControlMode.text = mode
                    prefs.edit().putString("controlMode", mode).apply()
                }
            }
            CustomMenuDialog(requireContext(), "Movement Control Mode", options).show()
        }

        val hudPrefs = requireContext().getSharedPreferences("bloxenix_hud_prefs", Context.MODE_PRIVATE)

        val seekJoystick = view.findViewById<SeekBar>(R.id.seekJoystickScale)
        val seekHudOpacity = view.findViewById<SeekBar>(R.id.seekHudOpacity)
        val tvJoystickLabel = view.findViewById<TextView>(R.id.tvJoystickScaleLabel)
        val tvHudOpacityLabel = view.findViewById<TextView>(R.id.tvHudOpacityLabel)
        val switchLeftHanded = view.findViewById<Switch>(R.id.switchLeftHanded)

        val curJoystickScale = hudPrefs.getInt("joystick_scale", 100)
        val curHudOpacity = hudPrefs.getInt("hud_opacity", 100)

        tvJoystickLabel?.text = "Joystick Size: $curJoystickScale%"
        tvHudOpacityLabel?.text = "HUD Button Opacity: $curHudOpacity%"

        seekJoystick?.progress = (curJoystickScale - 50).coerceIn(0, 100)
        seekHudOpacity?.progress = (curHudOpacity - 20).coerceIn(0, 80)
        switchLeftHanded?.isChecked = hudPrefs.getBoolean("left_handed_mode", false)

        seekJoystick?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val scale = progress + 50
                tvJoystickLabel?.text = "Joystick Size: $scale%"
                if (fromUser) hudPrefs.edit().putInt("joystick_scale", scale).apply()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        seekHudOpacity?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val opacity = progress + 20
                tvHudOpacityLabel?.text = "HUD Button Opacity: $opacity%"
                if (fromUser) hudPrefs.edit().putInt("hud_opacity", opacity).apply()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        switchLeftHanded?.setOnCheckedChangeListener { _, checked ->
            hudPrefs.edit().putBoolean("left_handed_mode", checked).apply()
        }

        seekMaster?.progress = prefs.getInt("masterVolume", 100)
        seekMusic?.progress = prefs.getInt("musicVolume", 100)
        seekSfx?.progress = prefs.getInt("sfxVolume", 100)
        seekVoice?.progress = prefs.getInt("voiceVolume", 100)
        seekGraphics?.progress = prefs.getInt("graphicsQuality", 3)
        seekCameraSens?.progress = prefs.getInt("cameraSensitivity", 50)
        seekFov?.progress = prefs.getInt("fov", 30)

        switchDebug?.isChecked = prefs.getBoolean("debugWindow", false)
        switchVsync?.isChecked = prefs.getBoolean("vsyncEnabled", true)
        switchShadows?.isChecked = prefs.getBoolean("shadowsEnabled", true)
        switch3dFaces?.isChecked = prefs.getBoolean("3dFacesEnabled", true)
        switchAntiAliasing?.isChecked = prefs.getBoolean("antiAliasing", true)
        switchShowFpsPing?.isChecked = prefs.getBoolean("showFpsPing", false)
        switchAutoJump?.isChecked = prefs.getBoolean("autoJump", true)
        switchShiftLock?.isChecked = prefs.getBoolean("shiftLock", true)

        seekMaster?.setOnSeekBarChangeListener(simpleSeekListener { prefs.edit().putInt("masterVolume", it).apply() })
        seekMusic?.setOnSeekBarChangeListener(simpleSeekListener { prefs.edit().putInt("musicVolume", it).apply() })
        seekSfx?.setOnSeekBarChangeListener(simpleSeekListener { prefs.edit().putInt("sfxVolume", it).apply() })
        seekVoice?.setOnSeekBarChangeListener(simpleSeekListener { prefs.edit().putInt("voiceVolume", it).apply() })
        seekGraphics?.setOnSeekBarChangeListener(simpleSeekListener { prefs.edit().putInt("graphicsQuality", it).apply() })
        seekCameraSens?.setOnSeekBarChangeListener(simpleSeekListener { prefs.edit().putInt("cameraSensitivity", it).apply() })
        seekFov?.setOnSeekBarChangeListener(simpleSeekListener { prefs.edit().putInt("fov", it).apply() })

        switchDebug?.setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("debugWindow", checked).apply() }
        switchVsync?.setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("vsyncEnabled", checked).apply() }
        switchShadows?.setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("shadowsEnabled", checked).apply() }
        switch3dFaces?.setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("3dFacesEnabled", checked).apply() }
        switchAntiAliasing?.setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("antiAliasing", checked).apply() }
        switchShowFpsPing?.setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("showFpsPing", checked).apply() }
        switchAutoJump?.setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("autoJump", checked).apply() }
        switchShiftLock?.setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("shiftLock", checked).apply() }
    }

    private fun simpleSeekListener(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            if (fromUser) onChange(progress)
        }
        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    }

    override fun onResume() {
        super.onResume()
        activity?.let { act -> com.bloxenix.player.util.ThemeManager.applyToActivity(act) }
    }

    companion object {
        fun isDebugWindowEnabled(context: Context): Boolean =
            context.getSharedPreferences("bloxenix_ingame_settings", Context.MODE_PRIVATE)
                .getBoolean("debugWindow", false)

        fun is3dFacesEnabled(context: Context): Boolean =
            context.getSharedPreferences("bloxenix_ingame_settings", Context.MODE_PRIVATE)
                .getBoolean("3dFacesEnabled", true)

        fun getMaxFps(context: Context): String =
            context.getSharedPreferences("bloxenix_ingame_settings", Context.MODE_PRIVATE)
                .getString("maxFps", "60 FPS") ?: "60 FPS"

        fun isVsyncEnabled(context: Context): Boolean =
            context.getSharedPreferences("bloxenix_ingame_settings", Context.MODE_PRIVATE)
                .getBoolean("vsyncEnabled", true)

        fun areShadowsEnabled(context: Context): Boolean =
            context.getSharedPreferences("bloxenix_ingame_settings", Context.MODE_PRIVATE)
                .getBoolean("shadowsEnabled", true)

        fun getCameraSensitivity(context: Context): Float =
            context.getSharedPreferences("bloxenix_ingame_settings", Context.MODE_PRIVATE)
                .getInt("cameraSensitivity", 50) / 50f

        fun getFov(context: Context): Float =
            40f + context.getSharedPreferences("bloxenix_ingame_settings", Context.MODE_PRIVATE)
                .getInt("fov", 30).toFloat()
    }
}
