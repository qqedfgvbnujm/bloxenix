package com.bloxenix.player.ui.gameplay

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.View
import androidx.core.content.FileProvider
import com.bloxenix.player.R
import com.bloxenix.player.data.model.CustomWatermarkConfig
import com.bloxenix.player.util.HapticUtils
import com.bloxenix.player.util.WatermarkManager
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PhotoModeManager {

    fun captureViewBitmap(view: View): Bitmap {
        val bitmap = Bitmap.createBitmap(
            view.width.coerceAtLeast(1),
            view.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        view.draw(canvas)
        return bitmap
    }

    fun captureWindowBitmap(context: Context, view: View, onCaptured: (Bitmap) -> Unit) {
        val activity = context as? Activity
        if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val window = activity.window
            val decorView = window.decorView
            val width = decorView.width.coerceAtLeast(1)
            val height = decorView.height.coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val location = IntArray(2)
            decorView.getLocationInWindow(location)
            val rect = Rect(location[0], location[1], location[0] + width, location[1] + height)

            try {
                PixelCopy.request(window, rect, bitmap, { result ->
                    if (result == PixelCopy.SUCCESS) {
                        onCaptured(bitmap)
                    } else {
                        onCaptured(captureViewBitmap(view))
                    }
                }, Handler(Looper.getMainLooper()))
                return
            } catch (_: Throwable) {}
        }
        onCaptured(captureViewBitmap(view))
    }

    fun applyWatermark(context: Context, src: Bitmap, gameTitle: String, gameId: String = ""): Bitmap {
        val mutableBitmap = src.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutableBitmap)
        val width = canvas.width.toFloat()
        val height = canvas.height.toFloat()

        val customConfig = if (gameId.isNotBlank()) WatermarkManager.getCustomWatermark(context, gameId) else null

        if (customConfig != null && (customConfig.showGameIcon || customConfig.textItems.isNotEmpty())) {
            applyCustomWatermark(context, canvas, width, height, customConfig)
        } else {
            applyDefaultWatermark(context, canvas, width, height, gameTitle)
        }

        return mutableBitmap
    }

    private fun applyDefaultWatermark(context: Context, canvas: Canvas, width: Float, height: Float, gameTitle: String) {
        // Bottom gradient bar
        val gradientHeight = 130f
        val paintGrad = Paint().apply {
            shader = LinearGradient(
                0f, height - gradientHeight, 0f, height,
                Color.TRANSPARENT, Color.parseColor("#CC000000"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, height - gradientHeight, width, height, paintGrad)

        // Watermark text at bottom - 1.5x larger text size
        val paintText = Paint().apply {
            color = Color.WHITE
            textSize = 54f // 36f * 1.5 = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
            setShadowLayer(4f, 2f, 2f, Color.BLACK)
        }

        val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date())
        val titleText = if (gameTitle.isNotBlank()) "Bloxenix • $gameTitle" else "Bloxenix Player"

        canvas.drawText(titleText, 40f, height - 48f, paintText)

        val paintDate = Paint().apply {
            color = Color.LTGRAY
            textSize = 36f // 24f * 1.5 = 36f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }
        val dateWidth = paintDate.measureText(dateStr)
        canvas.drawText(dateStr, width - dateWidth - 40f, height - 48f, paintDate)

        // Top-Right App Icon + Blo<x>enix text
        val iconSize = (height * 0.09f).coerceIn(48f, 96f)
        val margin = 32f

        val iconBitmap = try {
            BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher_red)
                ?: BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
        } catch (_: Exception) { null }

        val iconLeft = width - margin - iconSize
        val iconTop = margin

        if (iconBitmap != null) {
            val iconRect = RectF(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)
            canvas.drawBitmap(iconBitmap, null, iconRect, null)
        }

        // Text "Bloxenix" with red 'x'
        val logoTextSize = (height * 0.05f * 1.5f).coerceIn(36f, 72f)
        val paintWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = logoTextSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(6f, 2f, 2f, Color.BLACK)
        }
        val paintRed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF1744")
            textSize = logoTextSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(6f, 2f, 2f, Color.BLACK)
        }

        val wBlo = paintWhite.measureText("Blo")
        val wX = paintRed.measureText("x")
        val wEnix = paintWhite.measureText("enix")
        val totalTextWidth = wBlo + wX + wEnix

        val fontMetrics = paintWhite.fontMetrics
        val textY = iconTop + iconSize / 2f - (fontMetrics.ascent + fontMetrics.descent) / 2f
        var startX = iconLeft - totalTextWidth - 20f

        canvas.drawText("Blo", startX, textY, paintWhite)
        startX += wBlo
        canvas.drawText("x", startX, textY, paintRed)
        startX += wX
        canvas.drawText("enix", startX, textY, paintWhite)
    }

    private fun applyCustomWatermark(
        context: Context,
        canvas: Canvas,
        width: Float,
        height: Float,
        config: CustomWatermarkConfig
    ) {
        // Draw custom game icon if enabled
        if (config.showGameIcon) {
            val iconSize = (height * 0.12f).coerceIn(56f, 120f)
            val iconLeft = width * config.gameIconXPercent - iconSize / 2f
            val iconTop = height * config.gameIconYPercent - iconSize / 2f
            val iconBitmap = try {
                BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
            } catch (_: Exception) { null }
            if (iconBitmap != null) {
                val iconRect = RectF(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)
                canvas.drawBitmap(iconBitmap, null, iconRect, null)
            }
        }

        // Draw custom text items (up to 3)
        for (item in config.textItems.take(3)) {
            val textToDraw = item.text.ifBlank { "Click to edit this text" }
            val baseSize = (height * 0.045f) * item.scale.coerceIn(0.5f, 1.75f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = baseSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(6f, 2f, 2f, Color.BLACK)
            }
            val textX = width * item.xPercent
            val textY = height * item.yPercent
            canvas.drawText(textToDraw, textX, textY, paint)
        }
    }

    fun saveAndSharePhoto(context: Context, view: View, gameTitle: String, gameId: String = "", onComplete: (Uri?) -> Unit) {
        HapticUtils.vibrate(view)
        captureWindowBitmap(context, view) { rawBitmap ->
            val watermarkedBitmap = applyWatermark(context, rawBitmap, gameTitle, gameId)

            kotlin.concurrent.thread {
                var uri: Uri? = null
                try {
                    val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    val filename = "Bloxenix_$timeStamp.png"

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val resolver = context.contentResolver
                        val contentValues = ContentValues().apply {
                            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Bloxenix")
                        }
                        val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                        if (imageUri != null) {
                            resolver.openOutputStream(imageUri)?.use { out ->
                                watermarkedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }
                            uri = imageUri
                        }
                    } else {
                        val imagesDir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Bloxenix")
                        if (!imagesDir.exists()) imagesDir.mkdirs()
                        val imageFile = File(imagesDir, filename)
                        FileOutputStream(imageFile).use { out ->
                            watermarkedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                        uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
                    }
                } catch (_: Exception) {
                }

                val mainHandler = Handler(Looper.getMainLooper())
                mainHandler.post {
                    onComplete(uri)
                    if (uri != null) {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_TEXT, "Look at my adventure in Bloxenix!")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Photo"))
                    }
                }
            }
        }
    }
}
