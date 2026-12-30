# Miad (`ميعاد`) — Release Notes

## v25.2.0 (2026-12-30) — Uniform Notification Font Sizing (Collapsed & Expanded)
- **Fixed Shrunk Collapsed & Oversized Expanded Notifications:** Matched the rendered notification bitmap width dynamically to One UI / Android's real content column (`~280–320dp`) and used a crisp 1-line collapsed preview (`maxBodyLines = 1`) with identical IBM Plex Sans Arabic typography (`15.0sp` title / `13.4sp` body) across both collapsed and expanded states — eliminating tiny scaled-down 2-line collapsed alerts and zoomed-in expanded cards.

## v25.1.0 (2026-12-29) — Redesigned Editorial Hijri Calendar
- **Borderless, Uncluttered Calendar Grid:** Removed the heavy calculator-keypad boxes from regular days so the grid breathes; only Selected Day (solid accent pill), Today (crisp accent ring), Islamic Occasions (gold wash), and Miad Events (sky-blue wash) stand out clearly.
- **Zero Confusion Between Hijri & Gregorian:** Centered Hero Hijri Month header (`رجب ١٤٤٨ هـ`) with unified Arabic numerals on the Gregorian span below, clear color-coded hierarchy (large crisp white Hijri day on top, subtle sky-blue Gregorian day below, plus an explicit mini key), readable Arabic weekday names (`سبت · أحد · اثن · ثلا · أرب · خمي · جمع`), and a subtle emerald bar for White Days (`١٣–١٥`) instead of green-dot clutter across 11 days.
- **Unified Selected Day & Monthly Highlights Card:** Merged the two bottom boxes into one cohesive glass card.

## v25.0.0 (2026-12-29) — Polish Wave 3: Recurring Countdowns & 1-Tap Multi-City Weather Switcher
- **Recurring Annual & Monthly Countdowns (`شهري ↻` / `سنوي ↻`):** Added a clean 3-pill recurrence selector (`مرة واحدة | شهري ↻ | سنوي ↻`) when creating a Miad countdown so birthdays, anniversaries, and monthly milestones automatically roll forward to the next occurrence once reached (synced across widgets, Hijri Calendar, and JSON Backup).
- **1-Tap Multi-City Quick Switcher on Weather:** Tap the top city pill (`▾`) on the Weather screen to pin favorite cities (quick-add presets or live search), remove extra cities, and switch between saved cities in 1 tap right from the Weather header.
- **Codebase Hygiene:** Updated deprecated dock icons to `Icons.AutoMirrored.Rounded.*` for a cleaner build.

## v24.0.0 (2026-12-29) — Polish Wave 2: Calm 4-Block Weather & 6-Widget Visual Unification
- **Calm 4-Block Weather Redesign:** Reduced Weather from 9 stacked vertical cards into 4 spacious, scannable blocks (**Hero + unified Daily Tip card**, **24h Curve**, **7-Day Forecast**, and a **compact Humidity/UV/AQI/Wind Glance Strip**), with **Live Radar Map, Sky Moments, Sun & Moon Arc, and full 2×3 Metrics** neatly accessible in 1 tap.
- **Home-Screen Widget Suite Unification:**
  - Fixed the English LTR top-left overlap bug in **Daily Hadith (`4×2`)** widget where `"HADITH OF THE DAY"` collided with `"↻ Next"`.
  - Unified **Daily Hadith** and **Quran Wird** widgets with the rest of the suite: cached IBM Plex Sans Arabic fonts, `glassOpacity` & `applyDaylightTint` support, luminous gradient hairline borders, `TextUtils.ellipsize` protection on narrow widths, and consistent numeral styling.

## v23.0.0 (2026-12-29) — Polish Wave 1: Design Tokens, Unified Alerts Center & Smoothness
- **Calm Luxury Glass Design System (`MiadDesignTokens`):** Unified horizontal gutters (`18dp`), dock bottom clearance (`96dp`), snappy `220ms` tab cross-fade transitions, and 100% localized Arabic/English labels (`الأشعة فوق البنفسجية`, `هكتوباسكال`, `"Saved"`).
- **Cleaned Global Settings & Unified Notification Center:** Removed the duplicate legacy Backup & Restore section (keeping only the full `MiadBackupManager`) and unified **Quran Wird, Friday Al-Kahf, Daily Hadith, and Daily Ayah frequency** controls directly inside the central Alerts panel.
- **Frame-Rate & Smoothness Optimizations:** Pre-allocated `Paint`/`TextPaint`/`Rect`/`Path` objects and memoized widest-line glyph measurement in **Mushaf Reader**, **Qibla Compass**, and **Weather Hourly Curve**, plus memoized `SimpleDateFormat` in **Nightstand** and **Hijri Calendar**.

