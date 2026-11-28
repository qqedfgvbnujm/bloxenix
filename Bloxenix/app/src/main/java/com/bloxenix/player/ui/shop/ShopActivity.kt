package com.bloxenix.player.ui.shop

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.ShopItem
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.engine.AvatarGLRenderer
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.util.Constants

class ShopActivity : BaseActivity() {

    private lateinit var ownedItemIds: MutableSet<String>
    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var avatarRenderer: AvatarGLRenderer
    private var lastTouchX = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_shop)

        findViewById<ImageButton>(R.id.btnCloseShop)?.setOnClickListener { finish() }

        ownedItemIds = mutableSetOf()

        setup3DAvatarView()
        setupSkinColorSwatches()
        loadUserData()

        val rv = findViewById<RecyclerView>(R.id.rvShopItems)
        if (rv != null) {
            rv.layoutManager = GridLayoutManager(this, 3)
            val uid = SessionManager.currentUserId()
            if (uid != null) {
                FirebaseClient.getRecordsList(
                    collection = Constants.COLLECTION_INVENTORY_ITEMS,
                    filter = "userId = '$uid'",
                    onSuccess = { items ->
                        ownedItemIds.addAll(items.mapNotNull { it.get("itemId")?.asString })
                        loadShopItems(rv)
                    },
                    onError = { loadShopItems(rv) }
                )
            } else {
                loadShopItems(rv)
            }
        }
    }

    private fun setup3DAvatarView() {
        avatarRenderer = AvatarGLRenderer()
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(3)
            setRenderer(avatarRenderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }

        val container = findViewById<FrameLayout>(R.id.avatar3dContainer)
        container?.addView(glSurfaceView, 0)

        avatarRenderer.attachTouchRotation(container ?: glSurfaceView)
    }

    private var selectedBodyPart = "Torso"

    private fun setupSkinColorSwatches() {
        val container = findViewById<LinearLayout>(R.id.containerAvatarColors) ?: return
        container.removeAllViews()

        val partsLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 8)
        }
        val parts = listOf("Head", "Torso", "L Arm", "R Arm", "L Leg", "R Leg")
        for (part in parts) {
            val btn = Button(this).apply {
                text = part
                textSize = 10f
                setPadding(8, 4, 8, 4)
                setOnClickListener {
                    selectedBodyPart = part
                    Toast.makeText(this@ShopActivity, "Coloring $part", Toast.LENGTH_SHORT).show()
                }
            }
            partsLayout.addView(btn)
        }
        container.addView(partsLayout)

        val skinColors = listOf(
            "#1E88E5", "#E53935", "#43A047", "#FB8C00",
            "#8E24AA", "#00ACC1", "#795548", "#37474F",
            "#FDD835", "#EC407A", "#000000", "#FFFFFF"
        )

        val swatchesLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        for (hex in skinColors) {
            val swatch = View(this)
            val params = LinearLayout.LayoutParams(48, 48)
            params.setMargins(6, 4, 6, 4)
            swatch.layoutParams = params
            swatch.setBackgroundColor(android.graphics.Color.parseColor(hex))
            swatch.setOnClickListener {
                applyBodyPartColor(selectedBodyPart, hex)
            }
            swatchesLayout.addView(swatch)
        }
        container.addView(swatchesLayout)
    }

    private fun applyBodyPartColor(part: String, hex: String) {
        val field = when (part) {
            "Head" -> { avatarRenderer.headColorHex = hex; "headColorHex" }
            "Torso" -> { avatarRenderer.torsoColorHex = hex; avatarRenderer.avatarColorHex = hex; "torsoColorHex" }
            "L Arm" -> { avatarRenderer.leftArmColorHex = hex; "leftArmColorHex" }
            "R Arm" -> { avatarRenderer.rightArmColorHex = hex; "rightArmColorHex" }
            "L Leg" -> { avatarRenderer.leftLegColorHex = hex; "leftLegColorHex" }
            "R Leg" -> { avatarRenderer.rightLegColorHex = hex; "rightLegColorHex" }
            else -> { avatarRenderer.avatarColorHex = hex; "avatarColorHex" }
        }
        val uid = SessionManager.currentUserId() ?: return
        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf(field to hex), {}, {})
    }

    private fun loadUserData() {
        val uid = SessionManager.currentUserId() ?: return
        FirebaseClient.getRecord(Constants.COLLECTION_USERS, uid, { doc ->
            val bloxys = doc.get("bloxys")?.asDouble ?: 0.0
            findViewById<TextView>(R.id.tvShopBloxysBalance)?.text = "${com.bloxenix.player.util.CurrencyUtils.formatBloxys(bloxys)} Bloxys"

            val shirtColor = doc.get("avatarColorHex")?.asString ?: "#1E88E5"
            avatarRenderer.avatarColorHex = shirtColor

            val headSkinColor = doc.get("skinColorHex")?.asString ?: "#FFCC80"
            avatarRenderer.skinColorHex = headSkinColor

            val equippedId = doc.get("equippedItemId")?.asString ?: ""
            if (equippedId.isNotEmpty()) {
                loadEquippedItemModel(equippedId)
            }
        }, {})
    }

    private fun loadEquippedItemModel(itemId: String) {
        FirebaseClient.getRecord(Constants.COLLECTION_SHOP_ITEMS, itemId, { doc ->
            val modelName = doc.get("modelName")?.asString
            val accType = doc.get("accessoryType")?.asString ?: "Hat"
            val name = doc.get("name")?.asString ?: "Item"
            avatarRenderer.equippedAccessoryModelName = if (modelName.isNullOrBlank()) name else modelName
            avatarRenderer.equippedAccessoryType = accType
        }, {})
    }

    private fun saveAvatarColor(hex: String) {
        val uid = SessionManager.currentUserId() ?: return
        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("avatarColorHex" to hex), {}, {})
    }

    private fun loadShopItems(rv: RecyclerView) {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_SHOP_ITEMS,
            perPage = 60,
            onSuccess = { items ->
                val list = items.mapNotNull { FirebaseClient.gson.fromJson(it, ShopItem::class.java) }
                rv.adapter = ShopItemAdapter(list, ownedItemIds) { item -> handleClick(item) }
            },
            onError = {}
        )
    }

    private fun handleClick(item: ShopItem) {
        val previewModel = if (item.modelName.isNotBlank()) item.modelName else item.name
        avatarRenderer.equippedAccessoryModelName = previewModel
        avatarRenderer.equippedAccessoryType = item.accessoryType

        if (ownedItemIds.contains(item.id)) {
            applyToAvatar(item)
        } else {
            confirmPurchase(item)
        }
    }

    private fun confirmPurchase(item: ShopItem) {
        com.bloxenix.player.ui.custom.AppCustomDialog(
            context = this,
            title = item.name,
            message = "Buy for ${com.bloxenix.player.util.CurrencyUtils.formatBloxys(item.priceBloxys)} Bloxys?",
            positiveText = "Buy",
            negativeText = "Cancel",
            onPositive = { purchaseItem(item) }
        ).show()
    }

    private fun purchaseItem(item: ShopItem) {
        val uid = SessionManager.currentUserId() ?: return
        SessionManager.getCurrentUserProfile { user ->
            if (user == null) return@getCurrentUserProfile
            if (!user.isBloxysUnlimited && user.bloxys < item.priceBloxys) {
                Toast.makeText(this, "Not enough Bloxys balance!", Toast.LENGTH_SHORT).show()
                return@getCurrentUserProfile
            }

            if (!user.isBloxysUnlimited) {
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("bloxys" to (user.bloxys - item.priceBloxys)), {}, {})
            }

            val invMap = mapOf("userId" to uid, "itemId" to item.id, "name" to item.name)
            FirebaseClient.createRecord(Constants.COLLECTION_INVENTORY_ITEMS, invMap, {
                ownedItemIds.add(item.id)
                SessionManager.clearCache()
                loadUserData()
                applyToAvatar(item)
            }, {})
        }
    }

    private fun applyToAvatar(item: ShopItem) {
        val uid = SessionManager.currentUserId() ?: return
        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("equippedItemId" to item.id), {}, {})
    }

    override fun onResume() {
        super.onResume()
        if (::glSurfaceView.isInitialized) glSurfaceView.onResume()
    }

    override fun onPause() {
        if (::glSurfaceView.isInitialized) glSurfaceView.onPause()
        super.onPause()
    }
}
