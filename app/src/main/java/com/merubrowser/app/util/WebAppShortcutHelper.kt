package com.merubrowser.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.merubrowser.app.MainActivity
import com.merubrowser.app.model.InstalledWebApp

object WebAppShortcutHelper {

    const val ACTION_LAUNCH_WEB_APP = "com.merubrowser.app.action.LAUNCH_WEB_APP"
    const val EXTRA_WEB_APP_ID = "com.merubrowser.app.extra.WEB_APP_ID"

    enum class PinOutcome {
        REQUESTED,
        UNSUPPORTED_LAUNCHER,
        FAILED
    }

    fun pinWebAppShortcut(context: Context, app: InstalledWebApp): PinOutcome {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return PinOutcome.UNSUPPORTED_LAUNCHER
        }
        return runCatching {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_LAUNCH_WEB_APP
                putExtra(EXTRA_WEB_APP_ID, app.id)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val iconBitmap = renderWebAppIconBitmap(app)
            val shortLabel = app.name.trim().ifBlank { app.host }.take(24)
            val longLabel = if (app.isClone && app.cloneLabel.isNotBlank()) {
                "${app.name} (${app.cloneLabel})".take(48)
            } else {
                app.name.take(48)
            }
            val shortcut = ShortcutInfoCompat.Builder(context, "meru_webapp_${app.id}")
                .setShortLabel(shortLabel)
                .setLongLabel(longLabel)
                .setIcon(IconCompat.createWithBitmap(iconBitmap))
                .setIntent(launchIntent)
                .build()

            val requested = ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
            if (requested) PinOutcome.REQUESTED else PinOutcome.FAILED
        }.getOrDefault(PinOutcome.FAILED)
    }

    private fun renderWebAppIconBitmap(app: InstalledWebApp): Bitmap {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Obsidian charcoal base surface with clean hairline ring
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF14171D.toInt()
            style = Paint.Style.FILL
        }
        val radius = 44f
        val rect = RectF(6f, 6f, size - 6f, size - 6f)
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        val accentColor = (app.themeColorHex ?: app.accentHex).toInt()
        val tintedWash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (accentColor and 0x00FFFFFF) or 0x26000000
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(rect, radius, radius, tintedWash)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (accentColor and 0x00FFFFFF) or 0x80000000.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        // Bold crisp monogram centered
        val letter = app.name.trim().firstOrNull()?.uppercaseChar()?.toString()
            ?: app.host.firstOrNull()?.uppercaseChar()?.toString()
            ?: "W"
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF4F6F9.toInt()
            textSize = 84f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val textY = size / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(letter, size / 2f, textY, textPaint)

        // Subtle container/clone badge in bottom-right corner
        if (app.isIsolatedContainer) {
            val badgeCenterX = size - 42f
            val badgeCenterY = size - 42f
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFE4E7EC.toInt()
                style = Paint.Style.FILL
            }
            canvas.drawCircle(badgeCenterX, badgeCenterY, 24f, badgeBg)

            val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF101318.toInt()
                textSize = 24f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val badgeLabel = app.cloneLabel.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "C"
            val badgeY = badgeCenterY - (badgeText.descent() + badgeText.ascent()) / 2f
            canvas.drawText(badgeLabel, badgeCenterX, badgeY, badgeText)
        }

        return bitmap
    }
}