## v22.2.0 (2026-12-29) — Back to Focused & Calm Miad
- **Removed Health (`صحتي`) Section:** Removed the Health tab, Health widget, and Health reminders to keep Miad focused, lightweight, and uncluttered.
- **Restored Classic 5-Icon Dock:** Back to **`ميعاد` · `الطقس` · `الصلاة` · `القرآن` · `أذكار`** (with `الأذكار | الحديث` inside the 5th tab) and the 6 core home-screen widgets.

## v21.1.0 (2026-12-28) — Crystal-Clear Hijri Calendar Events & Monthly Highlights
- **Unmistakable Event Visibility in Hijri Calendar:** Upgraded day cells to `52dp` height with distinct tinted backgrounds & colored borders (Gold for Islamic occasions, Sky Blue for your Miad countdown dates, Emerald for White Days `١٣–١٥`) and larger `6dp` indicator dots so events never clip or blend in.
- **Tappable Monthly Highlights List (`مناسبات ومواعيد هذا الشهر`):** Lists every Islamic occasion and personal Miad event in the current month right below the calendar; tap any highlight to jump straight to that day.

## v21.0.0 (2026-12-28) — Interactive Hijri Calendar, Ramadan Companion Mode, 1-Tap Widget Prayer Check-In & Ramadan Gold Theme
- **Interactive Hijri & Gregorian Monthly Calendar:** Tap the Hijri date on either the **Prayer** or **Focus** screen to open a full monthly Hijri + Gregorian calendar showing **White Days (`١٣–١٥` هـ)**, **Mon/Thu Sunnah fasting**, **Islamic occasions**, and **your personal Miad countdown events** with zero extra clutter.
- **Ramadan Companion Mode (`وضع رمضان 🌙`):** Auto-activates during Ramadan (respecting your Hijri offset `-2..+2`) + an anytime **"معاينة وضع رمضان"** preview toggle in Global Settings (`⚙`), featuring a live **Iftar/Suhoor countdown**, daily **Taraweeh/Qiyam** check-in, **30-Juz Ramadan Khatma** checklist, and **Last 10 Nights (`العشر الأواخر`)** tracker (all synced to your 1-Tap JSON Backup).
- **1-Tap Home-Screen Prayer Check-In (`✓ X/5`):** Added a quiet clickable check-in pill right on the **Today Glance (`4×2`)** home-screen widget to log your current prayer and update your `5/5` & `🔥` streak live without opening the app.
- **New `رمضان الذهبي` (Ramadan Gold) Theme + Refined `ألوان الخلفية` (Material You) Theme:** Selectable in Studio Themes across all 6 widgets and every screen.

## v20.0.0 (2026-12-28) — Streaks & Statistics (`السلاسل والإحصائيات`) Across All Sections
- **Offline Streaks & Statistics Engine (5 Tracks):** Automatically tracks **Quran Wird**, **5/5 Daily Prayers**, **Adhkar & Tasbih**, **Hadith & Sunnah**, and your unified **Overall Companion Streak**, with **1 automatic weekly Grace Day (`يوم راحة`)** per track so a single busy day never wipes out a long streak — and full inclusion in **1-Tap JSON Backup & Restore**.
- **Clean Inline `🔥` Pill + Rich Per-Section Stats Sheet:** Every section header features a compact `🔥` streak pill that opens a dedicated Stats Sheet with Hero Streak (Current · Best · Grace Day status), a **30-day activity grid**, tailored **2×2 section totals**, the **Overall Companion Streak** overview, and a 1-tap **Share Progress Card** (IBM Plex Sans Arabic PNG).
- **Home-Screen Widget `🔥` Badges & Opt-In Streak-Saver Nudge:** Subtle `🔥` streak badges appear on the **Quran Wird (`4×2`)** and **Today Glance (`4×2`)** widgets when active, plus an optional **10:30 PM Streak-Saver reminder** (and 1-tap Test button) that only fires if your streak is `≥ 2` days and you haven't logged today.

