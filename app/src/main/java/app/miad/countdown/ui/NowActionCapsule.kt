package app.miad.countdown.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.CountdownEvent
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.NumeralStyle
import app.miad.countdown.data.PrayerEngine
import app.miad.countdown.data.PrayerLogStatus
import app.miad.countdown.data.PrayerName
import app.miad.countdown.data.PrayerRepository
import app.miad.countdown.data.QuranRepository
import app.miad.countdown.data.WeatherCondition
import app.miad.countdown.data.WeatherRepository
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class NowActionKind {
    PRAYER_WINDOW,
    RAINFALL_DUA,
    FRIDAY_KAHF,
    DAILY_WIRD,
    ARRIVING_EVENT
}

data class NowAction(
    val id: String,
    val kind: NowActionKind,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val ctaAr: String,
    val ctaEn: String,
    val prayerName: PrayerName? = null,
    val eventId: String? = null,
    val isLiveIqama: Boolean = false
) {
    fun title(isArabic: Boolean): String = if (isArabic) titleAr else titleEn
    fun subtitle(isArabic: Boolean): String = if (isArabic) subtitleAr else subtitleEn
    fun cta(isArabic: Boolean): String = if (isArabic) ctaAr else ctaEn
}

/**
 * Lightweight local dismissal store for the Smart Contextual "Now" Action Capsule.
 * Keyed by `actionId + yyyy-MM-dd` so dismissing a capsule quietly hides only that
 * specific window/card until the next prayer window or the following day.
 */
object NowActionDismissalStore {
    private const val PREFS_NAME = "miad_now_capsule_prefs"
    private const val KEY_DISMISSED_PREFIX = "dismissed_"
    private const val RITUAL_PREFS_NAME = "miad_daily_ritual_prefs"
    private const val KEY_KAHF_DONE_DAY = "surah_kahf_done_day"

    private fun dateKey(nowMillis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))

    private fun dismissalKey(actionId: String, nowMillis: Long): String =
        "$KEY_DISMISSED_PREFIX${actionId}_${dateKey(nowMillis)}"

    fun isDismissed(context: Context, actionId: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(dismissalKey(actionId, nowMillis), false)
    }

    fun dismiss(context: Context, actionId: String, nowMillis: Long = System.currentTimeMillis()) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = dateKey(nowMillis)
        val editor = prefs.edit()
        // Opportunistically prune stale dismissal entries from earlier days
        prefs.all.keys
            .filter { it.startsWith(KEY_DISMISSED_PREFIX) && !it.endsWith("_$today") }
            .forEach { editor.remove(it) }
        editor.putBoolean(dismissalKey(actionId, nowMillis), true).apply()
    }

    fun isKahfMarkedReadToday(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val ritualPrefs = context.applicationContext.getSharedPreferences(RITUAL_PREFS_NAME, Context.MODE_PRIVATE)
        return ritualPrefs.getString(KEY_KAHF_DONE_DAY, null) == dateKey(nowMillis)
    }

    fun markKahfReadToday(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val ritualPrefs = context.applicationContext.getSharedPreferences(RITUAL_PREFS_NAME, Context.MODE_PRIVATE)
        ritualPrefs.edit().putString(KEY_KAHF_DONE_DAY, dateKey(nowMillis)).apply()
    }
}

/**
 * Standard Open-Meteo WMO rain/drizzle/shower/thunderstorm codes corresponding to
 * [WeatherCondition.RAIN] and [WeatherCondition.STORM].
 */
internal val RAIN_WMO_CODES: Set<Int> = setOf(
    51, 53, 55, 56, 57,
    61, 63, 65, 66, 67,
    80, 81, 82,
    95, 96, 99
)

internal fun isRainfallWmoCode(code: Int): Boolean = code in RAIN_WMO_CODES

private fun isRainfallCondition(condition: WeatherCondition): Boolean =
    condition == WeatherCondition.RAIN || condition == WeatherCondition.STORM

private const val MINUTE_MILLIS = 60_000L
private const val HOUR_MILLIS = 3_600_000L
private const val TWENTY_FOUR_HOURS_MILLIS = 24L * HOUR_MILLIS
private const val WEATHER_RAIN_FRESHNESS_MILLIS = 3L * HOUR_MILLIS

/**
 * 100% local priority rule engine for the Home "Now" Action Capsule.
 * Evaluates only genuinely time-sensitive actions in strict priority order and returns `null`
 * when the user is all caught up so the capsule hides completely:
 *
 * 1. Live Post-Adhan Iqama Countdown / Open Prayer Window (unlogged)
 * 2. Live Rainfall Blessed Moment (cached weather in WMO rain/storm codes)
 * 3. Friday Surah Al-Kahf (Friday daytime 06:00–17:30, not yet read/dismissed)
 * 4. Unfinished Daily Quran Wird (remaining pages today > 0 and Wird not yet marked complete)
 * 5. Arriving Countdown Event (active event occurring within the next 24 hours)
 */
