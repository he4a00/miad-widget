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
        if (intent.action == CompanionAlertScheduler.ACTION_STOP_ADHAN) {
            app.miad.countdown.widget.AdhanPlayer.stop()
            val notifId = intent.getIntExtra("stop_notif_id", -1)
            if (notifId > 0) {
                runCatching { NotificationManagerCompat.from(context).cancel(notifId) }
            }
            return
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
                val notifId = 7300 + ((System.currentTimeMillis() / 1000L) % 50L).toInt()
                showNotification(context, notifId, title, body, MainActivity.DEST_ADHKAR)
            }

            CompanionAlertScheduler.KIND_QURAN_WIRD -> {
                val qRepo = app.miad.countdown.data.QuranRepository.getInstance(context)
                if (!qRepo.isWirdCompletedToday()) {
                    val bm = qRepo.readBookmark()
                    val title = if (isArabic) "لا تنسَ وردك اليوم 📖" else "Daily Quran Wird 📖"
                    val body = if (isArabic) {
                        "توقفت عند ${bm.surahNameAr} · آية ${bm.ayahNumber}"
                    } else {
                        "Resume at ${bm.surahNameEn} · Ayah ${bm.ayahNumber}"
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
                    showNotification(context, 7420, title, body, MainActivity.DEST_HADITH, extraHadithId = hadith.id)
                }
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
        extraHadithId: Int = 0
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
            return CompanionAlertReceiver().showNotification(
                context,
                7399,
                title,
                body,
                MainActivity.DEST_ADHKAR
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
            return CompanionAlertReceiver().showNotification(
                context,
                7421,
                title,
                body,
                MainActivity.DEST_HADITH,
                extraHadithId = hadith.id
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
                    val title = if (isArabic) "لا تنسَ وردك اليوم 📖" else "Daily Quran Wird 📖"
                    val body = if (isArabic) {
                        "توقفت عند ${bm.surahNameAr} · آية ${bm.ayahNumber} (ص ${bm.page})"
                    } else {
                        "Resume at ${bm.surahNameEn} · Ayah ${bm.ayahNumber} (p.${bm.page})"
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
