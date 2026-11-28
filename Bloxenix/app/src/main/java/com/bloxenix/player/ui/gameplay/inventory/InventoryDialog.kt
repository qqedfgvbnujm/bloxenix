package com.bloxenix.player.ui.gameplay.inventory

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Button
import androidx.fragment.app.DialogFragment
import com.bloxenix.player.R
import com.bloxenix.player.ui.custom.AppCustomDialog

class InventoryDialog : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_inventory_menu, null)

        view.findViewById<Button>(R.id.btnRespawnFromMenu).setOnClickListener {
            (requireActivity() as? com.bloxenix.player.ui.gameplay.GameplayActivity)?.let {
                dismiss()
                val intent = android.content.Intent(requireContext(), com.bloxenix.player.ui.gameplay.PauseMenuActivity::class.java)
                requireActivity().startActivityForResult(intent, 1001)
            }
        }
        view.findViewById<Button>(R.id.btnOpenInventory).setOnClickListener {
            dismiss()
            InventoryContentsDialog().show(parentFragmentManager, "inventory_contents")
        }

        val dialog = AppCustomDialog(
            context = requireContext(),
            title = "Inventory Menu",
            message = null,
            positiveText = "Close",
            onPositive = {}
        )
        dialog.customView = view
        return dialog
    }
}