fun resolveNowAction(
    context: Context,
    events: List<CountdownEvent>,
    nowMillis: Long = System.currentTimeMillis(),
    numeralStyle: NumeralStyle? = null
): NowAction? {
    val appCtx = context.applicationContext
    val style = numeralStyle ?: runCatching {
        MiadPreferences.getInstance(appCtx).readConfig().numeralStyle
    }.getOrDefault(NumeralStyle.ARABIC_INDIC)

    // Priority 1: Live Post-Adhan Iqama Countdown / Open Prayer Window
    runCatching<NowAction?> {
        val prayerRepo = PrayerRepository.getInstance(appCtx)
        val prayerConfig = prayerRepo.readConfig()
        val schedule = PrayerEngine.computeForContext(
            context = appCtx,
            nowMillis = nowMillis,
            configOverride = prayerConfig
        )
        val statuses = prayerRepo.readPrayerStatuses(0)

        // 1a. Active Post-Adhan Iqama window (emerald live countdown with 1-tap ✓ صليت)
        val activeIqama = PrayerEngine.resolveActiveIqama(appCtx, schedule, nowMillis)
        if (activeIqama != null) {
            val iqamaPrayer = activeIqama.prayerName
            val iqamaActionId = "prayer_${iqamaPrayer?.name ?: activeIqama.prayerId}"
            val iqamaStatus = iqamaPrayer?.let { statuses[it] } ?: PrayerLogStatus.UNLOGGED
            if (iqamaStatus == PrayerLogStatus.UNLOGGED &&
                !NowActionDismissalStore.isDismissed(appCtx, iqamaActionId, nowMillis)
            ) {
                val iqamaCountdown = PrayerEngine.formatIqamaCountdown(activeIqama.remainingMillis, style)
                return@runCatching NowAction(
                    id = iqamaActionId,
                    kind = NowActionKind.PRAYER_WINDOW,
                    titleAr = "إقامة صلاة ${activeIqama.prayerNameAr} خلال $iqamaCountdown",
                    titleEn = "${activeIqama.prayerNameEn} Iqama in $iqamaCountdown",
                    subtitleAr = "دخل وقت الصلاة الآن · اضغط عند إتمامها",
                    subtitleEn = "Adhan passed · Tap when prayed",
                    ctaAr = "✓ صليت",
                    ctaEn = "✓ Prayed",
                    prayerName = iqamaPrayer,
                    isLiveIqama = true
                )
            }
        }

        val currentEntry = schedule.entries.lastOrNull { it.epochMillis <= nowMillis }
            ?: return@runCatching null
        if (!currentEntry.name.isObligatory) return@runCatching null

        val status = statuses[currentEntry.name] ?: PrayerLogStatus.UNLOGGED
        val actionId = "prayer_${currentEntry.name.name}"
        if (status != PrayerLogStatus.UNLOGGED || NowActionDismissalStore.isDismissed(appCtx, actionId, nowMillis)) {
            return@runCatching null
        }

        val minutesSinceAdhan = ((nowMillis - currentEntry.epochMillis) / MINUTE_MILLIS).coerceAtLeast(0L)
        val minutesToNext = ((schedule.nextPrayer.epochMillis - nowMillis) / MINUTE_MILLIS).coerceAtLeast(0L)
        val isRightAfterAdhan = minutesSinceAdhan in 0L..20L
        val isWindowClosingSoon = minutesToNext in 1L..45L
        if (!isRightAfterAdhan && !isWindowClosingSoon) return@runCatching null

        val prayerAr = currentEntry.name.labelAr
        val prayerEn = currentEntry.name.labelEn
        val nextAr = schedule.nextPrayer.name.labelAr
        val nextEn = schedule.nextPrayer.name.labelEn

        val (subAr, subEn) = if (isWindowClosingSoon) {
            val remStr = CountdownCalculator.applyNumeralStyle(minutesToNext.toString(), style)
            "باقي $remStr د على $nextAr" to "${remStr}m left until $nextEn"
        } else if (minutesSinceAdhan == 0L) {
            "دخل وقت $prayerAr الآن" to "$prayerEn time just began"
        } else {
            val elapsedStr = CountdownCalculator.applyNumeralStyle(minutesSinceAdhan.toString(), style)
            "دخل الوقت منذ $elapsedStr د" to "${elapsedStr}m since $prayerEn Adhan"
        }

        NowAction(
            id = actionId,
            kind = NowActionKind.PRAYER_WINDOW,
            titleAr = "سجّل صلاة $prayerAr",
            titleEn = "Log $prayerEn Prayer",
            subtitleAr = subAr,
            subtitleEn = subEn,
            ctaAr = "✓ صليت",
            ctaEn = "✓ Prayed",
            prayerName = currentEntry.name
        )
    }.getOrNull()?.let { return it }

    // Priority 2: Live Rainfall Blessed Moment (WMO 51-57, 61-67, 80-82, 95-99 -> RAIN / STORM)
    runCatching<NowAction?> {
        val actionId = "rain_live"
        if (NowActionDismissalStore.isDismissed(appCtx, actionId, nowMillis)) return@runCatching null
        val cachedWeather = WeatherRepository.getInstance(appCtx).readCachedWeather() ?: return@runCatching null
        val isFresh = cachedWeather.updatedAtMillis <= 0L ||
            (nowMillis - cachedWeather.updatedAtMillis) in 0L..WEATHER_RAIN_FRESHNESS_MILLIS
        if (!isFresh || !isRainfallCondition(cachedWeather.condition)) return@runCatching null

        NowAction(
            id = actionId,
            kind = NowActionKind.RAINFALL_DUA,
            titleAr = "وقت نزول المطر · ساعة إجابة",
            titleEn = "Rainfall · Blessed Hour of Du'a",
            subtitleAr = "اللَّهُمَّ صَيِّباً نَافِعاً · اغتنم الدعاء الآن",
            subtitleEn = "O Allah, make it beneficial rain",
            ctaAr = "خزنة الدعاء",
            ctaEn = "Du'a Vault"
        )
    }.getOrNull()?.let { return it }

    // Priority 3: Friday Surah Al-Kahf (Friday 06:00–17:30 if not marked read/dismissed today)
    runCatching<NowAction?> {
        val actionId = "friday_kahf"
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isFriday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
        val minutesOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val isJumuahDaytime = minutesOfDay in (6 * 60)..(17 * 60 + 30)
        if (
            !isFriday ||
            !isJumuahDaytime ||
            NowActionDismissalStore.isKahfMarkedReadToday(appCtx, nowMillis) ||
            NowActionDismissalStore.isDismissed(appCtx, actionId, nowMillis)
        ) {
            return@runCatching null
        }

        NowAction(
            id = actionId,
            kind = NowActionKind.FRIDAY_KAHF,
            titleAr = "سورة الكهف · نور ما بين الجمعتين",
            titleEn = "Surah Al-Kahf · Friday Light",
            subtitleAr = "سنّة يوم الجمعة قبل غروب الشمس",
            subtitleEn = "Friday Sunnah before sunset",
            ctaAr = "اقرأ الكهف",
            ctaEn = "Read Al-Kahf"
        )
    }.getOrNull()?.let { return it }

    // Priority 4: Unfinished Daily Quran Wird
    runCatching<NowAction?> {
        val actionId = "daily_wird"
        if (NowActionDismissalStore.isDismissed(appCtx, actionId, nowMillis)) return@runCatching null
        val quranRepo = QuranRepository.getInstance(appCtx)
        if (quranRepo.isWirdCompletedToday()) return@runCatching null

        val goal = quranRepo.readConfig().dailyPagesGoal.coerceAtLeast(1)
        val readToday = quranRepo.readPagesReadToday().coerceAtLeast(0)
        val remaining = (goal - readToday).coerceAtLeast(1)
        val remStr = CountdownCalculator.applyNumeralStyle(remaining.toString(), style)
        val goalStr = CountdownCalculator.applyNumeralStyle(goal.toString(), style)
        val subAr = when (remaining) {
            1 -> "صفحة واحدة متبقية اليوم"
            2 -> "صفحتان متبقيتان اليوم"
            in 3..10 -> "متبقي $remStr صفحات اليوم"
            else -> "متبقي $remStr صفحة اليوم"
        }
        val subEn = if (remaining == 1) {
            "1 page remaining today"
        } else {
            "$remStr of $goalStr pages left today"
        }

        NowAction(
            id = actionId,
            kind = NowActionKind.DAILY_WIRD,
            titleAr = "وردك اليومي بانتظارك",
            titleEn = "Your Daily Wird Awaits",
            subtitleAr = subAr,
            subtitleEn = subEn,
            ctaAr = "أكمل الورد",
            ctaEn = "Continue"
        )
    }.getOrNull()?.let { return it }

    // Priority 5: Arriving Countdown Event (within next 24 hours)
    runCatching<NowAction?> {
        val arriving = events
            .filter { evt ->
                val delta = evt.targetEpochMillis - nowMillis
                delta in 1L..TWENTY_FOUR_HOURS_MILLIS
            }
            .sortedBy { it.targetEpochMillis }
            .firstOrNull { evt ->
                !NowActionDismissalStore.isDismissed(appCtx, "event_${evt.id}", nowMillis)
            } ?: return@runCatching null

        val delta = (arriving.targetEpochMillis - nowMillis).coerceAtLeast(0L)
        val hrs = delta / HOUR_MILLIS
        val mins = (delta % HOUR_MILLIS) / MINUTE_MILLIS
        val hrsStr = CountdownCalculator.applyNumeralStyle(hrs.toString(), style)
        val minsStr = CountdownCalculator.applyNumeralStyle(mins.coerceAtLeast(1L).toString(), style)
        val subAr = when {
            hrs >= 1L && mins > 0L -> "باقي $hrsStr س و$minsStr د"
            hrs >= 1L -> "باقي $hrsStr ساعات"
            else -> "باقي $minsStr د على الموعد"
        }
        val subEn = when {
            hrs >= 1L && mins > 0L -> "In ${hrsStr}h ${minsStr}m"
            hrs >= 1L -> "In ${hrsStr}h"
            else -> "In ${minsStr}m"
        }
        val cleanTitle = CountdownCalculator.applyNumeralStyle(arriving.title, style)
        val iconPrefix = if (arriving.icon.isNotBlank()) "${arriving.icon} " else ""

        NowAction(
            id = "event_${arriving.id}",
            kind = NowActionKind.ARRIVING_EVENT,
            titleAr = "يقترب: $iconPrefix$cleanTitle",
            titleEn = "Arriving: $iconPrefix$cleanTitle",
            subtitleAr = subAr,
            subtitleEn = subEn,
            ctaAr = "التفاصيل",
            ctaEn = "Details",
            eventId = arriving.id
        )
    }.getOrNull()?.let { return it }

    return null
}

