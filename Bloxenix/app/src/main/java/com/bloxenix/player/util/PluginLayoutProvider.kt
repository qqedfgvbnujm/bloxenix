package com.bloxenix.player.util

import android.content.Context
import org.xmlpull.v1.XmlPullParser

object PluginLayoutProvider {

    fun getOriginalLayoutXml(context: Context, fileName: String): String {
        val cleanName = fileName.replace(".xml", "").trim()
        val resName = when (cleanName) {
            "auth_screen" -> "activity_auth"
            "main_screen" -> "activity_main"
            "profile_screen" -> "activity_profile"
            "shop_screen" -> "activity_shop"
            "gameplay_screen" -> "activity_gameplay"
            "editor_screen" -> "activity_editor"
            "friends_screen" -> "activity_friends"
            "messages_screen" -> "activity_messages"
            "studio_screen" -> "activity_studio_home"
            "settings_screen" -> "activity_settings"
            "currency_screen" -> "activity_currency"
            "notifications_screen" -> "activity_notifications"
            "search_screen" -> "activity_search"
            "subscription_screen" -> "activity_subscription"
            "ai_assistant_screen" -> "activity_ai_assistant"
            "lucky_wheel_screen" -> "activity_lucky_wheel"
            "streak_screen" -> "activity_streak"
            "giveaways_screen" -> "activity_giveaways"
            "promos_screen" -> "activity_promos"
            "achievements_screen" -> "activity_achievements"
            "more_screen" -> "activity_more"
            "pause_menu" -> "activity_pause_menu"
            "error_screen" -> "activity_error_screen"
            "game_settings" -> "activity_game_settings"
            "active_servers" -> "activity_active_servers"
            "game_details" -> "activity_game_details"
            else -> cleanName
        }

        // Try decompiling layout resource directly
        val resId = context.resources.getIdentifier(resName, "layout", context.packageName)
        if (resId != 0) {
            val decompiled = decompileLayoutXml(context, resId)
            if (decompiled.isNotBlank()) {
                return decompiled
            }
        }

        // Fallback exact XML layout mappings for standard screens
        return getStandardXmlTemplate(resName)
    }

