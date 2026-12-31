package com.bloxenix.player.ui.main

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.Game
import com.bloxenix.player.data.repository.GameRepository
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.currency.CurrencyActivity
import com.bloxenix.player.ui.gamedetails.GameDetailsActivity
import com.bloxenix.player.ui.main.adapter.GameAdapter
import com.bloxenix.player.ui.more.MoreActivity
import com.bloxenix.player.ui.notifications.NotificationsActivity
import com.bloxenix.player.ui.profile.ProfileActivity
import com.bloxenix.player.ui.search.SearchActivity
import com.bumptech.glide.Glide
import de.hdodenhof.circleimageview.CircleImageView

class MainActivity : BaseActivity() {

    private lateinit var tvCurrency: TextView
    private lateinit var ivPlayerAvatar: CircleImageView
    private lateinit var tvPlayerUsername: TextView
    private lateinit var tvPlayerNickname: TextView
    private lateinit var tvPlayerExp: TextView

    private lateinit var rvContinuePlaying: RecyclerView
    private var tvEmptyContinuePlaying: TextView? = null
    private lateinit var rvRecommended: RecyclerView
    private lateinit var rvAllGames: RecyclerView

    private lateinit var continuePlayingAdapter: GameAdapter
    private lateinit var recommendedAdapter: GameAdapter
    private lateinit var allGamesAdapter: GameAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        com.bloxenix.player.util.TelegramChannelHelper.checkAndShowOnLaunch(this)
        com.bloxenix.player.util.AppOnboardingHelper.checkAndShowOnboardingIfNeeded(this)

        bindViews()
        setupTopBarActions()
        setupRecyclerViews()
        loadPlayerCard()
        loadGames()

