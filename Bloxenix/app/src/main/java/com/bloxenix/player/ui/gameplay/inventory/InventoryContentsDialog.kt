package com.bloxenix.player.ui.gameplay.inventory

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.custom.AppCustomDialog

data class InventoryItem(var id: String = "", var name: String = "", var previewUrl: String = "")

class InventoryContentsDialog : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_inventory_contents, null)
        val rv = view.findViewById<RecyclerView>(R.id.rvInventoryItems)
        rv.layoutManager = GridLayoutManager(requireContext(), 3)

        val uid = SessionManager.currentUserId()
        if (uid != null) {
            FirebaseClient.getRecordsList(
                collection = com.bloxenix.player.util.Constants.COLLECTION_INVENTORY_ITEMS,
                filter = "userId = '$uid'",
                onSuccess = { items ->
                    val list = items.mapNotNull { FirebaseClient.gson.fromJson(it, InventoryItem::class.java) }
                    rv.adapter = InventoryItemAdapter(list)
                },
                onError = {}
            )
        }

        val dialog = AppCustomDialog(
            context = requireContext(),
            title = "Inventory Items",
            message = null,
            positiveText = "Close",
            onPositive = {}
        )
        dialog.customView = view
        return dialog
    }
}