## v19.0.0 (2026-12-28) — Notification Polish & Quick Actions, Moving Wird Ribbon, Hadith/Ayah Notes, Custom Milestones & 1-Tap Backup
- **Notification Polish & Quick Actions:** Removed the duplicate right-hand One UI icon for full text width, tuned IBM Plex Sans Arabic to the sweet-spot size (`16.5sp` / `14.2sp`), fixed Arabic/number BiDi line wrapping, and added **`نسخ` (Copy)** and **`حفظ ★` (Save to Favorites)** action buttons directly inside Daily Hadith & Daily Ayah notifications.
- **Single Moving `فاصل الورد` Ribbon + Separate Starred Ayahs & Notes:** Tapping the crimson ribbon on a new Mushaf page automatically moves `فاصل الورد` off the previous page (just like a physical Mushaf), while Starred Ayahs stay separate — plus a quiet personal reflection note (`ملاحظة / تدبّر`) inside Tafsir Al-Muyassar.
- **Hadith Reading Progress & Personal Notes:** Track read progress on both **40 Nawawi (`١٢/٤٢`)** and all **20 Riyad as-Salihin chapters**, with a 1-tap **"تمت القراءة ✓"** toggle and collapsible personal reflection note inside the Hadith reader.
- **Flexible Countdown Milestones:** Multi-select chip row (`60d · 30d · 14d · 7d · 3d · 1d · On arrival`) plus custom day input (`1–365`) scheduled automatically, with synced Today Glance refresh on widget event cycling.
- **1-Tap Backup & Restore (`نسخ احتياطي واستعادة`):** Export all Miad settings, events, Mushaf bookmark/ribbon/notes, Hadith progress/favorites/notes, custom Adhkar, and 30-day heatmap via **Save File** or **Share Sheet**, and restore anytime with preview & confirmation inside Global Settings (`⚙`).

## v18.1.0 (2026-12-28) — Larger Notification Text, Clean Adhkar|Hadith Switcher, Adaptive Wird Time & Test All Alerts
- **Larger, Crisper Notification Text:** Matched the custom IBM Plex Sans Arabic notification canvas to Android's true notification slot width (`242dp` instead of downscaled `300dp`) and increased title/body font sizes (`20sp` / `17.5sp`) so every heads-up and expanded alert reads comfortably.
- **Zero-Overlap `الأذكار | الحديث` Switcher:** Placed the segmented switcher in its own dedicated top header strip above both `AdhkarScreen` and `HadithScreen`, eliminating any overlap with titles or action buttons.
- **Smart Adaptive Quran Wird Reminder:** Automatically remembers the exact time you finish reading or complete your Wird each day and schedules tomorrow's reminder for that same time (displaying the synced time inside Quran Wird settings).
- **1-Tap Test Notifications for All Reminders:** Added instant **Test** buttons for all 10 reminder types (**Morning · Evening · Prayer · Pre-Prayer · Fasting · Daily Ayah · Quran Wird · Friday Al-Kahf · Daily Hadith · Countdown Milestone**) in the Studio Alerts tab plus inline Test buttons in Quran Wird settings.

## v18.0.0 (2026-12-28) — Complete Offline Hadith Library (`الحديث والسنّة`) & Daily Hadith Widget
- **100% Offline Hadith Library (1,938 Hadiths):** Complete **Al-Arba'un An-Nawawiyyah (42 Hadiths)** and **Riyad as-Salihin (1,896 Hadiths across 20 Chapters)** bundled offline with voweled Arabic text plus English narrator & translation.
- **Unified 5th Tab (`الأذكار | الحديث`):** Keeps the floating glass dock clean and uncrowded at 5 icons, with a sleek top segmented pill switching seamlessly between **Adhkar** and **Hadith**.
- **Hadith of the Day, Offline Search & Focused Reader:** Daily hero card (read, shuffle, bookmark, share poster card), instant offline search across all 1,938 hadiths, quiet topic filters (**Heart · Manners · Provision · Patience · Dhikr · Family**), and a clean reader (`A− / A+`, `EN` translation toggle, favorite, copy, and poster card share).
- **6th Home Screen Widget (`حديث اليوم · 4×2`) & Daily Reminder:** Pin a live **Daily Hadith** widget (with 1-tap shuffle & tap-to-open reader) styled via its own Studio scope, plus an optional 1:00 PM Daily Hadith notification.

