package app.miad.countdown.data

import java.util.Calendar

object ThemeQuotes {
    fun getDailyLine(
        config: MiadConfig,
        snapshot: CountdownSnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (config.customQuote.isNotBlank()) return config.customQuote.trim()
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val daySeed = cal.get(Calendar.DAY_OF_YEAR)

        if (snapshot.isCelebrationActive) {
            return config.celebrationMessage
        }

        val lines = if (config.isArabic) arabicLinesFor(config.theme) else englishLinesFor(config.theme)
        return lines[daySeed % lines.size]
    }

    private fun arabicLinesFor(theme: WidgetTheme): List<String> = when (theme) {
        WidgetTheme.MOONLIT_NIGHT -> listOf(
            "تحت هدوء الليل، تقترب الخطوة.",
            "كل قمر يكتمل حين يحين موعده.",
            "السكون يصنع الانتظار الأجمل."
        )
        WidgetTheme.NATURE -> listOf(
            "كل يوم يروي بداية جديدة.",
            "الأشياء الجميلة تنمو بصبر.",
            "خطوة خضراء أقرب نحو الموعد."
        )
        WidgetTheme.TACTICAL -> listOf(
            "الحالة: على المسار المحدد.",
            "انضباط يومي حتى لحظة الصفر.",
            "لا تراجع — الموعد يقترب."
        )
        WidgetTheme.JAPANESE_ZEN -> listOf(
            "شمس الغد تشرق بهدوء.",
            "كفاية أن تتقدم خطوة اليوم.",
            "البساطة جمال الانتظار."
        )
        WidgetTheme.DESERT_DUNES -> listOf(
            "بعد كل كثيب أفق جديد.",
            "الثبات يصنع الطريق وسط الرمال.",
            "السماء تتلون مع اقتراب الفجر."
        )
        WidgetTheme.DEEP_OCEAN -> listOf(
            "الموج هادئ والموعد قريب.",
            "كل مدّ يرفعنا درجة للأمام.",
            "تنفّس بعمق، رحلتك مستمرة."
        )
        else -> listOf(
            "كل يوم خطوة أقرب.",
            "الوقت يمضي لصالحك.",
            "احتفظ بالتركيز، اقترب الموعد."
        )
    }

    private fun englishLinesFor(theme: WidgetTheme): List<String> = when (theme) {
        WidgetTheme.MOONLIT_NIGHT -> listOf(
            "Quiet nights bring the moment closer.",
            "Every moon finds its full phase.",
            "Patience glows brightest after dark."
        )
        WidgetTheme.NATURE -> listOf(
            "Good things grow one day at a time.",
            "Quiet roots, steady horizon.",
            "Closer to bloom with every dawn."
        )
        WidgetTheme.TACTICAL -> listOf(
            "Status: locked on target.",
            "Steady execution until zero.",
            "Hold the line. Stay ready."
        )
        WidgetTheme.JAPANESE_ZEN -> listOf(
            "Still water reflects the dawn.",
            "One mindful step today.",
            "Serenity in every passing hour."
        )
        WidgetTheme.DESERT_DUNES -> listOf(
            "Beyond every dune waits the horizon.",
            "Warm skies, steady journey.",
            "Keep moving with the sun."
        )
        WidgetTheme.DEEP_OCEAN -> listOf(
            "The tide rises quietly each day.",
            "Calm waters ahead.",
            "Breathe deep. You're getting closer."
        )
        else -> listOf(
            "One day closer.",
            "Time is moving in your favor.",
            "Stay present until the day arrives."
        )
    }
}
