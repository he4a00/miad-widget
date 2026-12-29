package app.miad.countdown.receiver

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.miad.countdown.MainActivity
import app.miad.countdown.R
import app.miad.countdown.data.AdhkarRepository
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.DhikrCategory
import app.miad.countdown.data.MiadPreferences
import app.miad.countdown.data.PrayerName
import app.miad.countdown.data.WeatherAdvisor
import app.miad.countdown.data.WeatherRepository
import app.miad.countdown.data.formatTempValue
import app.miad.countdown.widget.CompanionAlertScheduler

class CompanionAlertReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val isAr = MiadPreferences.getInstance(context).readConfig().isArabic
        when (intent.action) {
            CompanionAlertScheduler.ACTION_STOP_ADHAN -> {
                app.miad.countdown.widget.AdhanPlayer.stop()
                val notifId = intent.getIntExtra("stop_notif_id", -1)
                if (notifId > 0) {
                    runCatching { NotificationManagerCompat.from(context).cancel(notifId) }
                }
                return
            }
            ACTION_NOTIF_COPY -> {
                val copyText = intent.getStringExtra(EXTRA_COPY_TEXT).orEmpty()
                if (copyText.isNotBlank()) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("Miad", copyText))
                    android.widget.Toast.makeText(
                        context,
                        if (isAr) "تم النسخ ✓" else "Copied ✓",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                return
            }
            ACTION_NOTIF_SAVE_FAV -> {
                val hadithId = intent.getIntExtra(EXTRA_SAVE_HADITH_ID, 0)
                val ayahSurahAr = intent.getStringExtra(EXTRA_SAVE_AYAH_SURAH_AR).orEmpty()
                val ayahNum = intent.getIntExtra(EXTRA_SAVE_AYAH_NUM, 0)
                if (hadithId > 0) {
                    val hRepo = app.miad.countdown.data.HadithRepository.getInstance(context)
                    if (!hRepo.isFavorite(hadithId)) {
                        hRepo.toggleFavorite(hadithId)
                    }
                    android.widget.Toast.makeText(
                        context,
                        if (isAr) "تم حفظ الحديث في المفضلة ★" else "Hadith saved to Favorites ★",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                } else if (ayahSurahAr.isNotBlank() && ayahNum > 0) {
                    val qRepo = app.miad.countdown.data.QuranRepository.getInstance(context)
                    val matched = qRepo.loadSurahs().firstOrNull {
                        app.miad.countdown.data.QuranRepository.normalizeArabic(it.nameAr)
                            .contains(app.miad.countdown.data.QuranRepository.normalizeArabic(ayahSurahAr))
                    }
                    val ayah = matched?.ayahs?.firstOrNull { it.numberInSurah == ayahNum }
                    if (matched != null && ayah != null) {
                        val existing = qRepo.readSavedBookmarks().any {
                            it.surahNumber == matched.number && it.ayahNumber == ayah.numberInSurah
                        }
                        if (!existing) {
                            qRepo.toggleSavedBookmark(
                                matched.number, ayah.numberInSurah, ayah.page, ayah.juz,
                                matched.nameAr, matched.nameEn
                            )
                        }
                    }
                    android.widget.Toast.makeText(
                        context,
                        if (isAr) "تم حفظ الآية في المفضلة ★" else "Ayah saved to Favorites ★",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                return
            }
            ACTION_NOTIF_ADD_WATER -> {
                val updated = app.miad.countdown.data.HealthRepository.getInstance(context).addWater(250)
                app.miad.countdown.widget.MiadHealthWidgetProvider.updateAllWidgets(context)
                val notifId = intent.getIntExtra("water_notif_id", -1)
                if (notifId > 0) {
                    runCatching { NotificationManagerCompat.from(context).cancel(notifId) }
                }
                val cfg = MiadPreferences.getInstance(context).readConfig()
                val curStr = CountdownCalculator.applyNumeralStyle(updated.waterMl.toString(), cfg.numeralStyle)
                val goalStr = CountdownCalculator.applyNumeralStyle(updated.effectiveWaterGoalMl.toString(), cfg.numeralStyle)
                android.widget.Toast.makeText(
                    context,
                    if (isAr) "تم تسجيل +٢٥٠ مل 💧 ($curStr / $goalStr)" else "Logged +250ml 💧 ($curStr / $goalStr)",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
                return
            }
        }

        val kind = intent.getStringExtra(CompanionAlertScheduler.EXTRA_ALERT_KIND) ?: return
        val config = MiadPreferences.getInstance(context).readConfig()
        val isArabic = config.isArabic
        val weatherRepo = WeatherRepository.getInstance(context)
        val report = weatherRepo.readCachedReport(weatherRepo.getActiveCity().id)
        val snapshot = CountdownCalculator.compute(config)
        val adhkarRepo = AdhkarRepository.getInstance(context)
        val prayerCfg = app.miad.countdown.data.PrayerRepository.getInstance(context).readConfig()

        when (kind) {
            CompanionAlertScheduler.KIND_MORNING_BRIEF -> {
                val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
                val unit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
                val title = if (isArabic) {
                    "صباح الخير · باقي $daysStr $unit"
                } else {
                    "Good Morning · $daysStr $unit left"
                }
                val weatherPart = if (report != null) {
                    val temp = formatTempValue(report.temperatureC, config.tempUnit, config.numeralStyle)
                    val advice = WeatherAdvisor.outfitAndMoodLine(report, isArabic)
                    "${report.cityName} $temp · $advice"
                } else ""
                val dhikr = adhkarRepo.itemsForCategory(DhikrCategory.MORNING_EVENING).firstOrNull()?.text(isArabic)
                    ?: adhkarRepo.currentDhikr().text(isArabic)
                val body = listOf(weatherPart, dhikr).filter { it.isNotBlank() }.joinToString("\n")
                showNotification(context, 7101, title, body, MainActivity.DEST_COUNTDOWN)
            }

            CompanionAlertScheduler.KIND_EVENING_BRIEF -> {
                val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
                val unit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
                val title = if (isArabic) {
                    "مساء الطمأنينة · أذكار المساء"
                } else {
                    "Calm Evening · Evening Adhkar"
                }
                val dhikr = adhkarRepo.itemsForCategory(DhikrCategory.MORNING_EVENING).lastOrNull()?.text(isArabic)
                    ?: adhkarRepo.currentDhikr().text(isArabic)
                val footer = if (isArabic) "باقي على ${config.title}: $daysStr $unit" else "$daysStr $unit left"
                val body = "$dhikr\n$footer"
                showNotification(context, 7102, title, body, MainActivity.DEST_ADHKAR)
            }

            CompanionAlertScheduler.KIND_PRAYER -> {
                val prayerStr = intent.getStringExtra(CompanionAlertScheduler.EXTRA_PRAYER_NAME) ?: return
                val prayer = PrayerName.entries.firstOrNull { it.name == prayerStr } ?: return
                app.miad.countdown.widget.AdhanPlayer.play(context, prayerCfg.adhanSound, forceTest = false)
                val title = if (isArabic) {
                    "حان الآن موعد صلاة ${prayer.labelAr}"
                } else {
                    "Time for ${prayer.labelEn} Prayer"
                }
                val body = if (isArabic) prayer.sunnahDhikrAr else prayer.sunnahDhikrEn
                val showStop = prayerCfg.adhanSound != app.miad.countdown.data.AdhanSound.SILENT
                showNotification(context, 7200 + prayer.ordinal, title, body, MainActivity.DEST_PRAYER, includeStopAdhanAction = showStop)
            }

            CompanionAlertScheduler.KIND_PRE_PRAYER -> {
                val prayerStr = intent.getStringExtra(CompanionAlertScheduler.EXTRA_PRAYER_NAME) ?: return
                val prayer = PrayerName.entries.firstOrNull { it.name == prayerStr } ?: return
                val mins = prayerCfg.prePrayerMinutes.coerceAtLeast(1)
                val minsStr = CountdownCalculator.applyNumeralStyle(mins.toString(), config.numeralStyle)
                val title = if (isArabic) {
                    "اقترب موعد صلاة ${prayer.labelAr}"
                } else {
                    "${prayer.labelEn} Prayer in $mins min"
                }
                val body = if (isArabic) {
                    "باقي $minsStr دقائق على أذان ${prayer.labelAr} · استعد للوضوء والصلاة"
                } else {
                    "$mins minutes remaining until ${prayer.labelEn} Adhan"
                }
                showNotification(context, 7250 + prayer.ordinal, title, body, MainActivity.DEST_PRAYER)
            }

            CompanionAlertScheduler.KIND_FASTING -> {
                val fasting = app.miad.countdown.data.HijriCalendarHelper.tomorrowFastingReason(
                    nowMillis = System.currentTimeMillis(),
                    offsetDays = prayerCfg.hijriOffsetDays,
                    isArabic = isArabic
                )
                if (fasting != null) {
                    showNotification(context, 7410, fasting.first, fasting.second, MainActivity.DEST_PRAYER)
                }
            }

            CompanionAlertScheduler.KIND_AYAH -> {
                val ayah = app.miad.countdown.data.QuranAyahRepository.getInstance(context).nextNotificationAyah()
                val title = if (isArabic) {
                    "آية اليوم · ${ayah.reference(true)}"
                } else {
                    "Daily Ayah · ${ayah.reference(false)}"
                }
                val body = "﴿ ${ayah.textAr} ﴾\n${ayah.tafsir(isArabic)}"
                val copyPayload = "﴿ ${ayah.textAr} ﴾\n— ${ayah.reference(isArabic)}"
                val notifId = 7300 + ((System.currentTimeMillis() / 1000L) % 50L).toInt()
                showNotification(
                    context = context,
                    notificationId = notifId,
                    title = title,
                    body = body,
                    destination = MainActivity.DEST_ADHKAR,
                    copyText = copyPayload,
                    saveAyahSurahAr = ayah.surahAr,
                    saveAyahNum = ayah.ayahNumber
                )
            }

            CompanionAlertScheduler.KIND_QURAN_WIRD -> {
                val qRepo = app.miad.countdown.data.QuranRepository.getInstance(context)
                if (!qRepo.isWirdCompletedToday()) {
                    val bm = qRepo.readBookmark()
                    val ayStr = CountdownCalculator.applyNumeralStyle(bm.ayahNumber.toString(), config.numeralStyle)
                    val pStr = CountdownCalculator.applyNumeralStyle(bm.page.toString(), config.numeralStyle)
                    val title = if (isArabic) "لا تنسَ وردك اليوم 📖" else "Daily Quran Wird 📖"
                    val body = if (isArabic) {
                        "توقفت عند ${bm.surahNameAr} · آية $ayStr · صفحة $pStr"
                    } else {
                        "Resume at ${bm.surahNameEn} · Ayah $ayStr · p.$pStr"
                    }
                    showNotification(context, 7401, title, body, MainActivity.DEST_QURAN)
                }
            }

            CompanionAlertScheduler.KIND_FRIDAY_KAHF -> {
                val title = if (isArabic) "نور الجمعة · سورة الكهف 🌙" else "Friday Light · Surah Al-Kahf"
                val body = if (isArabic) {
                    "«مَنْ قَرَأَ سُورَةَ الْكَهْفِ فِي يَوْمِ الْجُمُعَةِ أَضَاءَ لَهُ مِنَ النُّورِ مَا بَيْنَ الْجُمُعَتَيْنِ»"
                } else {
                    "Tap to read Surah Al-Kahf offline in Miad"
                }
                showNotification(context, 7402, title, body, MainActivity.DEST_QURAN)
            }

            CompanionAlertScheduler.KIND_HADITH -> {
                val repo = app.miad.countdown.data.HadithRepository.getInstance(context)
                val hadith = repo.dailyHadith()
                if (hadith != null) {
                    val ch = repo.chapterFor(hadith.chapterId)
                    val chTitle = if (isArabic) ch?.titleAr else ch?.titleEn
                    val ref = CountdownCalculator.applyNumeralStyle(hadith.reference(isArabic, chTitle), config.numeralStyle)
                    val title = if (isArabic) "حديث اليوم · $ref" else "Daily Hadith · $ref"
                    val body = if (isArabic) hadith.shortPreviewAr(220) else hadith.shortPreviewEn(220)
                    val copyPayload = "${if (isArabic) hadith.textAr else hadith.textEn}\n— $ref"
                    showNotification(
                        context = context,
                        notificationId = 7420,
                        title = title,
                        body = body,
                        destination = MainActivity.DEST_HADITH,
                        extraHadithId = hadith.id,
                        copyText = copyPayload,
                        saveHadithId = hadith.id
                    )
                }
            }

            CompanionAlertScheduler.KIND_STREAK_SAVER -> {
                val overall = app.miad.countdown.data.StreakStatsRepository.getInstance(context)
                    .computeSnapshot(app.miad.countdown.data.HabitTrack.OVERALL)
                if (overall.currentStreak >= 2 && !overall.completedToday) {
                    val stStr = CountdownCalculator.applyNumeralStyle(overall.currentStreak.toString(), config.numeralStyle)
                    val title = if (isArabic) "حافظ على سلسلتك 🔥 ($stStr أيام)" else "Keep Your Streak Alive 🔥 ($stStr days)"
                    val body = if (isArabic) {
                        "لم يتبقَّ الكثير على نهاية اليوم · اقرأ صفحة أو ذكراً سريعاً لحفظ سلسلتك"
                    } else {
                        "Read a quick page, dhikr, or hadith before midnight to protect your streak"
                    }
                    showNotification(context, 7430, title, body, MainActivity.DEST_QURAN)
                }
            }

            CompanionAlertScheduler.KIND_HYDRATION -> {
                val hRepo = app.miad.countdown.data.HealthRepository.getInstance(context)
                val daily = hRepo.readDailyState()
                if (!daily.waterGoalMet && !hRepo.isFastDaytimeNow()) {
                    val rem = (daily.effectiveWaterGoalMl - daily.waterMl).coerceAtLeast(0)
                    val remStr = CountdownCalculator.applyNumeralStyle(rem.toString(), config.numeralStyle)
                    val curStr = CountdownCalculator.applyNumeralStyle(daily.waterMl.toString(), config.numeralStyle)
                    val title = if (isArabic) "وقت كوب ماء 💧" else "Time for a Glass of Water 💧"
                    val body = if (isArabic) {
                        "شربت $curStr مل اليوم · باقي $remStr مل على هدفك اليومي"
                    } else {
                        "$curStr ml logged today · $remStr ml left to reach your goal"
                    }
                    showNotification(context, 7440, title, body, MainActivity.DEST_HEALTH, includeAddWaterAction = true)
                }
            }

            CompanionAlertScheduler.KIND_CAFFEINE -> {
                val hRepo = app.miad.countdown.data.HealthRepository.getInstance(context)
                if (!hRepo.isFastDaytimeNow()) {
                    val cStatus = hRepo.computeCaffeineCutoffStatus()
                    val cutoffStr = app.miad.countdown.data.HealthRepository.formatTime12(
                        cStatus.cutoffHour24, cStatus.cutoffMinute, isArabic, config.numeralStyle
                    )
                    val title = if (isArabic) "آخر كوب قهوة بعد ٣٠ دقيقة ☕" else "Caffeine Cutoff in 30 min ☕"
                    val body = if (isArabic) {
                        "ينتهي وقت الكافيين الساعة $cutoffStr لنوم أعمق وأهدأ الليلة"
                    } else {
                        "Your daily caffeine cutoff is at $cutoffStr for deeper sleep tonight"
                    }
                    showNotification(context, 7442, title, body, MainActivity.DEST_HEALTH)
                }
            }

            CompanionAlertScheduler.KIND_MOVEMENT -> {
                val hRepo = app.miad.countdown.data.HealthRepository.getInstance(context)
                val daily = hRepo.readDailyState()
                if (daily.steps < daily.stepGoal / 2 && daily.activeMinutes == 0) {
                    val stStr = CountdownCalculator.applyNumeralStyle(daily.steps.toString(), config.numeralStyle)
                    val goalStr = CountdownCalculator.applyNumeralStyle(daily.stepGoal.toString(), config.numeralStyle)
                    val title = if (isArabic) "حرّك جسمك ٥ دقائق 🚶" else "Quick 5-Min Walk Nudge 🚶"
                    val body = if (isArabic) {
                        "خطواتك اليوم $stStr من $goalStr · مشية قصيرة تجدّد نشاطك"
                    } else {
                        "You're at $stStr of $goalStr steps today · A short walk refreshes your energy"
                    }
                    showNotification(context, 7443, title, body, MainActivity.DEST_HEALTH)
                }
            }

            CompanionAlertScheduler.KIND_BEDTIME -> {
                val hRepo = app.miad.countdown.data.HealthRepository.getInstance(context)
                val hCfg = hRepo.readConfig()
                val bedStr = app.miad.countdown.data.HealthRepository.formatTime12(
                    hCfg.targetBedtimeHour, hCfg.targetBedtimeMinute, isArabic, config.numeralStyle
                )
                val title = if (isArabic) "استعد لنوم هادئ 🌙" else "Wind Down for Sleep 🌙"
                val body = if (isArabic) {
                    "باقي ٣٠ دقيقة على موعد نومك ($bedStr) · خفّف الشاشات واهدأ قليلاً"
                } else {
                    "30 minutes until your target bedtime ($bedStr) · Dim screens and unwind"
                }
                showNotification(context, 7441, title, body, MainActivity.DEST_HEALTH)
            }
        }

        // Reschedule next occurrence cleanly
        CompanionAlertScheduler.rescheduleAll(context)
    }

    private fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        destination: String,
        includeStopAdhanAction: Boolean = false,
        extraHadithId: Int = 0,
        copyText: String? = null,
        saveHadithId: Int = 0,
        saveAyahSurahAr: String? = null,
        saveAyahNum: Int = 0,
        includeAddWaterAction: Boolean = false
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_DESTINATION, destination)
            if (extraHadithId > 0) {
                putExtra(MainActivity.EXTRA_OPEN_HADITH_ID, extraHadithId)
            }
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isArabic = MiadPreferences.getInstance(context).readConfig().isArabic
        app.miad.countdown.widget.NotificationStyleHelper.ensureAllHighPriorityChannels(context, isArabic)
        val builder = NotificationCompat.Builder(context, app.miad.countdown.widget.NotificationStyleHelper.CHANNEL_COMPANION)
            .setSmallIcon(R.drawable.ic_stat_miad)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        if (includeStopAdhanAction) {
            val stopIntent = Intent(context, CompanionAlertReceiver::class.java).apply {
                action = CompanionAlertScheduler.ACTION_STOP_ADHAN
                putExtra("stop_notif_id", notificationId)
            }
            val stopPi = PendingIntent.getBroadcast(
                context,
                notificationId + 500,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                if (isArabic) "إيقاف الأذان" else "Stop Adhan",
                stopPi
            )
        }

        if (!copyText.isNullOrBlank()) {
            val copyIntent = Intent(context, CompanionAlertReceiver::class.java).apply {
                action = ACTION_NOTIF_COPY
                putExtra(EXTRA_COPY_TEXT, copyText)
            }
            val copyPi = PendingIntent.getBroadcast(
                context,
                notificationId + 700,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, if (isArabic) "نسخ" else "Copy", copyPi)
        }

        if (saveHadithId > 0 || (!saveAyahSurahAr.isNullOrBlank() && saveAyahNum > 0)) {
            val saveIntent = Intent(context, CompanionAlertReceiver::class.java).apply {
                action = ACTION_NOTIF_SAVE_FAV
                if (saveHadithId > 0) putExtra(EXTRA_SAVE_HADITH_ID, saveHadithId)
                if (!saveAyahSurahAr.isNullOrBlank()) {
                    putExtra(EXTRA_SAVE_AYAH_SURAH_AR, saveAyahSurahAr)
                    putExtra(EXTRA_SAVE_AYAH_NUM, saveAyahNum)
                }
            }
            val savePi = PendingIntent.getBroadcast(
                context,
                notificationId + 900,
                saveIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, if (isArabic) "حفظ ★" else "Save ★", savePi)
        }

        if (includeAddWaterAction) {
            val waterIntent = Intent(context, CompanionAlertReceiver::class.java).apply {
                action = ACTION_NOTIF_ADD_WATER
                putExtra("water_notif_id", notificationId)
            }
            val waterPi = PendingIntent.getBroadcast(
                context,
                notificationId + 1100,
                waterIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, if (isArabic) "+٢٥٠ مل 💧" else "+250ml 💧", waterPi)
        }

        val notification = app.miad.countdown.widget.NotificationStyleHelper
            .applyIbmPlexStyle(context, builder, title, body, isArabic)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun ensureChannel(context: Context) {
        val isArabic = MiadPreferences.getInstance(context).readConfig().isArabic
        app.miad.countdown.widget.NotificationStyleHelper.ensureAllHighPriorityChannels(context, isArabic)
    }

    companion object {
        private const val CHANNEL_ID = app.miad.countdown.widget.NotificationStyleHelper.CHANNEL_COMPANION
        const val ACTION_NOTIF_COPY = "app.miad.countdown.ACTION_NOTIF_COPY"
        const val ACTION_NOTIF_SAVE_FAV = "app.miad.countdown.ACTION_NOTIF_SAVE_FAV"
        const val ACTION_NOTIF_ADD_WATER = "app.miad.countdown.ACTION_NOTIF_ADD_WATER"
        const val EXTRA_COPY_TEXT = "extra_copy_text"
        const val EXTRA_SAVE_HADITH_ID = "extra_save_hadith_id"
        const val EXTRA_SAVE_AYAH_SURAH_AR = "extra_save_ayah_surah_ar"
        const val EXTRA_SAVE_AYAH_NUM = "extra_save_ayah_num"

        fun sendTestAyahNotification(context: Context): Boolean {
            val config = MiadPreferences.getInstance(context).readConfig()
            val isArabic = config.isArabic
            val ayah = app.miad.countdown.data.QuranAyahRepository.getInstance(context).nextNotificationAyah()
            val title = if (isArabic) {
                "آية اليوم · ${ayah.reference(true)}"
            } else {
                "Daily Ayah · ${ayah.reference(false)}"
            }
            val body = "﴿ ${ayah.textAr} ﴾\n${ayah.tafsir(isArabic)}"
            val copyPayload = "﴿ ${ayah.textAr} ﴾\n— ${ayah.reference(isArabic)}"
            return CompanionAlertReceiver().showNotification(
                context = context,
                notificationId = 7399,
                title = title,
                body = body,
                destination = MainActivity.DEST_ADHKAR,
                copyText = copyPayload,
                saveAyahSurahAr = ayah.surahAr,
                saveAyahNum = ayah.ayahNumber
            )
        }

        fun sendTestHadithNotification(context: Context): Boolean {
            val config = MiadPreferences.getInstance(context).readConfig()
            val isArabic = config.isArabic
            val repo = app.miad.countdown.data.HadithRepository.getInstance(context)
            val hadith = repo.dailyHadith() ?: return false
            val ch = repo.chapterFor(hadith.chapterId)
            val chTitle = if (isArabic) ch?.titleAr else ch?.titleEn
            val ref = CountdownCalculator.applyNumeralStyle(hadith.reference(isArabic, chTitle), config.numeralStyle)
            val title = if (isArabic) "حديث اليوم · $ref" else "Daily Hadith · $ref"
            val body = if (isArabic) hadith.shortPreviewAr(220) else hadith.shortPreviewEn(220)
            val copyPayload = "${if (isArabic) hadith.textAr else hadith.textEn}\n— $ref"
            return CompanionAlertReceiver().showNotification(
                context = context,
                notificationId = 7421,
                title = title,
                body = body,
                destination = MainActivity.DEST_HADITH,
                extraHadithId = hadith.id,
                copyText = copyPayload,
                saveHadithId = hadith.id
            )
        }

        const val KIND_COUNTDOWN_TEST = "countdown_milestone_test"

        fun sendTestNotification(context: Context, kind: String): Boolean {
            val config = MiadPreferences.getInstance(context).readConfig()
            val isArabic = config.isArabic
            val weatherRepo = WeatherRepository.getInstance(context)
            val report = weatherRepo.readCachedReport(weatherRepo.getActiveCity().id)
            val snapshot = CountdownCalculator.compute(config)
            val adhkarRepo = AdhkarRepository.getInstance(context)
            val prayerCfg = app.miad.countdown.data.PrayerRepository.getInstance(context).readConfig()
            val receiver = CompanionAlertReceiver()

            return when (kind) {
                CompanionAlertScheduler.KIND_MORNING_BRIEF -> {
                    val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
                    val unit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
                    val title = if (isArabic) "صباح الخير · باقي $daysStr $unit" else "Good Morning · $daysStr $unit left"
                    val weatherPart = if (report != null) {
                        val temp = formatTempValue(report.temperatureC, config.tempUnit, config.numeralStyle)
                        val advice = WeatherAdvisor.outfitAndMoodLine(report, isArabic)
                        "${report.cityName} $temp · $advice"
                    } else ""
                    val dhikr = adhkarRepo.itemsForCategory(DhikrCategory.MORNING_EVENING).firstOrNull()?.text(isArabic)
                        ?: adhkarRepo.currentDhikr().text(isArabic)
                    val body = listOf(weatherPart, dhikr).filter { it.isNotBlank() }.joinToString("\n")
                    receiver.showNotification(context, 7501, title, body, MainActivity.DEST_COUNTDOWN)
                }

                CompanionAlertScheduler.KIND_EVENING_BRIEF -> {
                    val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
                    val unit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
                    val title = if (isArabic) "مساء الطمأنينة · أذكار المساء" else "Calm Evening · Evening Adhkar"
                    val dhikr = adhkarRepo.itemsForCategory(DhikrCategory.MORNING_EVENING).lastOrNull()?.text(isArabic)
                        ?: adhkarRepo.currentDhikr().text(isArabic)
                    val footer = if (isArabic) "باقي على ${config.title}: $daysStr $unit" else "$daysStr $unit left"
                    receiver.showNotification(context, 7502, title, "$dhikr\n$footer", MainActivity.DEST_ADHKAR)
                }

                CompanionAlertScheduler.KIND_PRAYER -> {
                    val schedule = app.miad.countdown.data.PrayerEngine.computeForContext(context, System.currentTimeMillis())
                    val prayer = schedule.nextPrayer.name.takeIf { it.isObligatory } ?: PrayerName.MAGHRIB
                    val title = if (isArabic) "حان الآن موعد صلاة ${prayer.labelAr}" else "Time for ${prayer.labelEn} Prayer"
                    val body = if (isArabic) prayer.sunnahDhikrAr else prayer.sunnahDhikrEn
                    receiver.showNotification(context, 7503, title, body, MainActivity.DEST_PRAYER)
                }

                CompanionAlertScheduler.KIND_PRE_PRAYER -> {
                    val schedule = app.miad.countdown.data.PrayerEngine.computeForContext(context, System.currentTimeMillis())
                    val prayer = schedule.nextPrayer.name.takeIf { it.isObligatory } ?: PrayerName.MAGHRIB
                    val mins = prayerCfg.prePrayerMinutes.takeIf { it > 0 } ?: 10
                    val minsStr = CountdownCalculator.applyNumeralStyle(mins.toString(), config.numeralStyle)
                    val title = if (isArabic) "اقترب موعد صلاة ${prayer.labelAr}" else "${prayer.labelEn} Prayer in $mins min"
                    val body = if (isArabic) {
                        "باقي $minsStr دقائق على أذان ${prayer.labelAr} · استعد للوضوء والصلاة"
                    } else {
                        "$mins minutes remaining until ${prayer.labelEn} Adhan"
                    }
                    receiver.showNotification(context, 7504, title, body, MainActivity.DEST_PRAYER)
                }

                CompanionAlertScheduler.KIND_FASTING -> {
                    val live = app.miad.countdown.data.HijriCalendarHelper.tomorrowFastingReason(
                        nowMillis = System.currentTimeMillis(),
                        offsetDays = prayerCfg.hijriOffsetDays,
                        isArabic = isArabic
                    )
                    val title = live?.first ?: if (isArabic) "تذكير بصيام السنّة غداً 🌙" else "Sunnah Fasting Tomorrow 🌙"
                    val body = live?.second ?: if (isArabic) {
                        "تذكير لطيف بصيام الإثنين والخميس والأيام البيض · نوينا الصيام بإذن الله"
                    } else {
                        "Gentle reminder for Monday, Thursday & White Days Sunnah fasting."
                    }
                    receiver.showNotification(context, 7505, title, body, MainActivity.DEST_PRAYER)
                }

                CompanionAlertScheduler.KIND_AYAH -> sendTestAyahNotification(context)

                CompanionAlertScheduler.KIND_QURAN_WIRD -> {
                    val qRepo = app.miad.countdown.data.QuranRepository.getInstance(context)
                    val bm = qRepo.readBookmark()
                    val ayStr = CountdownCalculator.applyNumeralStyle(bm.ayahNumber.toString(), config.numeralStyle)
                    val pStr = CountdownCalculator.applyNumeralStyle(bm.page.toString(), config.numeralStyle)
                    val title = if (isArabic) "لا تنسَ وردك اليوم 📖" else "Daily Quran Wird 📖"
                    val body = if (isArabic) {
                        "توقفت عند ${bm.surahNameAr} · آية $ayStr · صفحة $pStr"
                    } else {
                        "Resume at ${bm.surahNameEn} · Ayah $ayStr · p.$pStr"
                    }
                    receiver.showNotification(context, 7506, title, body, MainActivity.DEST_QURAN)
                }

                CompanionAlertScheduler.KIND_FRIDAY_KAHF -> {
                    val title = if (isArabic) "نور الجمعة · سورة الكهف 🌙" else "Friday Light · Surah Al-Kahf"
                    val body = if (isArabic) {
                        "«مَنْ قَرَأَ سُورَةَ الْكَهْفِ فِي يَوْمِ الْجُمُعَةِ أَضَاءَ لَهُ مِنَ النُّورِ مَا بَيْنَ الْجُمُعَتَيْنِ»"
                    } else {
                        "Tap to read Surah Al-Kahf offline in Miad"
                    }
                    receiver.showNotification(context, 7507, title, body, MainActivity.DEST_QURAN)
                }

                CompanionAlertScheduler.KIND_HADITH -> sendTestHadithNotification(context)

                CompanionAlertScheduler.KIND_STREAK_SAVER -> {
                    val overall = app.miad.countdown.data.StreakStatsRepository.getInstance(context)
                        .computeSnapshot(app.miad.countdown.data.HabitTrack.OVERALL)
                    val shownStreak = overall.currentStreak.coerceAtLeast(3)
                    val stStr = CountdownCalculator.applyNumeralStyle(shownStreak.toString(), config.numeralStyle)
                    val title = if (isArabic) "حافظ على سلسلتك 🔥 ($stStr أيام)" else "Keep Your Streak Alive 🔥 ($stStr days)"
                    val body = if (isArabic) {
                        "لم يتبقَّ الكثير على نهاية اليوم · اقرأ صفحة أو ذكراً سريعاً لحفظ سلسلتك"
                    } else {
                        "Read a quick page, dhikr, or hadith before midnight to protect your streak"
                    }
                    receiver.showNotification(context, 7509, title, body, MainActivity.DEST_QURAN)
                }

                CompanionAlertScheduler.KIND_HYDRATION -> {
                    val hRepo = app.miad.countdown.data.HealthRepository.getInstance(context)
                    val daily = hRepo.readDailyState()
                    val curStr = CountdownCalculator.applyNumeralStyle(daily.waterMl.toString(), config.numeralStyle)
                    val goalStr = CountdownCalculator.applyNumeralStyle(daily.effectiveWaterGoalMl.toString(), config.numeralStyle)
                    val title = if (isArabic) "وقت كوب ماء 💧" else "Time for a Glass of Water 💧"
                    val body = if (isArabic) {
                        "تقدّمك اليوم: $curStr / $goalStr مل · رشفة صغيرة تصنع فرقاً"
                    } else {
                        "Today's hydration: $curStr / $goalStr ml · Take a quick sip"
                    }
                    receiver.showNotification(context, 7510, title, body, MainActivity.DEST_HEALTH, includeAddWaterAction = true)
                }

                CompanionAlertScheduler.KIND_CAFFEINE -> {
                    val hRepo = app.miad.countdown.data.HealthRepository.getInstance(context)
                    val cStatus = hRepo.computeCaffeineCutoffStatus()
                    val cutoffStr = app.miad.countdown.data.HealthRepository.formatTime12(
                        cStatus.cutoffHour24, cStatus.cutoffMinute, isArabic, config.numeralStyle
                    )
                    val title = if (isArabic) "آخر كوب قهوة بعد ٣٠ دقيقة ☕" else "Caffeine Cutoff in 30 min ☕"
                    val body = if (isArabic) {
                        "ينتهي وقت الكافيين الساعة $cutoffStr لنوم أعمق وأهدأ الليلة"
                    } else {
                        "Your daily caffeine cutoff is at $cutoffStr for deeper sleep tonight"
                    }
                    receiver.showNotification(context, 7512, title, body, MainActivity.DEST_HEALTH)
                }

                CompanionAlertScheduler.KIND_MOVEMENT -> {
                    val hRepo = app.miad.countdown.data.HealthRepository.getInstance(context)
                    val daily = hRepo.readDailyState()
                    val stStr = CountdownCalculator.applyNumeralStyle(daily.steps.toString(), config.numeralStyle)
                    val goalStr = CountdownCalculator.applyNumeralStyle(daily.stepGoal.toString(), config.numeralStyle)
                    val title = if (isArabic) "حرّك جسمك ٥ دقائق 🚶" else "Quick 5-Min Walk Nudge 🚶"
                    val body = if (isArabic) {
                        "خطواتك اليوم $stStr من $goalStr · مشية قصيرة تجدّد نشاطك"
                    } else {
                        "You're at $stStr of $goalStr steps today · A short walk refreshes your energy"
                    }
                    receiver.showNotification(context, 7513, title, body, MainActivity.DEST_HEALTH)
                }

                CompanionAlertScheduler.KIND_BEDTIME -> {
                    val hCfg = app.miad.countdown.data.HealthRepository.getInstance(context).readConfig()
                    val bedStr = app.miad.countdown.data.HealthRepository.formatTime12(
                        hCfg.targetBedtimeHour, hCfg.targetBedtimeMinute, isArabic, config.numeralStyle
                    )
                    val title = if (isArabic) "استعد لنوم هادئ 🌙" else "Wind Down for Sleep 🌙"
                    val body = if (isArabic) {
                        "باقي ٣٠ دقيقة على موعد نومك ($bedStr) · خفّف الشاشات واهدأ قليلاً"
                    } else {
                        "30 minutes until your target bedtime ($bedStr) · Dim screens and unwind"
                    }
                    receiver.showNotification(context, 7511, title, body, MainActivity.DEST_HEALTH)
                }

                KIND_COUNTDOWN_TEST -> {
                    val daysStr = CountdownCalculator.formatDigits(snapshot.days, 1, config.numeralStyle)
                    val unit = CountdownCalculator.dayUnitLabel(snapshot.days, isArabic)
                    val title = if (isArabic) "تذكير ميعاد · ${config.title}" else "Miad Reminder · ${config.title}"
                    val body = if (isArabic) {
                        "باقي $daysStr $unit على موعدك · استعد لما هو قادم ✨"
                    } else {
                        "$daysStr $unit remaining until your milestone ✨"
                    }
                    receiver.showNotification(context, 7508, title, body, MainActivity.DEST_COUNTDOWN)
                }

                else -> false
            }
        }
    }
}