## v17.1.0 (2026-12-28) — Prayer-Time Weather, 5-Prayer Check-In, App Shortcuts & Quiet Weather Signals
- **Prayer-Time Weather & 5-Prayer Check-In:** Subtle temperature + weather icon beside every prayer time, plus 1-tap prayer check-in with a compact `5/5` counter synced directly to the 30-day heatmap.
- **Long-Press App Icon Shortcuts:** Jump straight to **Resume Mushaf**, **Adhkar Now**, or **Qibla Compass** in 1 gesture from your home screen.
- **Optional Silent Ongoing Next-Prayer Glance:** Off by default (toggle in Prayer Alerts); displays next prayer + countdown silently on your lock screen & status bar.
- **Quiet Practical Weather Signals:** A single calm advisory line on the Weather screen that only appears when a real threshold triggers (evening drop `≥ 5°C`, wind `≥ 30 km/h`, rain `≥ 40%`, or heat `≥ 35°C`).

## v17.0.0 (2026-12-28) — Quran Audio Recitation, Smart Adhan, Hijri Companion & 1-Tap Self-Updater
- **Full Quran Audio Recitation on the 15-Line Mushaf:** 5 renowned reciters (**Alafasy · Al-Husary · Al-Minshawi · Abdul Basit · As-Sudais**), live emerald ayah highlighting, automatic page turning, background foreground playback with lock-screen media controls, per-ayah caching + 1-tap offline Surah download, memorization repeat (`1× · 2× · 3× · 5× · ∞`), playback speed (`0.75×..1.5×`), and sleep timer (`15 / 30 / 60m / End of Surah`).
- **Bundled Offline Adhan & Pre-Prayer Reminders:** Short Makkah / Madinah Adhan & Calm Chime built right into the app (respecting phone Silent/Vibrate mode), Stop Adhan button in notifications, Test Sound button, and configurable pre-prayer reminders (`5 / 10 / 15 min`) with per-prayer toggles.
- **Hijri Moon-Sighting Offset, Sunnah Fasting & Islamic Presets:** Adjust Hijri date (`-2..+2 days`), evening reminders for Monday/Thursday & White Days (`13–15` Hijri), and 1-tap countdown presets for **Ramadan, Eid al-Fitr, Day of Arafah, and Eid al-Adha**.
- **1-Tap In-App Self-Updater:** Downloads updates right inside Miad with a live `MB / %` progress bar and opens Android's native installer directly via `FileProvider`.

## v16.4.0 (2026-12-28) — Auto Release Notes & Live Update Pop-Ups
- **Automatic Post-Update Release Notes Pop-Up (`ما الجديد في ميعاد`):** Automatically welcomes you once after every update with a clean Obsidian & Gold summary of what changed.
- **Automatic Update Available Pop-Up (`تحديث جديد متاح`):** Silently checks GitHub on launch and pops up a clean notification dialog with live release notes and a 1-tap **Download Update** button whenever a newer version is published (with a smart 12-hour "Later" cooldown).

## v16.3.0 (2026-12-28) — New Calligraphy Icon, Luxury Splash & Heads-Up Notifications
- **New Obsidian & Gold Calligraphy App Icon:** Custom Arabic calligraphy «ميعاد» with a delicate golden crescent on deep midnight obsidian, complete with adaptive foreground, all mipmap densities, and themed monochrome icon.
- **Refined Luxury Splash Screen:** Soft radial golden halo glow, animated scale/fade entrance of the new calligraphy icon, and **IBM Plex Sans Arabic** «ميعاد · رفيق يومك» branding.
- **Live Heads-Up Pop-Up Notifications:** Upgraded all notification channels (`_v2`) to `IMPORTANCE_HIGH` with sound, gentle vibration, and lockscreen visibility so alerts pop up cleanly in front of you instead of hiding silently in the shade (old silent channels are migrated automatically).
- **Larger Notification Font & Icon:** Increased IBM Plex Sans Arabic notification typography (`17sp` title / `14.8sp` body), added a crisp rounded-gold large app icon, and replaced the small status badge with a bold full-bleed crescent silhouette (`ic_stat_miad`).