        checkAndShowDbConnectionStatus()
        handleDeepLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val gameId = com.bloxenix.player.util.DeepLinkUtils.extractGameId(intent)
        if (!gameId.isNullOrBlank()) {
            com.bloxenix.player.util.DeepLinkUtils.openGameDetails(this, gameId)
            intent?.data = null
            getIntent()?.data = null
        }
    }

    override fun onPause() {
        findViewById<com.bloxenix.player.ui.custom.DynamicDecorationView>(R.id.mainDecorationView)?.pauseAnimation()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        val hideAnimation = getSharedPreferences("bloxenix_theme_prefs", MODE_PRIVATE)
            .getBoolean("hide_main_animation", false)
        val decView = findViewById<com.bloxenix.player.ui.custom.DynamicDecorationView>(R.id.mainDecorationView)
        if (hideAnimation) {
            decView?.visibility = android.view.View.GONE
        } else {
            decView?.visibility = android.view.View.VISIBLE
            decView?.resumeAnimation()
        }

        checkAndShowDbConnectionStatus()
        com.bloxenix.player.util.AppOnboardingHelper.resumeMainWalkthrough(this)
    }

    private fun bindViews() {
        tvCurrency = findViewById(R.id.tvCurrencyCount)
        ivPlayerAvatar = findViewById(R.id.ivPlayerAvatar)
        tvPlayerUsername = findViewById(R.id.tvPlayerUsername)
        tvPlayerNickname = findViewById(R.id.tvPlayerNickname)
        tvPlayerExp = findViewById(R.id.tvPlayerExp)

        rvContinuePlaying = findViewById(R.id.rvContinuePlaying)
        tvEmptyContinuePlaying = findViewById(R.id.tvEmptyContinuePlaying)
        rvRecommended = findViewById(R.id.rvRecommended)
        rvAllGames = findViewById(R.id.rvAllGames)
    }

    private fun setupTopBarActions() {
        findViewById<ImageButton>(R.id.btnSearch).setOnClickListener {
            startActivity(Intent(this, SearchActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnNotifications).setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnMore).setOnClickListener {
            startActivity(Intent(this, MoreActivity::class.java))
        }

        tvCurrency.setOnClickListener {
            startActivity(Intent(this, CurrencyActivity::class.java))
        }

        setupBottomNavBar()
    }

    private fun setupBottomNavBar() {
        val haptic: (android.view.View) -> Unit = { view ->
            try {
                view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            } catch (_: Throwable) {}
        }

        findViewById<ImageButton>(R.id.btnNavHome)?.setOnClickListener {
            haptic(it)
        }
        findViewById<ImageButton>(R.id.btnNavShop)?.setOnClickListener {
            haptic(it)
            startActivity(Intent(this, com.bloxenix.player.ui.shop.ShopActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnNavStudio)?.setOnClickListener {
            haptic(it)
            startActivity(Intent(this, com.bloxenix.player.ui.studio.StudioHomeActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnNavChat)?.setOnClickListener {
            haptic(it)
            startActivity(Intent(this, com.bloxenix.player.ui.messages.MessagesActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnNavProfile)?.setOnClickListener {
            haptic(it)
            startActivity(Intent(this, ProfileActivity::class.java))
        }
    }

    private fun setupRecyclerViews() {
        continuePlayingAdapter = buildAdapter()
        recommendedAdapter = buildAdapter()
        allGamesAdapter = buildAdapter()

        rvContinuePlaying.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvContinuePlaying.adapter = continuePlayingAdapter

        rvRecommended.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvRecommended.adapter = recommendedAdapter

        val spanCount = if (resources.configuration.smallestScreenWidthDp >= 600) 3 else 2
        rvAllGames.layoutManager = GridLayoutManager(this, spanCount)
        rvAllGames.adapter = allGamesAdapter
        rvAllGames.isNestedScrollingEnabled = false
    }

    private fun buildAdapter(): GameAdapter {
        return GameAdapter(
            games = emptyList(),
            onGameClick = { game -> openGameDetails(game) },
            onFavorite = { game -> toggleFavoriteGame(game) },
            onReport = { game -> reportGame(game) },
            onDontRecommend = { game -> dontRecommendGame(game) },
            onDownloadGame = { game -> downloadGame(game) }
        )
    }

    private fun dontRecommendGame(game: Game) {
        val prefs = getSharedPreferences("bloxenix_prefs", android.content.Context.MODE_PRIVATE)
        val hidden = prefs.getStringSet("not_recommended_game_ids", emptySet())?.toMutableSet() ?: mutableSetOf()
        hidden.add(game.id)
        prefs.edit().putStringSet("not_recommended_game_ids", hidden).apply()
        loadGames()
    }

    private fun downloadGame(game: Game) {
        com.bloxenix.player.data.local.DownloadedGamesManager.addDownloadedGame(this, game)
        android.widget.Toast.makeText(this, "Game '${game.name}' saved for offline play", android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun toggleFavoriteGame(game: Game) {
        val uid = SessionManager.currentUserId() ?: return
        SessionManager.getCurrentUserProfile { user ->
            if (user == null) return@getCurrentUserProfile
            val favorites = user.likedGameIds.toMutableList()
            val isFav = favorites.contains(game.id)
            if (isFav) {
                favorites.remove(game.id)
            } else {
                favorites.add(game.id)
            }
            com.bloxenix.player.data.firebase.FirebaseClient.updateRecord(
                com.bloxenix.player.util.Constants.COLLECTION_USERS,
                uid,
                mapOf("likedGameIds" to favorites),
                {
                    SessionManager.clearCache()
                    val msg = if (isFav) "Removed '${game.name}' from Favorites" else "Added '${game.name}' to Favorites!"
                    android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
                },
                { err ->
                    android.widget.Toast.makeText(this, "Failed to update favorites: $err", android.widget.Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    private fun dislikeGame(game: Game) {
        com.bloxenix.player.data.firebase.FirebaseClient.updateRecord(
            com.bloxenix.player.util.Constants.COLLECTION_WORLDS,
            game.id,
            mapOf("dislikes" to game.dislikes + 1),
            {
                android.widget.Toast.makeText(this, "Feedback recorded for '${game.name}'", android.widget.Toast.LENGTH_SHORT).show()
            },
            {
                android.widget.Toast.makeText(this, "Feedback recorded", android.widget.Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun reportGame(game: Game) {
        val intent = Intent(this, com.bloxenix.player.ui.report.ReportPlayerActivity::class.java).apply {
            putExtra("extra_reported_target_id", game.id)
            putExtra("extra_report_target_name", game.name)
        }
        startActivity(intent)
    }

    private fun openGameDetails(game: Game) {
        val uid = SessionManager.currentUserId() ?: ""
        if (uid.isNotBlank()) {
            GameRepository.addToRecentlyPlayed(uid, game.id)
        }
        com.bloxenix.player.data.local.LocalOfflineStore.saveRecentGameId(this, game.id)

        val intent = Intent(this, GameDetailsActivity::class.java)
        intent.putExtra(com.bloxenix.player.util.Constants.EXTRA_GAME_ID, game.id)
        startActivity(intent)
    }

    private fun loadPlayerCard() {
        SessionManager.getCurrentUserProfile(forceRefresh = true) { user ->
            if (user == null) return@getCurrentUserProfile

            com.bloxenix.player.util.ThemeManager.applyToActivity(this)

            tvPlayerUsername.text = "@${user.username}"
            com.bloxenix.player.util.NicknameUtils.setFormattedNickname(tvPlayerNickname, user.nickname, user.verified)
            tvPlayerExp.text = getString(R.string.exp_combined_format, user.expIntoLevel(), user.level())

            tvCurrency.text = if (user.isBloxysUnlimited) "∞" else com.bloxenix.player.util.CurrencyUtils.formatBloxys(user.bloxys)

            checkBirthdayGift(user)

            val badgesContainer = findViewById<android.widget.LinearLayout>(R.id.playerBadgesContainer)
            badgesContainer.removeAllViews()
            if (user.isAdmin) {
                addBadge(badgesContainer, "ADMIN", R.color.bloxenix_red)
            }
            if (user.isModerator) {
                addBadge(badgesContainer, "MOD", R.color.bloxenix_blue)
            }
            if (user.isAppSupporter) {
                addBadgeWithIcon(badgesContainer, "App supporter", R.drawable.ic_app_supporter, R.color.gold_bloxys)
            }
            if (user.isSubscribed) {
                addIconBadge(badgesContainer, R.drawable.ic_subscription_x, R.color.badge_private)
            }

            val gl3d = findViewById<android.opengl.GLSurfaceView>(R.id.glPlayerAvatar3D)
            if (!user.avatarUrl.isNullOrBlank()) {
                gl3d?.visibility = android.view.View.GONE
                ivPlayerAvatar.visibility = android.view.View.VISIBLE
                Glide.with(this)
                    .load(user.avatarUrl)
                    .placeholder(R.drawable.ic_tab_profile)
                    .error(R.drawable.ic_tab_profile)
                    .into(ivPlayerAvatar)
            } else if (gl3d != null) {
                ivPlayerAvatar.visibility = android.view.View.GONE
                gl3d.visibility = android.view.View.VISIBLE
                try {
                    val existingRenderer = gl3d.getTag(R.id.glPlayerAvatar3D) as? com.bloxenix.player.engine.AvatarGLRenderer
                    if (existingRenderer != null) {
                        if (!user.avatarColorHex.isNullOrBlank()) existingRenderer.avatarColorHex = user.avatarColorHex
                        if (!user.skinColorHex.isNullOrBlank()) existingRenderer.skinColorHex = user.skinColorHex
                        gl3d.requestRender()
                    } else {
                        gl3d.setEGLContextClientVersion(3)
                        val renderer = com.bloxenix.player.engine.AvatarGLRenderer()
                        if (!user.avatarColorHex.isNullOrBlank()) renderer.avatarColorHex = user.avatarColorHex
                        if (!user.skinColorHex.isNullOrBlank()) renderer.skinColorHex = user.skinColorHex
                        gl3d.setRenderer(renderer)
                        gl3d.renderMode = android.opengl.GLSurfaceView.RENDERMODE_CONTINUOUSLY
                        renderer.attachTouchRotation(gl3d)
                        gl3d.setTag(R.id.glPlayerAvatar3D, renderer)
                    }
                } catch (_: Throwable) {
                    gl3d.visibility = android.view.View.GONE
                    ivPlayerAvatar.visibility = android.view.View.VISIBLE
                    Glide.with(this)
                        .load(R.drawable.ic_tab_profile)
                        .into(ivPlayerAvatar)
                }
            } else {
                ivPlayerAvatar.visibility = android.view.View.VISIBLE
                Glide.with(this)
                    .load(if (user.avatarUrl.isNullOrBlank()) R.drawable.ic_tab_profile else user.avatarUrl)
                    .placeholder(R.drawable.ic_tab_profile)
                    .error(R.drawable.ic_tab_profile)
                    .into(ivPlayerAvatar)
            }

            findViewById<android.view.View>(R.id.playerCard).setOnClickListener {
                startActivity(Intent(this, ProfileActivity::class.java))
            }

            tvPlayerExp.setOnClickListener {
                startActivity(Intent(this, com.bloxenix.player.ui.exp.ExpActivity::class.java))
            }
        }
    }

    private fun checkBirthdayGift(user: com.bloxenix.player.data.model.User) {
        val accountAgeDays = (System.currentTimeMillis() - user.createdAt) / 86400000L
        if (accountAgeDays < 180) return

        val calNow = java.util.Calendar.getInstance()
        val currentYear = calNow.get(java.util.Calendar.YEAR)
        val currentMonth = calNow.get(java.util.Calendar.MONTH)
        val currentDay = calNow.get(java.util.Calendar.DAY_OF_MONTH)

        val calBirth = java.util.Calendar.getInstance().apply {
            timeInMillis = user.birthDate
        }

        if (calBirth.get(java.util.Calendar.MONTH) == currentMonth &&
            calBirth.get(java.util.Calendar.DAY_OF_MONTH) == currentDay
        ) {
            val prefs = getSharedPreferences("bloxenix_birthday_prefs", MODE_PRIVATE)
            val lastClaimedYear = prefs.getInt("claimed_year_${user.id}", 0)
            if (lastClaimedYear != currentYear) {
                prefs.edit().putInt("claimed_year_${user.id}", currentYear).apply()

                val uid = user.id
                val sixMonthsMillis = 180L * 24L * 60L * 60L * 1000L
                val newSubEndDate = System.currentTimeMillis() + sixMonthsMillis

                com.bloxenix.player.data.firebase.FirebaseClient.updateRecord(
                    com.bloxenix.player.util.Constants.COLLECTION_USERS,
                    uid,
                    mapOf(
                        "isSubscribed" to true,
                        "subscriptionEndDate" to newSubEndDate,
                        "bloxys" to user.bloxys + 1000000
                    ),
                    {}, {}
                )

                com.bloxenix.player.ui.custom.AppCustomDialog(
                    context = this,
                    title = "Happy Birthday, ${user.nickname}!",
                    message = "Bloxenix celebrates with you! As a special birthday gift for your 180+ days of loyalty, you have received 6 Months of Free Premium Subscription + 1,000,000 Bloxys!",
                    positiveText = "Claim Birthday Gift",
                    onPositive = { SessionManager.clearCache() }
                ).show()
            }
        }
    }

    private fun loadGames() {
        val prefs = getSharedPreferences("bloxenix_prefs", android.content.Context.MODE_PRIVATE)
        val hiddenIds = prefs.getStringSet("not_recommended_game_ids", emptySet()) ?: emptySet()

        GameRepository.getAllGames(
            onSuccess = { games -> allGamesAdapter.submitList(games) },
            onError = { }
        )
        GameRepository.getRecommended(
            onSuccess = { games ->
                val filtered = games.filter { it.id !in hiddenIds }
                recommendedAdapter.submitList(filtered)
            },
            onError = { }
        )
        SessionManager.getCurrentUserProfile { user ->
            val remoteRecent = user?.recentGameIds ?: emptyList()
            val localRecent = com.bloxenix.player.data.local.LocalOfflineStore.getRecentGameIds(this)
            val combinedRecent = (remoteRecent + localRecent).distinct()

            GameRepository.getContinuePlaying(
                combinedRecent,
                onSuccess = { games ->
                    if (games.isNotEmpty()) {
                        continuePlayingAdapter.submitList(games)
                        rvContinuePlaying.visibility = android.view.View.VISIBLE
                        tvEmptyContinuePlaying?.visibility = android.view.View.GONE
                    } else {
                        continuePlayingAdapter.submitList(emptyList())
                        rvContinuePlaying.visibility = android.view.View.GONE
                        tvEmptyContinuePlaying?.visibility = android.view.View.VISIBLE
                    }
                },
                onError = {
                    continuePlayingAdapter.submitList(emptyList())
                    rvContinuePlaying.visibility = android.view.View.GONE
                    tvEmptyContinuePlaying?.visibility = android.view.View.VISIBLE
                }
            )
        }
    }

    private fun addBadge(container: android.widget.LinearLayout, text: String, colorRes: Int) {
        val tv = TextView(this)
        tv.text = text
        tv.setTextColor(Color.WHITE)
        tv.textSize = 10f
        val dp6 = (6 * resources.displayMetrics.density).toInt()
        val dp2 = (2 * resources.displayMetrics.density).toInt()
        tv.setPadding(dp6, dp2, dp6, dp2)
        tv.background = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.bg_currency_pill)
        val badgeColor = if (colorRes == R.color.bloxenix_red) com.bloxenix.player.util.ThemeManager.getCachedAccentColor(this) else getColor(colorRes)
        tv.backgroundTintList = android.content.res.ColorStateList.valueOf(badgeColor)
        val params = android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        if (container.childCount > 0) {
            params.marginStart = (6 * resources.displayMetrics.density).toInt()
        }
        tv.layoutParams = params
        container.addView(tv)
    }

    private fun addIconBadge(container: android.widget.LinearLayout, iconRes: Int, colorRes: Int) {
        val iv = android.widget.ImageView(this)
        iv.setImageResource(iconRes)
        iv.imageTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#8E24AA"))
        val sizePx = (16 * resources.displayMetrics.density).toInt()
        val params = android.widget.LinearLayout.LayoutParams(sizePx, sizePx).apply {
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        if (container.childCount > 0) {
            params.marginStart = (6 * resources.displayMetrics.density).toInt()
        }
        iv.layoutParams = params
        container.addView(iv)
    }

    private fun addBadgeWithIcon(container: android.widget.LinearLayout, text: String, iconRes: Int, colorRes: Int) {
        val layout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            background = androidx.appcompat.content.res.AppCompatResources.getDrawable(this@MainActivity, R.drawable.bg_currency_pill)
            backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(colorRes))
            val dp6 = (6 * resources.displayMetrics.density).toInt()
            val dp2 = (2 * resources.displayMetrics.density).toInt()
            setPadding(dp6, dp2, dp6, dp2)
        }

        val iv = android.widget.ImageView(this).apply {
            setImageResource(iconRes)
            imageTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            val iconSize = (12 * resources.displayMetrics.density).toInt()
            layoutParams = android.widget.LinearLayout.LayoutParams(iconSize, iconSize).apply {
                marginEnd = (4 * resources.displayMetrics.density).toInt()
            }
        }

        val tv = TextView(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 10f
        }

        layout.addView(iv)
        layout.addView(tv)

        val params = android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = android.view.Gravity.CENTER_VERTICAL
            if (container.childCount > 0) {
                marginStart = (6 * resources.displayMetrics.density).toInt()
            }
        }
        layout.layoutParams = params
        container.addView(layout)
    }

    private var dbBottomSheetDialog: com.google.android.material.bottomsheet.BottomSheetDialog? = null

    private fun checkAndShowDbConnectionStatus() {
        com.bloxenix.player.data.DatabaseManager.loadSystemConfig(this) {
            com.bloxenix.player.data.DatabaseManager.checkDatabaseConnection(this) { isConnected ->
                if (isConnected) {
                    try {
                        dbBottomSheetDialog?.dismiss()
                    } catch (_: Throwable) {}
                    dbBottomSheetDialog = null
                    com.bloxenix.player.data.DatabaseManager.syncLocalDataToDatabase(this)
                } else {
                    showNoDbConnectionBottomSheet()
                }
            }
        }
    }

    private fun showNoDbConnectionBottomSheet() {
        if (isFinishing || isDestroyed) return
        if (dbBottomSheetDialog?.isShowing == true) return

        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.layout_no_db_connection_bottom_sheet, null)

        view.findViewById<android.widget.Button>(R.id.btnSaveDataLocally)?.setOnClickListener {
            dialog.dismiss()
            android.widget.Toast.makeText(this, "Data changes will be saved locally", android.widget.Toast.LENGTH_SHORT).show()
        }

        view.findViewById<android.widget.Button>(R.id.btnRetryDbConnection)?.setOnClickListener {
            dialog.dismiss()
            checkAndShowDbConnectionStatus()
        }

        dialog.setContentView(view)
        dialog.show()
        dbBottomSheetDialog = dialog
    }
}