/**
 * Quiet obsidian-gold frosted Smart Contextual "Now" Action Capsule (~56dp tall).
 * Displays at most one genuinely time-sensitive action with a subtle accent dot,
 * crisp IBM Plex Sans Arabic title + subtitle, 1-tap gold pill CTA, and quiet dismiss `×`.
 */
@Composable
fun NowActionCapsule(
    action: NowAction,
    isArabic: Boolean,
    isLight: Boolean,
    accent: Color,
    primaryText: Color,
    secondaryText: Color,
    onPrimaryCta: () -> Unit,
    onCardClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emeraldAccent = Color(0xFF34D399)
    val goldAccent = if (isLight) accent else Color(0xFFE0C07A)
    val activeCtaAccent = if (action.isLiveIqama) emeraldAccent else goldAccent
    val dotColor = when (action.kind) {
        NowActionKind.PRAYER_WINDOW -> emeraldAccent
        NowActionKind.RAINFALL_DUA -> Color(0xFF7DD3FC)
        NowActionKind.FRIDAY_KAHF -> goldAccent
        NowActionKind.DAILY_WIRD -> goldAccent
        NowActionKind.ARRIVING_EVENT -> accent
    }
    val ctaTextColor = when {
        action.isLiveIqama && !isLight -> Color(0xFFD1FAE5)
        action.isLiveIqama && isLight -> Color(0xFF064E3B)
        isLight -> Color(0xFF3D2700)
        else -> Color(0xFFFDF6E3)
    }

    MiadGlassCard(
        isLight = isLight,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp),
        cornerRadius = 18.dp,
        accentBorder = activeCtaAccent.copy(alpha = if (isLight) 0.45f else 0.56f),
        contentPaddingHorizontal = 12.dp,
        contentPaddingVertical = 9.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Tappable leading area (accent dot + title/subtitle)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .miadPressable(scaleDown = 0.985f) { onCardClick() }
                    .padding(vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    modifier = Modifier.size(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(dotColor.copy(alpha = 0.22f))
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = action.title(isArabic),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            lineHeight = 17.sp
                        ),
                        color = if (action.isLiveIqama && !isLight) Color(0xFFA7F3D0) else primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = action.subtitle(isArabic),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        ),
                        color = secondaryText.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 1-Tap Gold / Emerald Pill CTA
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                activeCtaAccent.copy(alpha = if (isLight) 0.28f else 0.26f),
                                (if (action.isLiveIqama) emeraldAccent else accent).copy(alpha = if (isLight) 0.18f else 0.16f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = activeCtaAccent.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(100.dp)
                    )
                    .miadPressable(
                        scaleDown = 0.94f,
                        hapticType = HapticFeedbackType.LongPress
                    ) { onPrimaryCta() }
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = action.cta(isArabic),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    ),
                    color = ctaTextColor,
                    maxLines = 1
                )
            }

            // Subtle Dismiss ×
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(
                        if (isLight) Color.Black.copy(alpha = 0.05f)
                        else Color.White.copy(alpha = 0.06f)
                    )
                    .miadPressable(scaleDown = 0.88f) { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = if (isArabic) "إخفاء" else "Dismiss",
                    tint = secondaryText.copy(alpha = 0.72f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}
