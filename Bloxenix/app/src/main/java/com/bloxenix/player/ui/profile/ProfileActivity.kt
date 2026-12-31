package com.bloxenix.player.ui.profile

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.User
import com.bloxenix.player.data.repository.FriendRepository
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.settings.SettingsActivity
import com.bloxenix.player.util.Constants
import com.bumptech.glide.Glide
import de.hdodenhof.circleimageview.CircleImageView

class ProfileActivity : BaseActivity() {

    private var profileUserId: String = ""
    private var isOwnProfile = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        val myId = SessionManager.currentUserId()
        profileUserId = intent.getStringExtra("extra_profile_user_id") ?: myId ?: run { finish(); return }
        isOwnProfile = profileUserId == myId

        findViewById<ImageButton>(R.id.btnCloseProfile).setOnClickListener { finish() }
        loadProfile()
    }

    private fun loadProfile() {
        FirebaseClient.getRecord(Constants.COLLECTION_USERS, profileUserId, { doc ->
            val user = FirebaseClient.gson.fromJson(doc, User::class.java) ?: return@getRecord
            bind(user)
        }, {})
    }

    private fun bind(user: User) {
        findViewById<TextView>(R.id.tvProfileNickname).text = user.nickname
        findViewById<TextView>(R.id.tvProfileUsername).text = "@${user.username}"
        findViewById<TextView>(R.id.tvProfileExp).text = "Level ${user.level()} · ${user.expIntoLevel()}/100 Exp"
        
        val ivAvatar = findViewById<CircleImageView>(R.id.ivProfileAvatar)
        val glAvatar = findViewById<android.opengl.GLSurfaceView>(R.id.glProfileAvatar3D)

        if (!user.avatarUrl.isNullOrBlank()) {
            glAvatar?.visibility = android.view.View.GONE
            ivAvatar?.visibility = android.view.View.VISIBLE
            ivAvatar?.let {
                Glide.with(this)
                    .load(user.avatarUrl)
                    .placeholder(R.drawable.ic_tab_profile)
                    .error(R.drawable.ic_tab_profile)
                    .into(it)
            }
        } else if (glAvatar != null) {
            ivAvatar?.visibility = android.view.View.GONE
            glAvatar.visibility = android.view.View.VISIBLE
            try {
                val existingRenderer = glAvatar.getTag(R.id.glProfileAvatar3D) as? com.bloxenix.player.engine.AvatarGLRenderer
                if (existingRenderer != null) {
                    if (!user.avatarColorHex.isNullOrBlank()) existingRenderer.avatarColorHex = user.avatarColorHex
                    if (!user.skinColorHex.isNullOrBlank()) existingRenderer.skinColorHex = user.skinColorHex
                    glAvatar.requestRender()
                } else {
                    glAvatar.setEGLContextClientVersion(3)
                    val renderer = com.bloxenix.player.engine.AvatarGLRenderer()
                    if (!user.avatarColorHex.isNullOrBlank()) renderer.avatarColorHex = user.avatarColorHex
                    if (!user.skinColorHex.isNullOrBlank()) renderer.skinColorHex = user.skinColorHex
                    if (!user.headColorHex.isNullOrBlank()) renderer.headColorHex = user.headColorHex
                    if (!user.torsoColorHex.isNullOrBlank()) renderer.torsoColorHex = user.torsoColorHex
                    if (!user.leftArmColorHex.isNullOrBlank()) renderer.leftArmColorHex = user.leftArmColorHex
                    if (!user.rightArmColorHex.isNullOrBlank()) renderer.rightArmColorHex = user.rightArmColorHex
                    if (!user.leftLegColorHex.isNullOrBlank()) renderer.leftLegColorHex = user.leftLegColorHex
                    if (!user.rightLegColorHex.isNullOrBlank()) renderer.rightLegColorHex = user.rightLegColorHex

                    glAvatar.setRenderer(renderer)
                    glAvatar.renderMode = android.opengl.GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    renderer.attachTouchRotation(glAvatar)
                    glAvatar.setTag(R.id.glProfileAvatar3D, renderer)
                }
            } catch (_: Throwable) {
                glAvatar.visibility = android.view.View.GONE
                ivAvatar?.visibility = android.view.View.VISIBLE
                ivAvatar?.let {
                    Glide.with(this).load(R.drawable.ic_tab_profile).into(it)
                }
            }
        } else {
            ivAvatar?.visibility = android.view.View.VISIBLE
            ivAvatar?.let {
                Glide.with(this).load(R.drawable.ic_tab_profile).into(it)
            }
        }

        val badgesContainer = findViewById<android.widget.LinearLayout>(R.id.profileBadgesContainer)
        badgesContainer.removeAllViews()
        if (user.isAdmin) {
            addBadge(badgesContainer, "ADMIN", R.color.bloxenix_red)
        }
        if (user.isModerator) {
            addBadge(badgesContainer, "MOD", R.color.bloxenix_blue)
        }
        if (user.isSubscribed) {
            addIconBadge(badgesContainer, R.drawable.ic_subscription_x, R.color.badge_private)
        }

        val btnEdit = findViewById<Button>(R.id.btnEditProfile)
        val btnAddFriend = findViewById<Button>(R.id.btnAddFriend)

        if (isOwnProfile) {
            btnEdit.visibility = android.view.View.VISIBLE
            btnAddFriend.visibility = android.view.View.GONE
            btnEdit.setOnClickListener {
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        } else {
            btnEdit.visibility = android.view.View.GONE
            btnAddFriend.visibility = android.view.View.VISIBLE

            btnAddFriend.setOnClickListener {
                val myId = SessionManager.currentUserId() ?: return@setOnClickListener
                FriendRepository.sendFriendRequest(myId, user.id) { success ->
                    val message = if (success) "Friend request sent" else "Failed to send request"
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun addBadge(container: android.widget.LinearLayout, text: String, colorRes: Int) {
        val tv = TextView(this)
        tv.text = text
        tv.setTextColor(Color.WHITE)
        tv.background = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.bg_currency_pill)
        val badgeColor = if (colorRes == R.color.bloxenix_red) com.bloxenix.player.util.ThemeManager.getCachedAccentColor(this) else getColor(colorRes)
        tv.backgroundTintList = android.content.res.ColorStateList.valueOf(badgeColor)
        tv.textSize = 9f
        tv.setTypeface(null, android.graphics.Typeface.BOLD)
        tv.setPadding(12, 4, 12, 4)
        val params = android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
        )
        if (container.childCount > 0) {
            params.marginStart = 6
        }
        tv.layoutParams = params
        container.addView(tv)
    }

    private fun addIconBadge(container: android.widget.LinearLayout, drawableRes: Int, colorRes: Int) {
        val iv = android.widget.ImageView(this)
        iv.setImageResource(drawableRes)
        iv.imageTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#8E24AA"))
        val sizePx = (28 * resources.displayMetrics.density).toInt()
        val params = android.widget.LinearLayout.LayoutParams(sizePx, sizePx)
        if (container.childCount > 0) {
            params.marginStart = (8 * resources.displayMetrics.density).toInt()
        }
        iv.layoutParams = params
        container.addView(iv)
    }
}
