package app.miad.countdown.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.res.ResourcesCompat
import app.miad.countdown.R

/**
 * Renders notification titles and bodies in crisp IBM Plex Sans Arabic via DecoratedCustomViewStyle,
 * guaranteeing IBM Plex Sans typography across Samsung One UI and all Android OEMs.
 */
object NotificationStyleHelper {

    private var tfRegular: Typeface? = null
    private var tfSemiBold: Typeface? = null

    private fun ensureFonts(context: Context) {
        if (tfRegular != null) return
        tfRegular = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT
        tfSemiBold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_semibold) ?: tfRegular
    }

    fun applyIbmPlexStyle(
        context: Context,
        builder: NotificationCompat.Builder,
        title: String,
        body: String,
        isArabic: Boolean
    ): NotificationCompat.Builder {
        ensureFonts(context)
        val compactBmp = renderNotificationBitmap(context, title, body, isArabic, maxBodyLines = 1)
        val expandedBmp = renderNotificationBitmap(context, title, body, isArabic, maxBodyLines = 6)

        val compactViews = RemoteViews(context.packageName, R.layout.notification_miad_custom).apply {
            setImageViewBitmap(R.id.notif_ibm_plex_bitmap, compactBmp)
        }
        val expandedViews = RemoteViews(context.packageName, R.layout.notification_miad_custom).apply {
            setImageViewBitmap(R.id.notif_ibm_plex_bitmap, expandedBmp)
        }

        return builder
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(compactViews)
            .setCustomBigContentView(expandedViews)
    }

    private fun renderNotificationBitmap(
        context: Context,
        title: String,
        body: String,
        isArabic: Boolean,
        maxBodyLines: Int
    ): Bitmap {
        val dm = context.resources.displayMetrics
        val d = dm.density.coerceIn(1.5f, 4f)
        val widthPx = (310f * d).toInt().coerceAtLeast(520)

        val nightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isDark = nightMode == Configuration.UI_MODE_NIGHT_YES
        val titleColor = if (isDark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
        val bodyColor = if (isDark) Color.parseColor("#CBD5E1") else Color.parseColor("#334155")

        val align = if (isArabic) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold ?: Typeface.DEFAULT_BOLD
            textSize = 14.5f * d
            color = titleColor
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfRegular ?: Typeface.DEFAULT
            textSize = 13f * d
            color = bodyColor
        }

        val titleLayout = StaticLayout.Builder
            .obtain(title, 0, title.length, titlePaint, widthPx)
            .setAlignment(align)
            .setMaxLines(1)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val bodyLayout = StaticLayout.Builder
            .obtain(body, 0, body.length, bodyPaint, widthPx)
            .setAlignment(align)
            .setLineSpacing(2f * d, 1.0f)
            .setMaxLines(maxBodyLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val gap = (3f * d).toInt()
        val padV = (2f * d).toInt()
        val totalH = (padV * 2 + titleLayout.height + gap + bodyLayout.height).coerceAtLeast((36f * d).toInt())

        val bmp = Bitmap.createBitmap(widthPx, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.save()
        canvas.translate(0f, padV.toFloat())
        titleLayout.draw(canvas)
        canvas.translate(0f, (titleLayout.height + gap).toFloat())
        bodyLayout.draw(canvas)
        canvas.restore()
        return bmp
    }
}
