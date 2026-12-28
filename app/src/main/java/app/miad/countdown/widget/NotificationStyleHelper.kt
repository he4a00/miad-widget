package app.miad.countdown.widget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.res.ResourcesCompat
import app.miad.countdown.R

/**
 * Centralized high-priority heads-up notification channel manager & IBM Plex Sans Arabic
 * custom notification renderer with crisp large icon and bold status icon.
 */
object NotificationStyleHelper {

    const val CHANNEL_COMPANION = "miad_companion_briefs_v2"
    const val CHANNEL_WEATHER = "miad_weather_alerts_v2"
    const val CHANNEL_MILESTONES = "miad_milestones_v2"

    private const val LEGACY_CHANNEL_COMPANION = "miad_companion_briefs"
    private const val LEGACY_CHANNEL_WEATHER = "miad_weather_alerts"
    private const val LEGACY_CHANNEL_MILESTONES = "miad_milestones"

    private var tfRegular: Typeface? = null
    private var tfSemiBold: Typeface? = null
    private var cachedLargeIcon: Bitmap? = null

    private fun ensureFonts(context: Context) {
        if (tfRegular != null) return
        tfRegular = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular) ?: Typeface.DEFAULT
        tfSemiBold = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_semibold) ?: tfRegular
    }

    fun ensureAllHighPriorityChannels(context: Context, isArabic: Boolean) {
        ensureHighPriorityChannel(
            context = context,
            channelId = CHANNEL_COMPANION,
            legacyChannelId = LEGACY_CHANNEL_COMPANION,
            name = if (isArabic) "ميعاد · الأذكار والآيات والمواقيت" else "Miad · Adhkar, Ayahs & Prayer",
            description = if (isArabic) "إشعارات منبثقة لآية اليوم والأذكار ومواقيت الصلاة والورد" else "Heads-up alerts for Daily Ayah, Adhkar, Prayer & Quran Wird"
        )
        ensureHighPriorityChannel(
            context = context,
            channelId = CHANNEL_WEATHER,
            legacyChannelId = LEGACY_CHANNEL_WEATHER,
            name = if (isArabic) "ميعاد · تنبيهات الطقس" else "Miad · Weather Alerts",
            description = if (isArabic) "ملخص الطقس الصباحي وتنبيهات تغيّر الجو" else "Morning weather brief and smart weather shift alerts"
        )
        ensureHighPriorityChannel(
            context = context,
            channelId = CHANNEL_MILESTONES,
            legacyChannelId = LEGACY_CHANNEL_MILESTONES,
            name = if (isArabic) "ميعاد · تنبيهات العدّاد" else "Miad · Countdown Milestones",
            description = if (isArabic) "تنبيهات اقتراب ووصول مواعيدك" else "Countdown milestone and arrival alerts"
        )
    }

    fun ensureHighPriorityChannel(
        context: Context,
        channelId: String,
        legacyChannelId: String?,
        name: String,
        description: String
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!legacyChannelId.isNullOrBlank()) {
            runCatching { manager.deleteNotificationChannel(legacyChannelId) }
        }
        if (manager.getNotificationChannel(channelId) == null) {
            val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val channel = NotificationChannel(
                channelId,
                name,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                this.description = description
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 140L, 80L, 140L)
                enableLights(true)
                lightColor = Color.parseColor("#E8C680")
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
                setSound(defaultSound, audioAttrs)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun applyIbmPlexStyle(
        context: Context,
        builder: NotificationCompat.Builder,
        title: String,
        body: String,
        isArabic: Boolean
    ): NotificationCompat.Builder {
        ensureFonts(context)
        val compactBmp = renderNotificationBitmap(context, title, body, isArabic, maxBodyLines = 2)
        val expandedBmp = renderNotificationBitmap(context, title, body, isArabic, maxBodyLines = 7)

        val compactViews = RemoteViews(context.packageName, R.layout.notification_miad_custom).apply {
            setImageViewBitmap(R.id.notif_ibm_plex_bitmap, compactBmp)
        }
        val expandedViews = RemoteViews(context.packageName, R.layout.notification_miad_custom).apply {
            setImageViewBitmap(R.id.notif_ibm_plex_bitmap, expandedBmp)
        }

        val largeIcon = getNotificationLargeIcon(context)

        return builder
            .setSmallIcon(R.drawable.ic_stat_miad)
            .setColor(Color.parseColor("#E8C680"))
            .apply { if (largeIcon != null) setLargeIcon(largeIcon) }
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(compactViews)
            .setCustomBigContentView(expandedViews)
            .setCustomHeadsUpContentView(compactViews)
    }

    private fun getNotificationLargeIcon(context: Context): Bitmap? {
        cachedLargeIcon?.let { if (!it.isRecycled) return it }
        return runCatching {
            val d = context.resources.displayMetrics.density.coerceIn(1.5f, 4f)
            val sizePx = (52f * d).toInt().coerceIn(96, 192)
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.ic_launcher_art) ?: return null
            val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val rect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
            val radius = sizePx * 0.26f
            val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            // Slight zoom into the calligraphy emblem so it reads boldly at notification size
            val inset = (raw.width * 0.06f).toInt()
            val srcRect = Rect(inset, inset, raw.width - inset, raw.height - inset)
            canvas.drawBitmap(raw, srcRect, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            // Subtle gold rim
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.2f * d
                color = Color.parseColor("#55E8C680")
            }
            val halfStroke = rimPaint.strokeWidth / 2f
            canvas.drawRoundRect(
                RectF(halfStroke, halfStroke, sizePx - halfStroke, sizePx - halfStroke),
                radius,
                radius,
                rimPaint
            )
            cachedLargeIcon = out
            out
        }.getOrNull()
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
        // Match Android DecoratedCustomViewStyle content column (~242dp) so the bitmap is not downscaled
        val widthPx = (242f * d).toInt().coerceAtLeast(440)

        val nightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isDark = nightMode == Configuration.UI_MODE_NIGHT_YES
        val titleColor = if (isDark) Color.parseColor("#FAF6EE") else Color.parseColor("#0F172A")
        val bodyColor = if (isDark) Color.parseColor("#E2E8F0") else Color.parseColor("#334155")

        val align = if (isArabic) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold ?: Typeface.DEFAULT_BOLD
            textSize = 20f * d
            color = titleColor
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfRegular ?: Typeface.DEFAULT
            textSize = 17.5f * d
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
            .setLineSpacing(3.5f * d, 1.0f)
            .setMaxLines(maxBodyLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val gap = (5f * d).toInt()
        val padV = (4f * d).toInt()
        val totalH = (padV * 2 + titleLayout.height + gap + bodyLayout.height).coerceAtLeast((50f * d).toInt())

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
