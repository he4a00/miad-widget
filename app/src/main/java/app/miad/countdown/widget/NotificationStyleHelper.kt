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
        val compactBmp = renderNotificationBitmap(context, title, body, isArabic, maxBodyLines = 1)
        val expandedBmp = renderNotificationBitmap(context, title, body, isArabic, maxBodyLines = 6)

        val compactViews = RemoteViews(context.packageName, R.layout.notification_miad_custom).apply {
            setImageViewBitmap(R.id.notif_ibm_plex_bitmap, compactBmp)
        }
        val expandedViews = RemoteViews(context.packageName, R.layout.notification_miad_custom).apply {
            setImageViewBitmap(R.id.notif_ibm_plex_bitmap, expandedBmp)
        }

        return builder
            .setSmallIcon(R.drawable.ic_stat_miad)
            .setColor(Color.parseColor("#E8C680"))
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

    private fun renderNotificationBitmap(
        context: Context,
        title: String,
        body: String,
        isArabic: Boolean,
        maxBodyLines: Int
    ): Bitmap {
        val dm = context.resources.displayMetrics
        val d = dm.density.coerceIn(1.5f, 4f)
        // Match real One UI / Android DecoratedCustomViewStyle content column (~300dp)
        // so neither collapsed nor expanded notifications get stretched or shrunk by ImageView scaling.
        val screenWidthDp = dm.widthPixels / d
        val targetWidthDp = (screenWidthDp - 96f).coerceIn(280f, 320f)
        val widthPx = (targetWidthDp * d).toInt().coerceAtLeast(520)

        val nightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isDark = nightMode == Configuration.UI_MODE_NIGHT_YES
        val titleColor = if (isDark) Color.parseColor("#FAF6EE") else Color.parseColor("#0F172A")
        val bodyColor = if (isDark) Color.parseColor("#E2E8F0") else Color.parseColor("#334155")

        val align = if (isArabic) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
        val safeTitle = if (isArabic) "\u200F$title" else title
        // For compact 1-line preview, flatten newlines to a clean separator so the preview never shrinks
        val preparedBody = if (maxBodyLines == 1) {
            body.replace("\n", " · ").replace(Regex("\\s+"), " ").trim()
        } else {
            body
        }
        val safeBody = if (isArabic) preparedBody.split("\n").joinToString("\n") { "\u200F$it" } else preparedBody

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfSemiBold ?: Typeface.DEFAULT_BOLD
            textSize = 15.0f * d
            color = titleColor
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tfRegular ?: Typeface.DEFAULT
            textSize = 13.4f * d
            color = bodyColor
        }

        val titleLayout = StaticLayout.Builder
            .obtain(safeTitle, 0, safeTitle.length, titlePaint, widthPx)
            .setAlignment(align)
            .setMaxLines(1)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val bodyLayout = StaticLayout.Builder
            .obtain(safeBody, 0, safeBody.length, bodyPaint, widthPx)
            .setAlignment(align)
            .setLineSpacing(2.2f * d, 1.0f)
            .setMaxLines(maxBodyLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val gap = (3f * d).toInt()
        val padTop = (4f * d).toInt()
        val padBottom = (4f * d).toInt()
        val totalH = (padTop + titleLayout.height + gap + bodyLayout.height + padBottom).coerceAtLeast((40f * d).toInt())

        val bmp = Bitmap.createBitmap(widthPx, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.save()
        canvas.translate(0f, padTop.toFloat())
        titleLayout.draw(canvas)
        canvas.translate(0f, (titleLayout.height + gap).toFloat())
        bodyLayout.draw(canvas)
        canvas.restore()
        return bmp
    }
}