    private fun decompileLayoutXml(context: Context, resId: Int): String {
        return try {
            val parser = context.resources.getLayout(resId)
            val sb = StringBuilder()
            sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
            var eventType = parser.eventType
            var depth = 0
            val indentStr = "    "
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val indent = indentStr.repeat(depth)
                        val tagName = parser.name
                        sb.append(indent).append("<").append(tagName)
                        val attrCount = parser.attributeCount
                        if (attrCount > 0) {
                            for (i in 0 until attrCount) {
                                val name = parser.getAttributeName(i)
                                var valStr = parser.getAttributeValue(i)
                                if (!name.isNullOrEmpty() && !valStr.isNullOrEmpty()) {
                                    if (valStr.startsWith("@")) {
                                        val resIdVal = valStr.substring(1).toIntOrNull()
                                        if (resIdVal != null) {
                                            try {
                                                val entryName = context.resources.getResourceEntryName(resIdVal)
                                                val typeName = context.resources.getResourceTypeName(resIdVal)
                                                valStr = "@$typeName/$entryName"
                                            } catch (_: Throwable) {}
                                        }
                                    }
                                    sb.append("\n").append(indent).append("    ")
                                      .append("android:").append(name).append("=\"").append(valStr).append("\"")
                                }
                            }
                        }
                        sb.append(">\n")
                        depth++
                    }
                    XmlPullParser.TEXT -> {
                        val text = parser.text?.trim()
                        if (!text.isNullOrEmpty()) {
                            val indent = indentStr.repeat(depth)
                            sb.append(indent).append(text).append("\n")
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        depth = (depth - 1).coerceAtLeast(0)
                        val indent = indentStr.repeat(depth)
                        sb.append(indent).append("</").append(parser.name).append(">\n")
                    }
                }
                eventType = parser.next()
            }
            val result = sb.toString()
            if (result.contains("<")) result else ""
        } catch (_: Throwable) {
            ""
        }
    }

    private fun getStandardXmlTemplate(resName: String): String {
        return when (resName) {
            "activity_lucky_wheel" -> """<?xml version="1.0" encoding="utf-8"?>
<androidx.constraintlayout.widget.ConstraintLayout
    xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="@color/background_primary"
    android:fitsSystemWindows="true">

    <LinearLayout
        android:id="@+id/topBarWheel"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="horizontal"
        android:gravity="center_vertical"
        android:padding="14dp"
        app:layout_constraintTop_toTopOf="parent">

        <ImageView
            android:layout_width="26dp"
            android:layout_height="26dp"
            android:layout_marginEnd="10dp"
            android:src="@drawable/ic_lucky_wheel"
            app:tint="@color/text_primary" />

        <TextView
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:text="Lucky Wheels"
            android:textColor="@color/text_primary"
            android:textSize="18sp"
            android:textStyle="bold" />

        <ImageButton
            android:id="@+id/btnCloseWheel"
            android:layout_width="36dp"
            android:layout_height="36dp"
            android:background="@android:color/transparent"
            android:src="@android:drawable/ic_menu_close_clear_cancel"
            app:tint="@color/text_primary" />
    </LinearLayout>

    <ScrollView
        android:layout_width="match_parent"
        android:layout_height="0dp"
        app:layout_constraintTop_toBottomOf="@id/topBarWheel"
        app:layout_constraintBottom_toBottomOf="parent">

        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:orientation="vertical"
            android:gravity="center_horizontal"
            android:padding="16dp">

            <TextView
                android:id="@+id/tvSpinPasses"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:text="Spin Passes: 10"
                android:textColor="@color/text_primary"
                android:textSize="18sp"
                android:textStyle="bold"
                android:layout_marginBottom="16dp" />

            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:orientation="horizontal"
                android:gravity="center"
                android:weightSum="2"
                android:layout_marginBottom="24dp">

                <LinearLayout
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:layout_weight="1"
                    android:orientation="vertical"
                    android:gravity="center"
                    android:padding="4dp">

                    <TextView
                        android:text="Wheel 1"
                        android:textColor="@color/text_primary"
                        android:textSize="14sp"
                        android:textStyle="bold"
                        android:layout_marginBottom="6dp"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"/>

                    <TextView
                        android:id="@+id/spinnerPrizeOption1"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:layout_marginBottom="8dp"
                        android:textSize="12sp" />

                    <com.bloxenix.player.ui.exp.ExpWheelView
                        android:id="@+id/luckyWheelView1"
                        android:layout_width="160dp"
                        android:layout_height="160dp"
                        android:layout_marginBottom="12dp" />

                    <Button
                        android:id="@+id/btnSpinLuckyWheel1"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:text="Spin (1x)" />

                    <com.google.android.material.switchmaterial.SwitchMaterial
                        android:id="@+id/switchAutoSpin1"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:layout_marginTop="4dp"
                        android:text="Auto spin"
                        android:textColor="@color/text_primary"
                        android:textSize="12sp" />
                </LinearLayout>

                <LinearLayout
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:layout_weight="1"
                    android:orientation="vertical"
                    android:gravity="center"
                    android:padding="4dp">

                    <TextView
                        android:text="Wheel 2 (Lvl 50)"
                        android:textColor="@color/text_primary"
                        android:textSize="14sp"
                        android:textStyle="bold"
                        android:layout_marginBottom="6dp"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"/>

                    <TextView
                        android:id="@+id/spinnerPrizeOption2"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:layout_marginBottom="8dp"
                        android:textSize="12sp" />

                    <com.bloxenix.player.ui.exp.ExpWheelView
                        android:id="@+id/luckyWheelView2"
                        android:layout_width="160dp"
                        android:layout_height="160dp"
                        android:layout_marginBottom="12dp" />

                    <Button
                        android:id="@+id/btnSpinLuckyWheel2"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:text="Spin (2x)" />

                    <com.google.android.material.switchmaterial.SwitchMaterial
                        android:id="@+id/switchAutoSpin2"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:layout_marginTop="4dp"
                        android:text="Auto spin"
                        android:textColor="@color/text_primary"
                        android:textSize="12sp" />

                    <TextView
                        android:id="@+id/tvLockWheel2"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:gravity="center"
                        android:textColor="@color/error_red"
                        android:textSize="12sp"
                        android:textStyle="bold"
                        android:visibility="gone"
                        android:text="Unlock new wheel on level 50" />
                </LinearLayout>
            </LinearLayout>

            <LinearLayout
                android:layout_width="220dp"
                android:layout_height="wrap_content"
                android:orientation="vertical"
                android:gravity="center"
                android:layout_marginBottom="24dp">

                <TextView
                    android:text="Wheel 3 (Lvl 150)"
                    android:textColor="@color/text_primary"
                    android:textSize="14sp"
                    android:textStyle="bold"
                    android:layout_marginBottom="6dp"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"/>

                <TextView
                    android:id="@+id/spinnerPrizeOption3"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:layout_marginBottom="8dp"
                    android:textSize="12sp" />

                <com.bloxenix.player.ui.exp.ExpWheelView
                    android:id="@+id/luckyWheelView3"
                    android:layout_width="160dp"
                    android:layout_height="160dp"
                    android:layout_marginBottom="12dp" />

                <Button
                    android:id="@+id/btnSpinLuckyWheel3"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:text="Spin (3x)" />

                <com.google.android.material.switchmaterial.SwitchMaterial
                    android:id="@+id/switchAutoSpin3"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:layout_marginTop="4dp"
                    android:text="Auto spin"
                    android:textColor="@color/text_primary"
                    android:textSize="12sp" />

                <TextView
                    android:id="@+id/tvLockWheel3"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:gravity="center"
                    android:textColor="@color/error_red"
                    android:textSize="12sp"
                    android:textStyle="bold"
                    android:visibility="gone"
                    android:text="Unlock new wheel on level 150" />
            </LinearLayout>

        </LinearLayout>
    </ScrollView>

</androidx.constraintlayout.widget.ConstraintLayout>"""

            "activity_auth" -> """<?xml version="1.0" encoding="utf-8"?>
<androidx.constraintlayout.widget.ConstraintLayout
    xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="@color/background_primary">

    <LinearLayout
        android:id="@+id/topBar"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="horizontal"
        android:gravity="center"
        android:padding="16dp"
        app:layout_constraintTop_toTopOf="parent">

        <ImageView
            android:id="@+id/ivBrandIcon"
            android:layout_width="28dp"
            android:layout_height="28dp"
            android:src="@mipmap/ic_launcher" />

        <TextView
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:layout_marginStart="8dp"
            android:text="Bloxenix Auth"
            android:textColor="@color/text_primary"
            android:textSize="18sp"
            android:textStyle="bold" />
    </LinearLayout>

    <ScrollView
        android:layout_width="match_parent"
        android:layout_height="0dp"
        app:layout_constraintTop_toBottomOf="@id/topBar"
        app:layout_constraintBottom_toBottomOf="parent">

        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:orientation="vertical"
            android:padding="24dp">

            <EditText
                android:id="@+id/etAuthUsername"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:hint="Username or Email"
                android:textColor="@color/text_primary" />

            <EditText
                android:id="@+id/etAuthPassword"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:hint="Password"
                android:inputType="textPassword"
                android:textColor="@color/text_primary" />

            <Button
                android:id="@+id/btnAuthSubmit"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:text="Log In / Sign Up" />
        </LinearLayout>
    </ScrollView>

</androidx.constraintlayout.widget.ConstraintLayout>"""

            else -> """<?xml version="1.0" encoding="utf-8"?>
<LinearLayout
    xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical"
    android:padding="16dp"
    android:background="@color/background_primary">

    <TextView
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:text="Standard Layout: $resName"
        android:textColor="@color/text_primary"
        android:textSize="18sp"
        android:textStyle="bold" />

</LinearLayout>"""
        }
    }
}
