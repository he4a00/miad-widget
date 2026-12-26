package app.miad.countdown.data

import android.content.Context

object ThemeQuotes {

    fun getDailyDhikr(
        context: Context,
        config: MiadConfig,
        snapshot: CountdownSnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ): DhikrItem {
        if (snapshot.isCelebrationActive) {
            return DhikrItem(
                id = "celebration",
                textAr = config.celebrationMessage,
                sourceAr = config.title,
                textEn = config.celebrationMessage,
                sourceEn = config.title,
                category = DhikrCategory.CUSTOM
            )
        }
        if (config.customQuote.isNotBlank()) {
            return DhikrItem(
                id = "fixed_custom",
                textAr = config.customQuote.trim(),
                sourceAr = if (config.isArabic) "ذِكْرٌ مُخَصَّصٌ" else "Custom",
                textEn = config.customQuote.trim(),
                sourceEn = "Custom",
                category = DhikrCategory.CUSTOM
            )
        }
        return AdhkarRepository.getInstance(context).currentDhikr(nowMillis)
    }

    fun getDailyLine(
        context: Context,
        config: MiadConfig,
        snapshot: CountdownSnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        return getDailyDhikr(context, config, snapshot, nowMillis).text(config.isArabic)
    }
}
