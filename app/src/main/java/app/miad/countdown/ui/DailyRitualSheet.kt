package app.miad.countdown.ui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miad.countdown.data.AdhkarPeriod
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.NumeralStyle
import app.miad.countdown.data.PrayerEngine
import app.miad.countdown.data.PrayerLogStatus
import app.miad.countdown.data.PrayerName
import app.miad.countdown.data.PrayerRepository
import app.miad.countdown.data.QuranRepository
import app.miad.countdown.data.StructuredAdhkarRepository
import app.miad.countdown.data.WeatherAdvisor
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.widget.MiadTodayGlanceWidgetProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.SimpleTimeZone
import java.util.TimeZone

private const val RITUAL_PREFS_NAME = "miad_daily_ritual_prefs"
private const val KEY_MULK_DAY = "surah_mulk_done_day"

private val RitualEmerald = Color(0xFF34D399)
private val RitualAmber = Color(0xFFF5C86B)

/**
 * Serene Obsidian + Gold Guided Morning & Night Rituals dialog (`روتين الصباح والمساء`).
 * Auto-defaults to Morning (04:00–11:59) or Night (otherwise), with an animated progress ring,
 * live interactive check-offs, 1-tap sanctuary jumps, and a completion celebration banner.
 */
@Composable
fun DailyRitualDialog(
    config: MiadConfig,
    accent: Color = MiadStudioGold,
    todayIntention: String,
    onEditIntention: () -> Unit,
    onOpenMorningAdhkar: () -> Unit,
    onOpenSleepAdhkar: () -> Unit,
    onOpenWird: () -> Unit,
    onOpenSurahMulk: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isArabic = config.isArabic
    val goldAccent = MiadStudioGold

    val prayerRepo = remember { PrayerRepository.getInstance(context) }
    val adhkarRepo = remember { StructuredAdhkarRepository.getInstance(context) }
    val quranRepo = remember { QuranRepository.getInstance(context) }
    val weatherRepo = remember { WeatherRepository.getInstance(context) }
    val ritualPrefs = remember {
        context.applicationContext.getSharedPreferences(RITUAL_PREFS_NAME, Context.MODE_PRIVATE)
    }

    val nowMillis = remember { System.currentTimeMillis() }
    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis)) }
    val currentHour = remember { Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY) }

    // 0 = Morning (4 AM - 11:59 AM), 1 = Night (otherwise)
    var selectedTab by remember { mutableIntStateOf(if (currentHour in 4..11) 0 else 1) }
    var stateVersion by remember { mutableIntStateOf(0) }

    // Live prayer check-in state
    val prayerStatuses = remember(stateVersion) { prayerRepo.readPrayerStatuses(0) }
    val fajrStatus = prayerStatuses[PrayerName.FAJR] ?: PrayerLogStatus.UNLOGGED
    val ishaStatus = prayerStatuses[PrayerName.ISHA] ?: PrayerLogStatus.UNLOGGED
    val fajrDone = fajrStatus.isCompleted
    val ishaDone = ishaStatus.isCompleted

    // Live Structured Adhkar counts
    val morningItems = remember { adhkarRepo.itemsFor(AdhkarPeriod.MORNING) }
    val morningDoneCount = remember(stateVersion) {
        morningItems.count { adhkarRepo.readRemaining(AdhkarPeriod.MORNING, it.id, it.targetCount) == 0 }
    }
    val morningTotal = morningItems.size.coerceAtLeast(1)
    val morningAdhkarDone = morningDoneCount >= morningTotal

    val sleepItems = remember { adhkarRepo.itemsFor(AdhkarPeriod.SLEEP) }
    val sleepDoneCount = remember(stateVersion) {
        sleepItems.count { adhkarRepo.readRemaining(AdhkarPeriod.SLEEP, it.id, it.targetCount) == 0 }
    }
    val sleepTotal = sleepItems.size.coerceAtLeast(1)
    val sleepAdhkarDone = sleepDoneCount >= sleepTotal

    // Live Quran Wird state
    val wirdDone = remember(stateVersion) { quranRepo.isWirdCompletedToday() }
    val pagesToday = remember(stateVersion) { quranRepo.readPagesReadToday() }
    val wirdGoal = remember { quranRepo.readConfig().dailyPagesGoal }
    val quranBookmark = remember(stateVersion) { quranRepo.readBookmark() }

    // Live Surah Al-Mulk check-in state
    val mulkDone = remember(stateVersion) {
        ritualPrefs.getString(KEY_MULK_DAY, null) == todayKey
    }

    // Cached Weather & Outfit brief
    val weatherReport = remember { weatherRepo.readCachedReport() }

    // Prayer schedule + Tomorrow's (or upcoming pre-Fajr) Fajr preview
    val prayerConfig = remember { prayerRepo.readConfig() }
    val activeCity = remember { weatherRepo.getActiveCity() }
    val cityUtcOffset = remember(activeCity.id) { weatherRepo.readCityUtcOffsetSeconds(activeCity.id) }
    val nextFajrInfo = remember(prayerConfig, activeCity.id, cityUtcOffset) {
        val schedule = PrayerEngine.compute(
            cityName = activeCity.name,
            latitude = activeCity.latitude,
            longitude = activeCity.longitude,
            config = prayerConfig,
            nowMillis = nowMillis,
            utcOffsetSecondsOverride = cityUtcOffset
        )
        val todayFajr = schedule.entryFor(PrayerName.FAJR)?.epochMillis
        val isBeforeTodayFajr = todayFajr != null && todayFajr > nowMillis
        val targetFajrMs = if (isBeforeTodayFajr) {
            todayFajr!!
        } else {
            val tomorrowMs = nowMillis + 24L * 3_600_000L
            PrayerEngine.computeEntriesForDate(
                epochMillis = tomorrowMs,
                latitude = activeCity.latitude,
                longitude = activeCity.longitude,
                config = prayerConfig,
                utcOffsetSecondsOverride = cityUtcOffset
            ).firstOrNull { it.name == PrayerName.FAJR }?.epochMillis
                ?: ((todayFajr ?: nowMillis) + 24L * 3_600_000L)
        }
        Triple(targetFajrMs, schedule.utcOffsetSeconds, isBeforeTodayFajr)
    }

    val intentionDone = todayIntention.isNotBlank()

    // Progress calculation for the active ritual tab
    val isMorningTab = selectedTab == 0
    val completedSteps = if (isMorningTab) {
        listOf(fajrDone, morningAdhkarDone, wirdDone, intentionDone).count { it }
    } else {
        listOf(ishaDone, mulkDone, sleepAdhkarDone).count { it }
    }
    val totalSteps = if (isMorningTab) 4 else 3
    val progress = (completedSteps.toFloat() / totalSteps.toFloat()).coerceIn(0f, 1f)
    val allDone = completedSteps >= totalSteps

    val animatedSweep by animateFloatAsState(
        targetValue = 360f * progress,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "ritual_progress_sweep"
    )

    fun fmtNum(n: Int): String = CountdownCalculator.applyNumeralStyle(n.toString(), config.numeralStyle)

    MiadStudioDialog(
        title = if (isArabic) "روتين الصباح والمساء" else "Morning & Night Rituals",
        subtitle = if (isMorningTab) {
            if (isArabic) "بداية هادئة ومباركة ليومك" else "A calm, blessed start to your day"
        } else {
            if (isArabic) "سكينة وطمأنينة قبل النوم" else "Serenity & reflection before sleep"
        },
        isArabic = isArabic,
        accent = goldAccent,
        onDismiss = onDismiss,
        footer = {
            MiadStudioPrimaryButton(
                label = if (isArabic) "تم" else "Done",
                onClick = onDismiss,
                accent = goldAccent,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        // Morning / Night Switcher
        MiadSegmentedTabs(
            labels = listOf(
                if (isArabic) "روتين الصباح ☀️" else "Morning ☀️",
                if (isArabic) "روتين النوم 🌙" else "Night 🌙"
            ),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            accent = goldAccent
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 450.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Animated Progress Ring Summary Hero
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = if (allDone) {
                                listOf(RitualEmerald.copy(alpha = 0.16f), goldAccent.copy(alpha = 0.12f))
                            } else {
                                listOf(goldAccent.copy(alpha = 0.13f), MiadStudioCard)
                            }
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = if (allDone) RitualEmerald.copy(alpha = 0.45f) else goldAccent.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val ringColor = if (allDone) RitualEmerald else goldAccent
                    Canvas(modifier = Modifier.size(56.dp)) {
                        val stroke = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(
                            color = Color.White.copy(alpha = 0.10f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke
                        )
                        if (animatedSweep > 0.5f) {
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = animatedSweep,
                                useCenter = false,
                                style = stroke
                            )
                        }
                    }
                    Text(
                        text = "${fmtNum(completedSteps)}/${fmtNum(totalSteps)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (allDone) RitualEmerald else MiadStudioInk
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (isMorningTab) {
                            if (isArabic) "روتين الصباح" else "Morning Sanctuary"
                        } else {
                            if (isArabic) "روتين النوم" else "Night Sanctuary"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MiadStudioInk
                    )
                    Text(
                        text = if (allDone) {
                            if (isMorningTab) {
                                if (isArabic) "أتممت جميع خطوات الصباح ✨" else "All morning steps complete ✨"
                            } else {
                                if (isArabic) "أتممت جميع خطوات النوم ✨" else "All night steps complete ✨"
                            }
                        } else {
                            val rem = totalSteps - completedSteps
                            if (isArabic) {
                                "متبقّي ${fmtNum(rem)} خطوات لإتمام الروتين"
                            } else {
                                "${fmtNum(rem)} ${if (rem == 1) "step" else "steps"} remaining"
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (allDone) RitualEmerald else MiadStudioMuted
                    )
                }
            }

            // Celebratory Banner when all steps in the selected ritual are completed
            AnimatedVisibility(
                visible = allDone,
                enter = fadeIn(tween(260)) + expandVertically(),
                exit = fadeOut(tween(180)) + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(RitualEmerald.copy(alpha = 0.14f))
                        .border(1.dp, RitualEmerald.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = RitualAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isMorningTab) {
                            if (isArabic) {
                                "ما شاء الله! بارك الله لك في يومك وبكورك ✨"
                            } else {
                                "Masha'Allah! May Allah bless your morning & day ✨"
                            }
                        } else {
                            if (isArabic) {
                                "ما شاء الله! ليلة هانئة في حفظ الله ورعايته ✨"
                            } else {
                                "Masha'Allah! Sleep peacefully in Allah's protection ✨"
                            }
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 19.sp
                        ),
                        color = MiadStudioInk
                    )
                }
            }

            if (isMorningTab) {
                // 1. Fajr Prayer Check-in (1-tap toggles ON_TIME right in the sheet!)
                RitualStepCard(
                    title = if (isArabic) "صلاة الفجر" else "Fajr Prayer",
                    subtitle = if (fajrDone) {
                        if (isArabic) "تم التسجيل · ${fajrStatus.labelAr} ✓" else "Logged · ${fajrStatus.labelEn} ✓"
                    } else {
                        if (isArabic) "اضغط لتسجيل صلاة الفجر في وقتها" else "Tap to log Fajr prayer on time"
                    },
                    completed = fajrDone,
                    isArabic = isArabic,
                    actionLabel = if (fajrDone) {
                        if (isArabic) "صلّيت ✓" else "Done ✓"
                    } else {
                        if (isArabic) "تسجيل" else "Log"
                    },
                    onToggleCheck = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        prayerRepo.togglePrayerCheckedToday(PrayerName.FAJR)
                        stateVersion++
                        MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                    },
                    onAction = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        prayerRepo.togglePrayerCheckedToday(PrayerName.FAJR)
                        stateVersion++
                        MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                    }
                )

                // 2. Morning Adhkar progress + 1-tap open Adhkar Morning pack
                RitualStepCard(
                    title = if (isArabic) "أذكار الصباح" else "Morning Adhkar",
                    subtitle = if (morningAdhkarDone) {
                        if (isArabic) {
                            "مكتملة (${fmtNum(morningDoneCount)}/${fmtNum(morningTotal)}) ✓"
                        } else {
                            "Completed (${fmtNum(morningDoneCount)}/${fmtNum(morningTotal)}) ✓"
                        }
                    } else {
                        if (isArabic) {
                            "تم ${fmtNum(morningDoneCount)} من ${fmtNum(morningTotal)} ذكر"
                        } else {
                            "${fmtNum(morningDoneCount)} of ${fmtNum(morningTotal)} completed"
                        }
                    },
                    completed = morningAdhkarDone,
                    isArabic = isArabic,
                    actionLabel = if (isArabic) "افتح" else "Open",
                    onToggleCheck = null,
                    onAction = {
                        onDismiss()
                        onOpenMorningAdhkar()
                    }
                )

                // 3. Today's Quran Wird + 1-tap open Quran Wird
                val wirdSubtitle = if (wirdDone) {
                    if (isArabic) {
                        "أتممت ورد اليوم (${fmtNum(pagesToday)}/${fmtNum(wirdGoal)} ص) ✓"
                    } else {
                        "Wird complete (${fmtNum(pagesToday)}/${fmtNum(wirdGoal)} p.) ✓"
                    }
                } else {
                    val pageNum = fmtNum(quranBookmark.page)
                    if (isArabic) {
                        "${fmtNum(pagesToday)}/${fmtNum(wirdGoal)} صفحات · العلامة ص $pageNum"
                    } else {
                        "${fmtNum(pagesToday)}/${fmtNum(wirdGoal)} pages · Bookmark p. $pageNum"
                    }
                }
                RitualStepCard(
                    title = if (isArabic) "ورد القرآن اليومي" else "Today's Quran Wird",
                    subtitle = wirdSubtitle,
                    completed = wirdDone,
                    isArabic = isArabic,
                    actionLabel = if (isArabic) "اقرأ" else "Read",
                    onToggleCheck = null,
                    onAction = {
                        onDismiss()
                        onOpenWird()
                    }
                )

                // 4. Today's Weather & Outfit Brief
                RitualInfoCard(
                    badgeEmoji = weatherReport?.condition?.glyph(weatherReport.isDay) ?: "🌤",
                    title = if (weatherReport != null) {
                        val temp = weatherReport.displayTemp(config.tempUnit, config.numeralStyle)
                        if (isArabic) {
                            "الطقس واللباس · $temp ${weatherReport.conditionLabel(true)}"
                        } else {
                            "Weather & Outfit · $temp ${weatherReport.conditionLabel(false)}"
                        }
                    } else {
                        if (isArabic) "موجز الطقس واللباس" else "Weather & Outfit Brief"
                    },
                    body = if (weatherReport != null) {
                        WeatherAdvisor.outfitAndMoodLine(weatherReport, isArabic)
                    } else {
                        if (isArabic) {
                            "افتح تبويب الطقس لتحديث حالة الجو ونصيحة الملابس لليوم."
                        } else {
                            "Open the Weather tab to refresh today's forecast and outfit tip."
                        }
                    },
                    trailingChip = weatherReport?.displayHighLow(config.tempUnit, config.numeralStyle, isArabic)
                )

                // 5. Today's Intention (display + 1-tap set/edit)
                RitualStepCard(
                    title = if (isArabic) "نية وتركيز اليوم" else "Today's Intention",
                    subtitle = if (intentionDone) {
                        "✦ $todayIntention"
                    } else {
                        if (isArabic) "اكتب نية أو تركيزاً هادئاً ليومك" else "Set one calm intention for today"
                    },
                    completed = intentionDone,
                    isArabic = isArabic,
                    actionLabel = if (intentionDone) {
                        if (isArabic) "تعديل" else "Edit"
                    } else {
                        if (isArabic) "تحديد" else "Set"
                    },
                    onToggleCheck = null,
                    onAction = onEditIntention
                )
            } else {
                // ─── NIGHT RITUAL STEPS ─────────────────────────────────────

                // 1. Isha Prayer Check-in (1-tap toggles ON_TIME right in the sheet!)
                RitualStepCard(
                    title = if (isArabic) "صلاة العشاء" else "Isha Prayer",
                    subtitle = if (ishaDone) {
                        if (isArabic) "تم التسجيل · ${ishaStatus.labelAr} ✓" else "Logged · ${ishaStatus.labelEn} ✓"
                    } else {
                        if (isArabic) "اضغط لتسجيل صلاة العشاء في وقتها" else "Tap to log Isha prayer on time"
                    },
                    completed = ishaDone,
                    isArabic = isArabic,
                    actionLabel = if (ishaDone) {
                        if (isArabic) "صلّيت ✓" else "Done ✓"
                    } else {
                        if (isArabic) "تسجيل" else "Log"
                    },
                    onToggleCheck = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        prayerRepo.togglePrayerCheckedToday(PrayerName.ISHA)
                        stateVersion++
                        MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                    },
                    onAction = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        prayerRepo.togglePrayerCheckedToday(PrayerName.ISHA)
                        stateVersion++
                        MiadTodayGlanceWidgetProvider.updateAllWidgets(context)
                    }
                )

                // 2. Surah Al-Mulk (1-tap jump straight to Surah 67 + check-off toggle)
                val mulkAyahsStr = fmtNum(30)
                val mulkNumStr = fmtNum(67)
                RitualStepCard(
                    title = if (isArabic) "سورة الملك (المانعة)" else "Surah Al-Mulk ($mulkNumStr)",
                    subtitle = if (mulkDone) {
                        if (isArabic) "تمت القراءة الليلة ✓ · تقي من عذاب القبر" else "Read tonight ✓ · Protection before sleep"
                    } else {
                        if (isArabic) "قراءة سورة الملك قبل النوم · $mulkAyahsStr آية" else "Recite Surah Al-Mulk before sleep · $mulkAyahsStr ayahs"
                    },
                    completed = mulkDone,
                    isArabic = isArabic,
                    actionLabel = if (isArabic) "اقرأ $mulkNumStr" else "Read $mulkNumStr",
                    isJumpAction = true,
                    onToggleCheck = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (mulkDone) {
                            ritualPrefs.edit().remove(KEY_MULK_DAY).apply()
                        } else {
                            ritualPrefs.edit().putString(KEY_MULK_DAY, todayKey).apply()
                        }
                        stateVersion++
                    },
                    onAction = {
                        onDismiss()
                        onOpenSurahMulk()
                    }
                )

                // 3. Sleep Adhkar (`SLEEP` pack status + 1-tap open Adhkar)
                RitualStepCard(
                    title = if (isArabic) "أذكار قبل النوم" else "Sleep Adhkar",
                    subtitle = if (sleepAdhkarDone) {
                        if (isArabic) {
                            "مكتملة (${fmtNum(sleepDoneCount)}/${fmtNum(sleepTotal)}) ✓"
                        } else {
                            "Completed (${fmtNum(sleepDoneCount)}/${fmtNum(sleepTotal)}) ✓"
                        }
                    } else {
                        if (isArabic) {
                            "تم ${fmtNum(sleepDoneCount)} من ${fmtNum(sleepTotal)} ذكر"
                        } else {
                            "${fmtNum(sleepDoneCount)} of ${fmtNum(sleepTotal)} completed"
                        }
                    },
                    completed = sleepAdhkarDone,
                    isArabic = isArabic,
                    actionLabel = if (isArabic) "افتح" else "Open",
                    onToggleCheck = null,
                    onAction = {
                        onDismiss()
                        onOpenSleepAdhkar()
                    }
                )

                // 4. Tomorrow's Fajr Time Preview (`PrayerEngine` Fajr time)
                val (fajrMillis, utcOffsetSec, isBeforeTodayFajr) = nextFajrInfo
                val fajrTimeStr = formatRitualClockTime(
                    epochMillis = fajrMillis,
                    use24h = prayerConfig.use24HourFormat,
                    isArabic = isArabic,
                    numeralStyle = config.numeralStyle,
                    utcOffsetSeconds = utcOffsetSec
                )
                val remCompact = PrayerEngine.formatRemainingCompact(
                    remainingMillis = (fajrMillis - nowMillis).coerceAtLeast(0L),
                    isArabic = isArabic,
                    numeralStyle = config.numeralStyle
                )
                RitualInfoCard(
                    badgeEmoji = "🌅",
                    title = if (isBeforeTodayFajr) {
                        if (isArabic) "الفجر القادم · ${activeCity.name}" else "Upcoming Fajr · ${activeCity.name}"
                    } else {
                        if (isArabic) "فجر الغد · ${activeCity.name}" else "Tomorrow's Fajr · ${activeCity.name}"
                    },
                    body = if (isArabic) {
                        "موعد أذان الفجر بعد $remCompact بإذن الله"
                    } else {
                        "Fajr Adhan in $remCompact, in sha Allah"
                    },
                    trailingChip = fajrTimeStr
                )
            }
        }
    }
}

