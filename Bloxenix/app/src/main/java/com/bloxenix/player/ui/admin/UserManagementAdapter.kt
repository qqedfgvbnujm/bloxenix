package com.bloxenix.player.ui.admin

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.User
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.util.Constants
import com.bumptech.glide.Glide
import de.hdodenhof.circleimageview.CircleImageView

class UserManagementAdapter(
    private var users: List<User>,
    private val isModerator: Boolean,
    private val onFreeze: (User) -> Unit,
    private val onDeleteUser: (User) -> Unit,
    private val onBan: (User) -> Unit,
    private val onToggleModerator: (User) -> Unit,
    private val onLoginAsUser: (User) -> Unit,
    private val onToggleVerify: ((User) -> Unit)? = null,
    private val onToggleAppSupporter: ((User) -> Unit)? = null
) : RecyclerView.Adapter<UserManagementAdapter.UserViewHolder>() {

    inner class UserViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val avatar: CircleImageView = view.findViewById(R.id.ivAdminUserAvatar)
        val nickname: TextView = view.findViewById(R.id.tvAdminUserNickname)
        val username: TextView = view.findViewById(R.id.tvAdminUserUsername)
        val bloxys: TextView = view.findViewById(R.id.tvAdminUserBloxys)
        val badgesContainer: LinearLayout = view.findViewById(R.id.statusBadgesContainer)
        val btnLoginAsUser: ImageButton = view.findViewById(R.id.btnAdminLoginAsUser)
        val btnFreeze: ImageButton = view.findViewById(R.id.btnAdminFreeze)
        val btnMarkDeletion: ImageButton = view.findViewById(R.id.btnAdminMarkDeletion)
        val btnBan: ImageButton = view.findViewById(R.id.btnAdminBan)
        val btnModerator: ImageButton = view.findViewById(R.id.btnAdminModerator)
        val btnVerify: ImageButton = view.findViewById(R.id.btnAdminVerify)
        val btnAppSupporter: ImageButton = view.findViewById(R.id.btnAdminAppSupporter)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_admin_user, parent, false)
        return UserViewHolder(view)
    }

    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        val user = users[position]
        com.bloxenix.player.util.NicknameUtils.setFormattedNickname(holder.nickname, user.nickname, user.verified)
        holder.username.text = "@${user.username}"
        holder.bloxys.text = if (user.isBloxysUnlimited) "∞ Bloxys" else "${com.bloxenix.player.util.CurrencyUtils.formatBloxys(user.bloxys)} Bloxys"
        Glide.with(holder.itemView.context).load(user.avatarUrl).into(holder.avatar)

        holder.bloxys.setOnClickListener(null)
        if (!isModerator) {
            holder.bloxys.setOnClickListener { showEditBloxysDialog(holder.itemView.context, user) }
        }

        holder.badgesContainer.removeAllViews()
        if (user.isAdmin) addBadge(holder, "ADMIN", R.color.bloxenix_red)
        else if (user.isModerator) addBadge(holder, "MOD", R.color.bloxenix_blue)

        if (user.isAppSupporter) addBadgeWithIcon(holder, "App supporter", R.drawable.ic_app_supporter, R.color.gold_bloxys)
        if (user.isSubscribed) addIconBadge(holder, R.drawable.ic_subscription_x, R.color.badge_private)
        if (user.isFrozen) addIconBadge(holder, R.drawable.ic_lock, R.color.bloxenix_cyan)

        holder.btnLoginAsUser.setOnClickListener { onLoginAsUser(user) }
        holder.btnFreeze.setOnClickListener { onFreeze(user) }
        holder.btnBan.setOnClickListener { onBan(user) }

        if (isModerator) {
            holder.btnMarkDeletion.visibility = android.view.View.GONE
            holder.btnModerator.visibility = android.view.View.GONE
            holder.btnLoginAsUser.visibility = android.view.View.GONE
            holder.btnVerify.visibility = android.view.View.GONE
            holder.btnAppSupporter.visibility = android.view.View.GONE
        } else {
            holder.btnMarkDeletion.visibility = android.view.View.VISIBLE
            holder.btnModerator.visibility = android.view.View.VISIBLE
            holder.btnLoginAsUser.visibility = android.view.View.VISIBLE
            holder.btnVerify.visibility = android.view.View.VISIBLE
            holder.btnAppSupporter.visibility = android.view.View.VISIBLE
            holder.btnMarkDeletion.setOnClickListener { onDeleteUser(user) }
            holder.btnModerator.setOnClickListener { onToggleModerator(user) }
            holder.btnModerator.imageTintList = android.content.res.ColorStateList.valueOf(
                if (user.isModerator) holder.itemView.context.getColor(R.color.badge_public)
                else holder.itemView.context.getColor(R.color.text_secondary)
            )
            holder.btnVerify.setOnClickListener { onToggleVerify?.invoke(user) }
            holder.btnVerify.imageTintList = android.content.res.ColorStateList.valueOf(
                if (user.verified) com.bloxenix.player.util.ThemeManager.getCachedAccentColor(holder.itemView.context)
                else holder.itemView.context.getColor(R.color.text_secondary)
            )
            holder.btnAppSupporter.setOnClickListener { onToggleAppSupporter?.invoke(user) }
            holder.btnAppSupporter.imageTintList = android.content.res.ColorStateList.valueOf(
                if (user.isAppSupporter) holder.itemView.context.getColor(R.color.gold_bloxys)
                else holder.itemView.context.getColor(R.color.text_secondary)
            )
        }
    }

    private fun showEditBloxysDialog(context: android.content.Context, user: User) {
        val input = EditText(context).apply {
            setText(com.bloxenix.player.util.CurrencyUtils.formatBloxys(user.bloxys))
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setPadding(32, 24, 32, 24)
        }
        AppCustomDialog(
            context = context,
            title = "Edit Bloxys Balance",
            message = "Set Bloxys amount for ${user.nickname}:",
            positiveText = "Save",
            onPositive = {
                val newAmount = com.bloxenix.player.util.CurrencyUtils.parseBloxys(input.text.toString())
                FirebaseClient.updateRecord(
                    Constants.COLLECTION_USERS,
                    user.id,
                    mapOf("bloxys" to newAmount),
                    {
                        user.bloxys = newAmount
                        notifyDataSetChanged()
                    },
                    {}
                )
            }
        ).apply { customView = input }.show()
    }

    private fun addBadge(holder: UserViewHolder, text: String, colorRes: Int) {
        val tv = TextView(holder.itemView.context)
        tv.text = text
        val context = holder.itemView.context
        val badgeColor = if (colorRes == R.color.bloxenix_red) com.bloxenix.player.util.ThemeManager.getCachedAccentColor(context) else context.getColor(colorRes)
        tv.setTextColor(badgeColor)
        tv.setPadding(0, 0, 12, 0)
        holder.badgesContainer.addView(tv)
    }

    private fun addBadgeWithIcon(holder: UserViewHolder, text: String, iconRes: Int, colorRes: Int) {
        val context = holder.itemView.context
        val density = context.resources.displayMetrics.density

        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, 0, 12, 0)
        }

        val iv = android.widget.ImageView(context).apply {
            setImageResource(iconRes)
            imageTintList = android.content.res.ColorStateList.valueOf(context.getColor(colorRes))
            val iconSize = (14 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                marginEnd = (4 * density).toInt()
            }
        }

        val tv = TextView(context).apply {
            this.text = text
            setTextColor(context.getColor(colorRes))
            textSize = 12f
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        layout.addView(iv)
        layout.addView(tv)
        holder.badgesContainer.addView(layout)
    }

    private fun addIconBadge(holder: UserViewHolder, drawableRes: Int, colorRes: Int) {
        val context = holder.itemView.context
        val iv = android.widget.ImageView(context)
        iv.setImageResource(drawableRes)
        iv.imageTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#8E24AA"))
        val sizePx = (28 * context.resources.displayMetrics.density).toInt()
        val params = LinearLayout.LayoutParams(sizePx, sizePx)
        if (holder.badgesContainer.childCount > 0) {
            params.marginStart = (8 * context.resources.displayMetrics.density).toInt()
        }
        iv.layoutParams = params
        holder.badgesContainer.addView(iv)
    }

    override fun getItemCount(): Int = users.size

    fun submitList(newUsers: List<User>) {
        users = newUsers
        notifyDataSetChanged()
    }
}