## v16.2.0 (2026-12-28) — Authentic King Fahd 15-Line Madinah Mushaf (Ayah Style)
- **Official 15-Line King Fahd Complex Madinah Mushaf:** Every page (1–604) now renders with authentic **QCF V1 (Uthman Taha calligraphy)**, exact 15-line page layout (and ornate framed 8-line opening pages for Al-Fatiha & Al-Baqarah), calligraphic **Thuluth Surah Cartouche Headers**, and authentic **King Fahd Basmala** — matching dedicated apps like Ayah.
- **Smart Local Cache + 1-Tap Offline Pack:** Keeps the APK light (~4 MB). Pages 1 & 2 work offline immediately; every other page downloads automatically (~100 KB), caches permanently, prefetches adjacent pages silently, plus a 1-tap **"تحميل المصحف كاملاً للأوفلاين (٦٠٤ صفحة)"** downloader.
- **True Arabic Book Swiping & 4 Ayah Themes:** Natural right-to-left Mushaf page turns (swipe right for next page), plus **Mushaf Paper · Warm Sepia · Calm Dark · Pure OLED**.
- **Ayah-App Touches:** Tap any ayah to highlight it seamlessly across lines with a compact floating quick bar (**Tafsir Al-Muyassar · Bookmark · Copy · Share**), classic crimson **Bookmark Ribbon**, **Multiple Bookmarks**, **Quick Jump Index (Surah / Juz / Page)**, auto-save last page, and automatic **Keep Screen On** while reading.

## v16.1.0 (2026-12-28) — Authentic 604-Page Mushaf & Quran Studio
- **True 604-Page Paginated Mushaf Reader:** Swipe page-by-page across the complete Mushaf in authentic **Amiri Regular** calligraphic script with justified continuous flow, inline ayah markers (`۝١`), delicate Surah header frames, and duplicate Bismillah prefix stripped from ayah 1.
- **Distraction-Free Full-Screen Reading:** The bottom 5-tab dock automatically hides while reading. Tap the page to reveal minimal controls (`Back`, `A− / A+`, **Theme / Warm Sepia / Pure OLED**, **Page Jump 1–604 slider**, and Bookmark page).
- **Dedicated Quran Studio (`القرآن والورد`):** Tap the new Edit (`✎`) button in the Quran top bar to customize your **ورد القرآن · 4×2** widget theme, see a live preview, and pin it directly to your home screen.

## v16.0.0 (2026-12-28) — Quran Reader & Daily Wird (`القرآن`)
- **5th Bottom Tab (`القرآن`):** Dedicated standalone Quran category in the floating glass dock with a balanced 5-tab layout.
- **100% Offline Full Quran + Tafsir Al-Muyassar:** All 114 Surahs (6,236 Ayahs) + full Arabic Tafsir Al-Muyassar bundled right inside the APK in compact gzipped format (~814 KB total!).
- **Serene Surah Reader:** IBM Plex Sans Arabic typography, persistent `A− / A+` font size, 3 reader modes (**Theme · Warm Sepia Paper · Pure OLED Black**), and tap-any-ayah action sheet (**Bookmark · Tafsir Al-Muyassar · Copy · Share Poster Card**).
- **Daily Wird & Khatma Planner:** Tracks last stop point, Khatma completion %, estimated days left, 1-tap `أتممت وردي` synced with the 30-day heatmap, Friday Surah Al-Kahf banner, and full offline Ayah text search.
- **New 5th Home Screen Widget (`ورد القرآن اليومي` 4×2):** Shows Khatma progress bar, last bookmarked Surah/Ayah, and 1-tap Resume Reading.
- **Gentle Reminders:** Optional daily unread Wird nudge (9:00 PM) and Friday Surah Al-Kahf reminder (10:00 AM).

