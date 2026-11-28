package com.bloxenix.player.ui.settings

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.bloxenix.player.R

class StudioSettingsFragment : Fragment() {

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_studio_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val switchEasyScripting = view.findViewById<Switch>(R.id.switchEasyScripting)
        val etPosSnap = view.findViewById<EditText>(R.id.etPositionSnap)
        val etRotSnap = view.findViewById<EditText>(R.id.etRotationSnap)
        val btnSave = view.findViewById<Button>(R.id.btnSaveStudioSettings)

        val prefs = requireContext().getSharedPreferences("bloxenix_studio_prefs", Context.MODE_PRIVATE)

        switchEasyScripting.isChecked = prefs.getBoolean("easy_scripting_enabled", false)
        etPosSnap.setText(prefs.getFloat("position_snap_grid", 1.0f).toString())
        etRotSnap.setText(prefs.getFloat("rotation_snap_grid", 15.0f).toString())

        btnSave.setOnClickListener {
            val easyScripting = switchEasyScripting.isChecked
            val posSnap = etPosSnap.text.toString().toFloatOrNull() ?: 1.0f
            val rotSnap = etRotSnap.text.toString().toFloatOrNull() ?: 15.0f

            prefs.edit()
                .putBoolean("easy_scripting_enabled", easyScripting)
                .putFloat("position_snap_grid", posSnap)
                .putFloat("rotation_snap_grid", rotSnap)
                .apply()

            Toast.makeText(requireContext(), "Studio settings saved!", Toast.LENGTH_SHORT).show()
        }
    }
}