@Composable
private fun RitualStepCard(
    title: String,
    subtitle: String,
    completed: Boolean,
    isArabic: Boolean,
    actionLabel: String,
    isJumpAction: Boolean = false,
    onToggleCheck: (() -> Unit)?,
    onAction: () -> Unit
) {
    val cardBorder = if (completed) RitualEmerald.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.09f)
    val cardBg = if (completed) RitualEmerald.copy(alpha = 0.07f) else MiadStudioCard
    val showChevron = isJumpAction || onToggleCheck == null
    val pillDoneStyle = completed && !showChevron

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
            .miadPressable(scaleDown = 0.985f) { onAction() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .then(
                    if (onToggleCheck != null) {
                        Modifier.clickable { onToggleCheck() }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (completed) RitualEmerald else MiadStudioGold.copy(alpha = 0.65f),
                modifier = Modifier.size(22.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MiadStudioInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                color = if (completed) RitualEmerald.copy(alpha = 0.92f) else MiadStudioMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(100.dp))
                .background(
                    if (pillDoneStyle) RitualEmerald.copy(alpha = 0.18f)
                    else MiadStudioGold.copy(alpha = 0.16f)
                )
                .border(
                    width = 1.dp,
                    color = if (pillDoneStyle) RitualEmerald.copy(alpha = 0.45f)
                    else MiadStudioGold.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(100.dp)
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (pillDoneStyle) RitualEmerald else MiadStudioGold,
                maxLines = 1
            )
            if (showChevron) {
                Icon(
                    imageVector = if (isArabic) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MiadStudioGold,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun RitualInfoCard(
    badgeEmoji: String,
    title: String,
    body: String,
    trailingChip: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MiadStudioCard)
            .border(1.dp, MiadStudioGold.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MiadStudioGold.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = badgeEmoji, fontSize = 16.sp)
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MiadStudioInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!trailingChip.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = trailingChip,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MiadStudioGold,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = MiadStudioMuted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatRitualClockTime(
    epochMillis: Long,
    use24h: Boolean,
    isArabic: Boolean,
    numeralStyle: NumeralStyle,
    utcOffsetSeconds: Int?
): String {
    if (!use24h) {
        return PrayerEngine.formatTime12h(epochMillis, isArabic, numeralStyle, utcOffsetSeconds)
    }
    val tz = if (utcOffsetSeconds != null) {
        SimpleTimeZone(utcOffsetSeconds * 1000, "CITY")
    } else {
        TimeZone.getDefault()
    }
    val cal = Calendar.getInstance(tz).apply { timeInMillis = epochMillis }
    val raw = String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    return CountdownCalculator.applyNumeralStyle(raw, numeralStyle)
}