## v15.0.0 (2026-12-27) — Daily Living Companion
- **OLED StandBy / Nightstand Mode (`وضع السكون الليلي`):** Full-screen true-black (`#000000`) bedside display with subtle burn-in pixel drift, large IBM Plex clock, live Next Prayer, active Countdown, Today's Intention, and zero-bloat procedural **Ambient Soundscapes** (Soft Rain, Night Wind, Warm Brown Noise).
- **Daily 1-Line Intention (`نية / تركيز اليوم`):** One calm daily priority pill on the Countdown screen that resets automatically at midnight and mirrors into OLED StandBy.
- **Prayer Daily Windows (`الضحى والثلث الأخير`):** Automatic **Duha start** and **Last Third of the Night** times for your exact city.
- **Weather Smart "Best Window Today" (`أفضل وقت للخروج`):** Offline hourly analyzer highlighting the most comfortable window to go outdoors today.
- **Fatima Tasbih Cycle & Monthly Reflection Card:** Auto-advancing Tasbih phrases (`سبحان الله` → `الحمد لله` → `الله أكبر` → `تمام المائة`) and 1-tap shareable **Monthly Reflection Poster** inside the 30-Day Heatmap card.

## v14.2.1 (2026-12-27) — Visual Craft & Typography Polish
- **IBM Plex Sans Arabic Everywhere:** Locked all 15 Material 3 text styles (`titleSmall`, `bodySmall`, `labelSmall`, etc.) to IBM Plex Sans Arabic so zero default system font leaks anywhere.
- **Sleek Milestone Mini-Timeline:** Replaced the milestone pills below the Countdown title with a glowing horizontal mini-timeline track, 5 crisp dots, numeral-style-matched labels, and a subtle **Next Milestone** caption.
- **Modern Dark-Glass 30-Day Heatmap:** Recessed dark-glass empty cells, luminous 3-level accent fills, compact Less→More legend, and **tap-any-day tooltip** showing completed rituals.
- **Tasbih & Quick Settings Polish:** Clearer Tasbih center counter numeral and direct Focus Reader launch when tapping the Android Quick Settings Tile.

## v14.2.0 (2026-12-27) — Release Polish & Updater
- **Signed Release APK + R8 Shrinking:** Optimized, smaller release build with faster cold start and safe keep rules for all widgets, receivers, and Quick Settings Tile.
- **In-App GitHub Update Checker:** Check for new versions right inside **Global Settings (`⚙`)** with live release notes and 1-tap direct APK download.
- **In-App What's New (`ما الجديد`):** View release notes anytime from Global Settings.

## v14.1.0 — System Integration & Creative Personalization
- **Android Quick Settings Tile (`ميعاد`):** Live next prayer countdown in the notification shade; tap opens Focus Reader, long-press opens Prayer.
- **Material You Adaptive Theme (`ألوان جهازك`):** Pulls live wallpaper colors on Android 12+ and automatically follows system Light/Dark mode.
- **Interactive Countdown Widget Cycling:** Tap the top title bar on the `4×2` or `4×1` Countdown widget to cycle between saved countdowns without opening the app.
- **Countdown Milestones, Notes & Arrival Card:** Optional emoji icon + personal note per countdown, auto-milestone chips (`50%`, `30d`, `7d`, `1d`, `Arrival 🎉`), and celebratory 1-tap Share Arrival Card.
- **Weather-Reactive Smart Shift Alerts:** Signal-only tomorrow shift notifications (rain `≥ 50%`, strong wind `≥ 32 km/h`, or `≥ 5°C` temp swing; max 1/day, quiet hours respected).
- **Shareable Style Presets (`MIAD-STYLE:...`):** Copy & import widget style codes in one tap inside **Studio → Themes**.

## v14.0.0 — Spiritual Companion, App Icon & Splash
- **Minimalist App Icon & Native Splash Screen:** Midnight obsidian & golden crescent adaptive icon with a calm crossfade launch screen in IBM Plex Sans Arabic.
- **100% Offline Daily Quran Ayah + Tafsir (`آية اليوم`):** 60 curated verses with Tafsir Al-Muyassar, Share Poster Card, and adjustable random Ayah notifications (`0 / 1 / 2 / 3 / 5×` per day).
- **Live Qibla Compass (`اتجاه القبلة`):** 1-tap compass sheet in Prayer with geomagnetic declination and haptic alignment lock.
- **30-Day Consistency Heatmap (`سجل الاستمرارية`):** Quiet 30-day grid tracking Morning/Evening Adhkar & Tasbih activity.
