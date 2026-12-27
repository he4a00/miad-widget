package app.miad.countdown.data

import android.content.Context
import android.content.SharedPreferences
import java.util.Calendar
import kotlin.math.abs

data class QuranAyah(
    val id: String,
    val textAr: String,
    val surahAr: String,
    val surahEn: String,
    val ayahNumber: Int,
    val tafsirAr: String,
    val tafsirEn: String
) {
    fun reference(isArabic: Boolean): String =
        if (isArabic) "سورة $surahAr · آية $ayahNumber" else "Surah $surahEn · Ayah $ayahNumber"

    fun tafsir(isArabic: Boolean): String = if (isArabic) tafsirAr else tafsirEn
}

/**
 * 100% offline curated Quranic Ayah + Tafsir Al-Muyassar repository
 * with deterministic daily selection, manual shuffle, and adjustable daily notification frequency.
 */
class QuranAyahRepository private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun allAyahs(): List<QuranAyah> = BUILT_IN_AYAHS

    fun currentAyah(nowMillis: Long = System.currentTimeMillis()): QuranAyah {
        val list = BUILT_IN_AYAHS
        val daySeed = Calendar.getInstance().apply { timeInMillis = nowMillis }.let {
            it.get(Calendar.YEAR) * 400 + it.get(Calendar.DAY_OF_YEAR)
        }
        val offset = prefs.getInt(KEY_SHUFFLE_OFFSET, 0)
        val idx = abs(daySeed + offset) % list.size
        return list[idx]
    }

    fun shuffleNext(): QuranAyah {
        val nextOffset = (prefs.getInt(KEY_SHUFFLE_OFFSET, 0) + 1) % BUILT_IN_AYAHS.size
        prefs.edit().putInt(KEY_SHUFFLE_OFFSET, nextOffset).apply()
        return currentAyah()
    }

    fun nextNotificationAyah(): QuranAyah {
        val lastIdx = prefs.getInt(KEY_LAST_NOTIF_IDX, -1)
        val nextIdx = (lastIdx + 1 + (System.currentTimeMillis() % 7).toInt()) % BUILT_IN_AYAHS.size
        prefs.edit().putInt(KEY_LAST_NOTIF_IDX, nextIdx).apply()
        return BUILT_IN_AYAHS[nextIdx]
    }

    /**
     * Supported values: 0 (Off), 1, 2, 3, 5 notifications per day.
     */
    fun readDailyNotificationCount(): Int =
        prefs.getInt(KEY_DAILY_NOTIF_COUNT, 0).coerceIn(0, 5)

    fun saveDailyNotificationCount(count: Int) {
        val sanitized = when (count) {
            1, 2, 3, 5 -> count
            else -> 0
        }
        prefs.edit().putInt(KEY_DAILY_NOTIF_COUNT, sanitized).apply()
    }

    companion object {
        private const val PREFS_NAME = "miad_quran_ayah_prefs"
        private const val KEY_SHUFFLE_OFFSET = "ayah_shuffle_offset"
        private const val KEY_LAST_NOTIF_IDX = "ayah_last_notif_idx"
        private const val KEY_DAILY_NOTIF_COUNT = "ayah_daily_notif_count"

        @Volatile
        private var instance: QuranAyahRepository? = null

        fun getInstance(context: Context): QuranAyahRepository {
            return instance ?: synchronized(this) {
                instance ?: QuranAyahRepository(context.applicationContext).also { instance = it }
            }
        }

        val BUILT_IN_AYAHS: List<QuranAyah> = listOf(
            QuranAyah("q01", "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا ۝ إِنَّ مَعَ الْعُسْرِ يُسْرًا", "الشرح", "Ash-Sharh", 5,
                "بشارة ربانية بأن كل ضيق يرافقه فرج قريب، ولن يغلب عسر يسرين.",
                "With every hardship comes ease — a divine promise of near relief."),
            QuranAyah("q02", "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ", "الرعد", "Ar-Ra'd", 28,
                "سكون القلب وراحته الحقيقية في دوام ذكر الله والأُنس بقربه.",
                "Verily, in the remembrance of Allah do hearts find true rest."),
            QuranAyah("q03", "وَقَالَ رَبُّكُمُ ادْعُونِي أَسْتَجِبْ لَكُمْ", "غافر", "Ghafir", 60,
                "وعد صادق من الله بإجابة دعاء من أقبل عليه بصدق ويقين.",
                "Call upon Me; I will respond to you — a direct promise of answered prayer."),
            QuranAyah("q04", "وَإِذَا سَأَلَكَ عِبَادِي عَنِّي فَإِنِّي قَرِيبٌ ۖ أُجِيبُ دَعْوَةَ الدَّاعِ إِذَا دَعَانِ", "البقرة", "Al-Baqarah", 186,
                "الله قريب منك بلا واسطة، يسمع همسك ويجيب دعاءك حين تدعوه.",
                "Allah is near to you without intermediary, answering every sincere call."),
            QuranAyah("q05", "لَا يُكَلِّفُ اللَّهُ نَفْسًا إِلَّا وُسْعَهَا", "البقرة", "Al-Baqarah", 286,
                "من رحمة الله أنه لم يحمّلك فوق طاقتك، فما تمرّ به أنت قادر عليه بعونه.",
                "Allah does not burden a soul beyond what it can bear."),
            QuranAyah("q06", "وَمَن يَتَوَكَّلْ عَلَى اللَّهِ فَهُوَ حَسْبُهُ", "الطلاق", "At-Talaq", 3,
                "من فوّض أمره إلى الله مع الأخذ بالأسباب كفاه الله ما أهمّه.",
                "Whoever relies upon Allah — He is sufficient for them."),
            QuranAyah("q07", "وَمَن يَتَّقِ اللَّهَ يَجْعَل لَّهُ مَخْرَجًا ۝ وَيَرْزُقْهُ مِنْ حَيْثُ لَا يَحْتَسِبُ", "الطلاق", "At-Talaq", 2,
                "تقوى الله تفتح أبواب الفرج والرزق من طرق لم تكن في حسبانك.",
                "Whoever is mindful of Allah, He makes a way out and provides unexpectedly."),
            QuranAyah("q08", "فَاذْكُرُونِي أَذْكُرْكُمْ وَاشْكُرُوا لِي وَلَا تَكْفُرُونِ", "البقرة", "Al-Baqarah", 152,
                "أعظم شرف للعبد أن يذكره الله في الملأ الأعلى حين يذكره في قلبه ولسانه.",
                "Remember Me and I will remember you; be grateful and never ungrateful."),
            QuranAyah("q09", "لَئِن شَكَرْتُمْ لَأَزِيدَنَّكُمْ", "إبراهيم", "Ibrahim", 7,
                "الشكر قيد النعم الموجودة، ومفتاح الزيادة والبركة في كل خير.",
                "If you are grateful, I will surely increase you in blessing."),
            QuranAyah("q10", "وَلَسَوْفَ يُعْطِيكَ رَبُّكَ فَتَرْضَىٰ", "الضحى", "Ad-Duha", 5,
                "عطاء الله لك أوسع من توقعاتك، وسيجبر قلبك حتى ترضى وتطمئن.",
                "Your Lord is going to give you, and you will be deeply satisfied."),
            QuranAyah("q11", "مَا وَدَّعَكَ رَبُّكَ وَمَا قَلَىٰ", "الضحى", "Ad-Duha", 3,
                "لم يتركك الله ولم يهجرك في شدّتك؛ بل يربّيك برحمته ولطفه.",
                "Your Lord has neither forsaken you nor is He displeased with you."),
            QuranAyah("q12", "وَرَحْمَتِي وَسِعَتْ كُلَّ شَيْءٍ", "الأعراف", "Al-A'raf", 156,
                "رحمة الله أوسع من كل خطأ وأكبر من كل همّ، فلا تيأس أبداً.",
                "My mercy encompasses all things — never despair of His grace."),
            QuranAyah("q13", "قُلْ يَا عِبَادِيَ الَّذِينَ أَسْرَفُوا عَلَىٰ أَنفُسِهِمْ لَا تَقْنَطُوا مِن رَّحْمَةِ اللَّهِ", "الزمر", "Az-Zumar", 53,
                "نداء رحمة لكل تائب: باب المغفرة مفتوح مهما عظمت الذنوب.",
                "Do not despair of the mercy of Allah; He forgives all sins for the repentant."),
            QuranAyah("q14", "وَعَسَىٰ أَن تَكْرَهُوا شَيْئًا وَهُوَ خَيْرٌ لَّكُمْ", "البقرة", "Al-Baqarah", 216,
                "كم من أمر أحزنك ظاهره وكان في باطنه خير عظيم ساقه الله إليك.",
                "Perhaps you dislike a thing while it holds immense good for you."),
            QuranAyah("q15", "إِنَّ اللَّهَ مَعَ الصَّابِرِينَ", "البقرة", "Al-Baqarah", 153,
                "معيّة الله الخاصة بالتأييد والسكينة والنصر لأهل الصبر الجميل.",
                "Indeed, Allah is with the patient — granting strength and serenity."),
            QuranAyah("q16", "إِنَّمَا يُوَفَّى الصَّابِرُونَ أَجْرَهُم بِغَيْرِ حِسَابٍ", "الزمر", "Az-Zumar", 10,
                "أجر الصبر مفتوح بلا حدّ ولا عدّ، يفيض به الله على عباده الصابرين.",
                "The patient will be given their reward without account or limit."),
            QuranAyah("q17", "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ", "البقرة", "Al-Baqarah", 201,
                "أجمع الأدعية لخير الدنيا والآخرة، وكان أكثر دعاء النبي ﷺ.",
                "Our Lord, grant us good in this world and the Hereafter, and protect us."),
            QuranAyah("q18", "رَبَّنَا لَا تُزِغْ قُلُوبَنَا بَعْدَ إِذْ هَدَيْتَنَا وَهَبْ لَنَا مِن لَّدُنكَ رَحْمَةً", "آل عمران", "Aal-E-Imran", 8,
                "دعاء الثبات على الهداية وسؤال الرحمة الخاصة من الله الوهاب.",
                "Our Lord, let not our hearts deviate after You have guided us."),
            QuranAyah("q19", "حَسْبُنَا اللَّهُ وَنِعْمَ الْوَكِيلُ", "آل عمران", "Aal-E-Imran", 173,
                "كلمة اليقين عند الشدائد؛ تفويض كامل لمن لا يُعجزه شيء.",
                "Sufficient for us is Allah, and He is the best Disposer of affairs."),
            QuranAyah("q20", "وَلَا تَهِنُوا وَلَا تَحْزَنُوا وَأَنتُمُ الْأَعْلَوْنَ إِن كُنتُم مُّؤْمِنِينَ", "آل عمران", "Aal-E-Imran", 139,
                "لا تضعف ولا تحزن؛ قوة المؤمن في صدق إيمانه ويقينه بربه.",
                "Do not weaken and do not grieve; your strength lies in true faith."),
            QuranAyah("q21", "إِن يَنصُرْكُمُ اللَّهُ فَلَا غَالِبَ لَكُمْ", "آل عمران", "Aal-E-Imran", 160,
                "إذا كان الله معك فمن عليك؟ نصره لا يقف أمامه عائق.",
                "If Allah aids you, no one can overcome you."),
            QuranAyah("q22", "وَاصْبِرْ وَمَا صَبْرُكَ إِلَّا بِاللَّهِ", "النحل", "An-Nahl", 127,
                "اطلب القوة على الصبر من الله نفسه، فهو الذي يربط على القلوب.",
                "Be patient, and your patience is only through the help of Allah."),
            QuranAyah("q23", "إِنَّ اللَّهَ مَعَ الَّذِينَ اتَّقَوا وَّالَّذِينَ هُم مُّحْسِنُونَ", "النحل", "An-Nahl", 128,
                "من جمع بين التقوى والإحسان إلى الخلق نال معيّة الله وحفظه.",
                "Allah is with those who are mindful of Him and do good to others."),
            QuranAyah("q24", "قُلْ إِنَّ صَلَاتِي وَنُسُكِي وَمَحْيَايَ وَمَمَاتِي لِلَّهِ رَبِّ الْعَالَمِينَ", "الأنعام", "Al-An'am", 162,
                "إخلاص الحياة كلها لله يحوّل كل لحظة وعمل إلى عبادة وقُربة.",
                "My prayer, my sacrifice, my life, and my death are all for Allah."),
            QuranAyah("q25", "رَبِّ اشْرَحْ لِي صَدْرِي ۝ وَيَسِّرْ لِي أَمْرِي", "طه", "Taha", 25,
                "دعاء موسى عليه السلام لانشراح الصدر وتيسير المهام الصعبة.",
                "My Lord, expand for me my chest and ease for me my task."),
            QuranAyah("q26", "لَا تَخَفْ وَلَا تَحْزَنْ ۖ إِنَّا مُنَجُّوكَ", "العنكبوت", "Al-Ankabut", 33,
                "رسالة طمأنينة إلهية تبدد الخوف من المستقبل والحزن على الماضي.",
                "Fear not and grieve not — divine reassurance for a tranquil heart."),
            QuranAyah("q27", "لَا تَحْزَنْ إِنَّ اللَّهَ مَعَنَا", "التوبة", "At-Tawbah", 40,
                "أعظم مواساة في لحظات الضيق: استشعار أن الله معنا يرانا ويحفظنا.",
                "Do not grieve; indeed, Allah is with us."),
            QuranAyah("q28", "رَبِّ إِنِّي لِمَا أَنزَلْتَ إِلَيَّ مِنْ خَيْرٍ فَقِيرٌ", "القصص", "Al-Qasas", 24,
                "دعاء الافتقار الصادق إلى الله، فما إن دعا به موسى حتى جاءه الفرج والرزق.",
                "My Lord, indeed I am in need of whatever good You send down to me."),
            QuranAyah("q29", "لَّا إِلَٰهَ إِلَّا أَنتَ سُبْحَانَكَ إِنِّي كُنتُ مِنَ الظَّالِمِينَ", "الأنبياء", "Al-Anbiya", 87,
                "دعوة ذي النون؛ ما دعا بها مسلم في كرب إلا فرّج الله عنه.",
                "There is no deity except You; exalted are You — the supplication of relief."),
            QuranAyah("q30", "وَنُيَسِّرُكَ لِلْيُسْرَىٰ", "الأعلى", "Al-A'la", 8,
                "تيسير الله لعبده في شؤونه كلها نحو الطريق الأسهل والأبرك.",
                "We will ease you toward ease in all your affairs."),
            QuranAyah("q31", "إِنَّ اللَّهَ لَطِيفٌ بِعِبَادِهِ", "الشورى", "Ash-Shura", 19,
                "يدبّر الله لك الخير من طرق خفية لطيفة لا تخطر لك على بال.",
                "Allah is Subtle and Kind to His servants in ways unseen."),
            QuranAyah("q32", "وَهُوَ مَعَكُمْ أَيْنَ مَا كُنتُمْ", "الحديد", "Al-Hadid", 4,
                "أنس دائم بأنك لست وحدك في أي مكان أو حال؛ الله معك بعلمه وحفظه.",
                "He is with you wherever you are."),
            QuranAyah("q33", "أَلَيْسَ اللَّهُ بِكَافٍ عَبْدَهُ", "الزمر", "Az-Zumar", 36,
                "بلى! الله يكفيك كل خوف وكل همّ إذا صدقت الاعتماد عليه.",
                "Is not Allah sufficient for His servant?"),
            QuranAyah("q34", "وَلَا تَيْأَسُوا مِن رَّوْحِ اللَّهِ", "يوسف", "Yusuf", 87,
                "فرج الله ورحمته أقرب مما تظن، فالمؤمن لا يعرف اليأس.",
                "Never despair of relief and mercy from Allah."),
            QuranAyah("q35", "فَاللَّهُ خَيْرٌ حَافِظًا ۖ وَهُوَ أَرْحَمُ الرَّاحِمِينَ", "يوسف", "Yusuf", 64,
                "استودع الله نفسك وأهلك وكل ما تحب، فهو خير حافظ.",
                "Allah is the best Guardian, and He is the Most Merciful."),
            QuranAyah("q36", "إِنَّمَا أَشْكُو بَثِّي وَحُزْنِي إِلَى اللَّهِ", "يوسف", "Yusuf", 86,
                "ارفع شكواك إلى الله وحده، فهو الوحيد القادر على تبديل حزنك فرحاً.",
                "I only complain of my suffering and my grief to Allah."),
            QuranAyah("q37", "وَقُل رَّبِّ زِدْنِي عِلْمًا", "طه", "Taha", 114,
                "أشرف ما يطلبه الإنسان زيادةً هو العلم النافع الذي يرفع قدره.",
                "Say: My Lord, increase me in beneficial knowledge."),
            QuranAyah("q38", "رَبِّ اجْعَلْنِي مُقِيمَ الصَّلَاةِ وَمِن ذُرِّيَّتِي", "إبراهيم", "Ibrahim", 40,
                "دعاء إبراهيم عليه السلام بالمحافظة على الصلاة وبركتها في الأهل.",
                "My Lord, make me an establisher of prayer, and from my descendants."),
            QuranAyah("q39", "رَبَّنَا هَبْ لَنَا مِنْ أَزْوَاجِنَا وَذُرِّيَّاتِنَا قُرَّةَ أَعْيُنٍ", "الفرقان", "Al-Furqan", 74,
                "سؤال الله السكينة والبركة وصلاح الأحبة والبيت.",
                "Our Lord, grant us comfort of our eyes in our families."),
            QuranAyah("q40", "وَاسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ", "البقرة", "Al-Baqarah", 45,
                "الصبر والصلاة هما أقوى زاد يثبّت قلبك أمام تحديات اليوم.",
                "Seek help through patience and prayer."),
            QuranAyah("q41", "إِنَّ الصَّلَاةَ تَنْهَىٰ عَنِ الْفَحْشَاءِ وَالْمُنكَرِ ۗ وَلَذِكْرُ اللَّهِ أَكْبَرُ", "العنكبوت", "Al-Ankabut", 45,
                "الصلاة الخاشعة تُطهّر القلب وتُصلح السلوك وتملأ اليوم بركة.",
                "Prayer restrains from wrongdoing, and remembrance of Allah is greatest."),
            QuranAyah("q42", "وَسَارِعُوا إِلَىٰ مَغْفِرَةٍ مِّن رَّبِّكُمْ وَجَنَّةٍ عَرْضُهَا السَّمَاوَاتُ وَالْأَرْضُ", "آل عمران", "Aal-E-Imran", 133,
                "بادر إلى الخير والتوبة ولا تؤجّل، فالجزاء جنة واسعة ورحمة قريبة.",
                "Hasten to forgiveness from your Lord and a Paradise vast as the heavens."),
            QuranAyah("q43", "فَمَن يَعْمَلْ مِثْقَالَ ذَرَّةٍ خَيْرًا يَرَهُ", "الزلزلة", "Az-Zalzalah", 7,
                "لا تحقرنّ من المعروف شيئاً؛ كل ابتسامة وذكر وعمل صالح محفوظ عند الله.",
                "Whoever does an atom's weight of good will see it."),
            QuranAyah("q44", "وَمَا تُقَدِّمُوا لِأَنفُسِكُم مِّنْ خَيْرٍ تَجِدُوهُ عِندَ اللَّهِ", "البقرة", "Al-Baqarah", 110,
                "كل خير تقدّمه اليوم هو رصيد باقٍ تجده مضاعفاً عند الله.",
                "Whatever good you put forward for yourselves, you will find it with Allah."),
            QuranAyah("q45", "إِنَّ الَّذِينَ آمَنُوا وَعَمِلُوا الصَّالِحَاتِ سَيَجْعَلُ لَهُمُ الرَّحْمَٰنُ وُدًّا", "مريم", "Maryam", 96,
                "يقذف الله المحبة والقبول في قلوب الخلق لأهل الصلاح والصدق.",
                "For those who believe and do good, the Most Merciful will appoint affection."),
            QuranAyah("q46", "وَتَزَوَّدُوا فَإِنَّ خَيْرَ الزَّادِ التَّقْوَىٰ", "البقرة", "Al-Baqarah", 197,
                "أفضل ما تتزوّد به في رحلة الحياة هو قلب يتقي الله ويراقبه.",
                "Take provisions, and indeed the best provision is mindfulness of Allah."),
            QuranAyah("q47", "يَا أَيُّهَا الَّذِينَ آمَنُوا اذْكُرُوا اللَّهَ ذِكْرًا كَثِيرًا ۝ وَسَبِّحُوهُ بُكْرَةً وَأَصِيلًا", "الأحزاب", "Al-Ahzab", 41,
                "دوام الذكر صباحاً ومساءً يحفظ القلب حيّاً مطمئناً طوال اليوم.",
                "Remember Allah often and glorify Him morning and evening."),
            QuranAyah("q48", "إِنَّ اللَّهَ وَمَلَائِكَتَهُ يُصَلُّونَ عَلَى النَّبِيِّ ۚ يَا أَيُّهَا الَّذِينَ آمَنُوا صَلُّوا عَلَيْهِ وَسَلِّمُوا تَسْلِيمًا", "الأحزاب", "Al-Ahzab", 56,
                "الصلاة على النبي ﷺ تفرّج الهمّ وتكفي الكرب وترفع الدرجات.",
                "Send blessings and peace upon the Prophet ﷺ — a source of relief and grace."),
            QuranAyah("q49", "وَقُلِ الْحَمْدُ لِلَّهِ", "الإسراء", "Al-Isra", 111,
                "الحمد لله في السراء والضراء يملأ النفس رضا وبركة.",
                "Say: All praise is due to Allah — gratitude fills the heart with peace."),
            QuranAyah("q50", "وَلَا تَنسَ نَصِيبَكَ مِنَ الدُّنْيَا ۖ وَأَحْسِن كَمَا أَحْسَنَ اللَّهُ إِلَيْكَ", "القصص", "Al-Qasas", 77,
                "التوازن الجميل: اسعَ لآخرتك، وتمتّع بالحلال، وأحسن إلى الناس.",
                "Do not forget your share of this world, and do good as Allah has done good to you."),
            QuranAyah("q51", "إِنَّ رَبِّي قَرِيبٌ مُّجِيبٌ", "هود", "Hud", 61,
                "استغفره وأقبل عليه، فإنه قريب يسمعك ويجيب سؤالك.",
                "Indeed, my Lord is Near and Responsive."),
            QuranAyah("q52", "سَيَجْعَلُ اللَّهُ بَعْدَ عُسْرٍ يُسْرًا", "الطلاق", "At-Talaq", 7,
                "مهما طال الضيق فبعده يسر محتوم من عند الله الكريم.",
                "Allah will bring about, after hardship, ease."),
            QuranAyah("q53", "وَمَا تَوْفِيقِي إِلَّا بِاللَّهِ ۚ عَلَيْهِ تَوَكَّلْتُ وَإِلَيْهِ أُنِيبُ", "هود", "Hud", 88,
                "كل نجاح وتوفيق هو محض فضل من الله؛ فتوكل عليه في كل خطوة.",
                "My success is not but through Allah; upon Him I rely and to Him I turn."),
            QuranAyah("q54", "رَبِّ أَوْزِعْنِي أَنْ أَشْكُرَ نِعْمَتَكَ الَّتِي أَنْعَمْتَ عَلَيَّ", "النمل", "An-Naml", 19,
                "دعاء سليمان عليه السلام بالتوفيق لشكر النعم والعمل الصالح.",
                "My Lord, enable me to be grateful for Your favor bestowed upon me."),
            QuranAyah("q55", "وَمَن يُؤْمِن بِاللَّهِ يَهْدِ قَلْبَهُ", "التغابن", "At-Taghabun", 11,
                "الإيمان الصادق يرزق القلب هداية وسكينة ورضا عند كل قضاء.",
                "Whoever believes in Allah — He will guide their heart to peace."),
            QuranAyah("q56", "إِنَّ اللَّهَ يُحِبُّ الْمُتَوَكِّلِينَ", "آل عمران", "Aal-E-Imran", 159,
                "شرف عظيم: أن يحبك الله لأنك اعتمدت عليه وفوّضت أمرك إليه.",
                "Indeed, Allah loves those who place their trust in Him."),
            QuranAyah("q57", "إِنَّ اللَّهَ يُحِبُّ الْمُحْسِنِينَ", "البقرة", "Al-Baqarah", 195,
                "الإحسان في العمل والقول والمعاملة يورث محبة الله ورضاه.",
                "Indeed, Allah loves the doers of excellence and kindness."),
            QuranAyah("q58", "رَبَّنَا أَفْرِغْ عَلَيْنَا صَبْرًا وَثَبِّتْ أَقْدَامَنَا", "البقرة", "Al-Baqarah", 250,
                "دعاء بسكب الصبر في القلب والثبات عند الشدائد.",
                "Our Lord, pour upon us patience and plant firmly our feet."),
            QuranAyah("q59", "وَالَّذِينَ جَاهَدُوا فِينَا لَنَهْدِيَنَّهُمْ سُبُلَنَا", "العنكبوت", "Al-Ankabut", 69,
                "كل خطوة صادقة تخطوها نحو الله يفتح لك بها سبلاً من الهداية والتوفيق.",
                "Those who strive for Us — We will surely guide them to Our ways."),
            QuranAyah("q60", "رَبَّنَا تَقَبَّلْ مِنَّا ۖ إِنَّكَ أَنتَ السَّمِيعُ الْعَلِيمُ", "البقرة", "Al-Baqarah", 127,
                "دعاء القبول في ختام كل عمل صالح؛ فالعبرة بقبول الله للأعمال.",
                "Our Lord, accept this from us — indeed, You are the All-Hearing, All-Knowing.")
        )
    }
}
