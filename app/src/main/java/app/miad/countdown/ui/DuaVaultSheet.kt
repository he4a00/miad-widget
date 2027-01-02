package app.miad.countdown.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.miad.countdown.data.BlessedMomentTag
import app.miad.countdown.data.CountdownCalculator
import app.miad.countdown.data.DuaVaultRepository
import app.miad.countdown.data.MiadConfig
import app.miad.countdown.data.PersonalDua
import app.miad.countdown.widget.CompanionAlertScheduler
import app.miad.countdown.widget.PosterCardExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val VaultEmerald = Color(0xFF34D399)

/**
 * Authenticates via Android's native BiometricPrompt (API 28+) when Biometric Lock is enabled.
 * Falls back smoothly to unlocking immediately if the device has no biometrics/screen-lock enrolled
 * or runs API < 28 so the user is never locked out of their personal Du'as.
 */
fun authenticateDuaVaultIfNeeded(
    context: Context,
    isArabic: Boolean,
    onUnlocked: () -> Unit
) {
    val repo = DuaVaultRepository.getInstance(context)
    if (!repo.isBiometricLockEnabled()) {
        onUnlocked()
        return
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        onUnlocked()
        return
    }

    // Check hardware/enrollment availability on API 29+ before invoking prompt
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val bm = context.getSystemService(BiometricManager::class.java)
        val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val status = bm?.canAuthenticate(allowed)
        if (status != BiometricManager.BIOMETRIC_SUCCESS) {
            onUnlocked()
            return
        }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val bm = context.getSystemService(BiometricManager::class.java)
        @Suppress("DEPRECATION")
        val status = bm?.canAuthenticate()
        if (status != BiometricManager.BIOMETRIC_SUCCESS) {
            onUnlocked()
            return
        }
    }

    try {
        val builder = BiometricPrompt.Builder(context)
            .setTitle(if (isArabic) "خزنة الدعاء" else "My Du'a Vault")
            .setSubtitle(
                if (isArabic) "تحقّق من هويتك لفتح أدعيتك الخاصة"
                else "Authenticate to open your private Du'as"
            )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            builder.setNegativeButton(
                if (isArabic) "إلغاء" else "Cancel",
                context.mainExecutor
            ) { _, _ -> }
        }

        val prompt = builder.build()
        val cancellationSignal = CancellationSignal()
        prompt.authenticate(
            cancellationSignal,
            context.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onUnlocked()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    val noHardwareOrEnrollment =
                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE ||
                            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                                errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL)
                    if (noHardwareOrEnrollment) {
                        onUnlocked()
                    } else if (
                        errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    ) {
                        val msg = errString?.toString().orEmpty().ifBlank {
                            if (isArabic) "تعذّر التحقق بالبصمة" else "Authentication failed"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    } catch (_: Throwable) {
        // Smooth fallback if OEM biometric service or permission is unavailable
        onUnlocked()
    }
}

private fun isBiometricAvailable(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
    return runCatching {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                val bm = context.getSystemService(BiometricManager::class.java)
                val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                bm?.canAuthenticate(allowed) == BiometricManager.BIOMETRIC_SUCCESS
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                val bm = context.getSystemService(BiometricManager::class.java)
                @Suppress("DEPRECATION")
                bm?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
            }
            else -> true
        }
    }.getOrDefault(false)
}

@Composable
fun DuaVaultDialog(
    config: MiadConfig,
    accent: Color = MiadStudioGold,
    initialTagFilter: BlessedMomentTag? = null,
    onVaultChanged: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isArabic = config.isArabic
    val repo = remember { DuaVaultRepository.getInstance(context) }

    var allDuas by remember { mutableStateOf(repo.readAll()) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = My Du'as, 1 = Answered
    var selectedTag by remember { mutableStateOf<BlessedMomentTag?>(initialTagFilter) }

    // Inline Composer State (Add or Edit)
    var composerOpen by remember { mutableStateOf(false) }
    var editingDuaId by remember { mutableStateOf<String?>(null) }
    var composerText by remember { mutableStateOf("") }
    var composerTag by remember { mutableStateOf(initialTagFilter ?: BlessedMomentTag.GENERAL) }

    // Optional gratitude note editor for an answered Du'a
    var noteEditingDua by remember { mutableStateOf<PersonalDua?>(null) }
    var noteDraft by remember { mutableStateOf("") }

    // Delete confirmation state
    var pendingDeleteDua by remember { mutableStateOf<PersonalDua?>(null) }

    // Privacy & Blessed-Time Alerts toggles
    var biometricEnabled by remember { mutableStateOf(repo.isBiometricLockEnabled()) }
    var fridayAlertEnabled by remember { mutableStateOf(CompanionAlertScheduler.isFridayIstijabaEnabled(context)) }
    var lastThirdAlertEnabled by remember { mutableStateOf(CompanionAlertScheduler.isLastThirdEnabled(context)) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            CompanionAlertScheduler.rescheduleAll(context)
            Toast.makeText(
                context,
                if (isArabic) "تم تفعيل تنبيهات أوقات الإجابة ✓" else "Blessed-time alerts enabled ✓",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(
                context,
                if (isArabic) "اسمح بالإشعارات من إعدادات التطبيق" else "Please allow notifications in App Settings",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun ensureNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun fmtNum(n: Int): String = CountdownCalculator.applyNumeralStyle(n.toString(), config.numeralStyle)

    val isRainActive = remember { repo.isActiveRainBlessedMoment(context) }
    val activeDuas = remember(allDuas) { allDuas.filter { !it.isAnswered } }
    val answeredDuas = remember(allDuas) { allDuas.filter { it.isAnswered } }
    val visibleDuas = remember(allDuas, selectedTab, selectedTag) {
        val base = if (selectedTab == 0) activeDuas else answeredDuas
        if (selectedTag == null) base else base.filter { it.tag == selectedTag }
    }
    val rainGeneralDuas = remember(allDuas, selectedTab, selectedTag) {
        if (selectedTab == 0 && selectedTag == BlessedMomentTag.RAIN) {
            activeDuas.filter { it.tag == BlessedMomentTag.GENERAL }
        } else {
            emptyList()
        }
    }

    val activeCountStr = fmtNum(activeDuas.size)
    val answeredCountStr = fmtNum(answeredDuas.size)
    val gold = MiadStudioGold

    val dateFormatter = remember(isArabic) {
        SimpleDateFormat(
            if (isArabic) "d MMM yyyy" else "d MMM yyyy",
            if (isArabic) Locale.forLanguageTag("ar") else Locale.US
        )
    }

    MiadStudioDialog(
        title = if (isArabic) "خزنة الدعاء" else "My Du'a Vault",
        subtitle = if (isArabic) {
            "$activeCountStr دعاء محفوظ · $answeredCountStr استُجيب ✓"
        } else {
            "$activeCountStr saved · $answeredCountStr answered ✓"
        },
        isArabic = isArabic,
        accent = gold,
        maxWidthFraction = 0.94f,
        headerTrailing = {
            if (biometricEnabled) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(gold.copy(alpha = 0.14f))
                        .border(1.dp, gold.copy(alpha = 0.40f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = if (isArabic) "مقفل بالبصمة" else "Biometric Lock Active",
                        tint = gold,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(gold)
                    .miadPressable {
                        if (composerOpen && editingDuaId == null) {
                            composerOpen = false
                        } else {
                            editingDuaId = null
                            composerText = ""
                            composerTag = selectedTag ?: BlessedMomentTag.GENERAL
                            selectedTab = 0
                            composerOpen = true
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = if (isArabic) "إضافة دعاء" else "Add Du'a",
                    tint = Color(0xFF0E1117),
                    modifier = Modifier.size(18.dp)
                )
            }
        },
        onDismiss = onDismiss
    ) {
        // 1. Segmented Tabs: أدعيتي | الحمد لله، استُجيب ✓
        MiadSegmentedTabs(
            labels = listOf(
                if (isArabic) "أدعيتي ($activeCountStr)" else "My Du'as ($activeCountStr)",
                if (isArabic) "الحمد لله، استُجيب ✓ ($answeredCountStr)" else "Answered ($answeredCountStr)"
            ),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            accent = if (selectedTab == 1) VaultEmerald else gold
        )

        // 2. BlessedMomentTag Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MiadStudioPill(
                label = if (isArabic) "الكل" else "All",
                selected = selectedTag == null,
                accent = gold,
                onClick = { selectedTag = null }
            )
            BlessedMomentTag.entries.forEach { tag ->
                val chipText = if (tag == BlessedMomentTag.RAIN && isRainActive) {
                    "🌧 ${tag.chipLabel(isArabic)}"
                } else {
                    tag.chipLabel(isArabic)
                }
                MiadStudioPill(
                    label = chipText,
                    selected = selectedTag == tag,
                    accent = gold,
                    onClick = { selectedTag = if (selectedTag == tag) null else tag }
                )
            }
        }

        // Scrollable Body: Active Rain Hint + Inline Composer + Du'as List + Privacy & Blessed-Time Alerts Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 500.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isRainActive && selectedTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(gold.copy(alpha = 0.13f))
                        .border(1.dp, gold.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                        .miadPressable {
                            selectedTag = if (selectedTag == BlessedMomentTag.RAIN) null else BlessedMomentTag.RAIN
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) {
                            "🌧 وقت نزول المطر الآن · من أوقات إجابة الدعاء"
                        } else {
                            "🌧 Rainfall now · Blessed moment for accepted Du'a"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = gold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (selectedTag == BlessedMomentTag.RAIN) {
                            if (isArabic) "عرض الكل" else "All"
                        } else {
                            if (isArabic) "وقت المطر" else "Rain"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MiadStudioInk
                    )
                }
            }

            // 3. Inline Add / Edit Composer
            AnimatedVisibility(
                visible = composerOpen,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MiadStudioCard)
                        .border(1.dp, gold.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (editingDuaId != null) {
                            if (isArabic) "تعديل الدعاء" else "Edit Du'a"
                        } else {
                            if (isArabic) "دعاء جديد في خزنتك الخاصة" else "New Private Du'a"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = gold
                    )
                    OutlinedTextField(
                        value = composerText,
                        onValueChange = { composerText = it },
                        placeholder = {
                            Text(
                                text = if (isArabic) "اللهم ارزقني..." else "O Allah, grant me...",
                                color = MiadStudioMuted.copy(alpha = 0.7f)
                            )
                        },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = gold,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                            focusedTextColor = MiadStudioInk,
                            unfocusedTextColor = MiadStudioInk,
                            cursorColor = gold
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )
                    MiadStudioSectionLabel(
                        text = if (isArabic) "وقت الإجابة المرتبط" else "Blessed Moment Tag"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BlessedMomentTag.entries.forEach { tag ->
                            MiadStudioPill(
                                label = tag.chipLabel(isArabic),
                                selected = composerTag == tag,
                                accent = gold,
                                onClick = { composerTag = tag }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiadStudioSecondaryButton(
                            label = if (isArabic) "إلغاء" else "Cancel",
                            onClick = {
                                composerOpen = false
                                editingDuaId = null
                                composerText = ""
                            },
                            modifier = Modifier.weight(0.9f)
                        )
                        MiadStudioPrimaryButton(
                            label = if (editingDuaId != null) {
                                if (isArabic) "حفظ التعديل" else "Update"
                            } else {
                                if (isArabic) "حفظ في الخزنة" else "Save Du'a"
                            },
                            enabled = composerText.isNotBlank(),
                            accent = gold,
                            modifier = Modifier.weight(1.2f),
                            onClick = {
                                val clean = composerText.trim()
                                if (clean.isNotEmpty()) {
                                    val editId = editingDuaId
                                    allDuas = if (editId != null) {
                                        repo.updateDua(editId, clean, composerTag)
                                    } else {
                                        repo.addDua(clean, composerTag)
                                    }
                                    composerText = ""
                                    editingDuaId = null
                                    composerOpen = false
                                    onVaultChanged()
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            }
                        )
                    }
                }
            }

            // Helper lambda to render a PersonalDua card consistently
            val renderCard: @Composable (PersonalDua) -> Unit = { dua ->
                DuaVaultItemCard(
                    dua = dua,
                    config = config,
                    accent = gold,
                    dateLabel = CountdownCalculator.applyNumeralStyle(
                        dateFormatter.format(
                            Date(if (dua.isAnswered && dua.answeredAtMillis > 0L) dua.answeredAtMillis else dua.createdAtMillis)
                        ),
                        config.numeralStyle
                    ),
                    onToggleAnswered = {
                        val nextAnswered = !dua.isAnswered
                        allDuas = repo.markAnswered(dua.id, nextAnswered)
                        onVaultChanged()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        Toast.makeText(
                            context,
                            if (nextAnswered) {
                                if (isArabic) "الحمد لله الذي بنعمته تتم الصالحات ✨"
                                else "Alhamdulillah! ✨ Saved to Answered Archive"
                            } else {
                                if (isArabic) "تمت الإعادة إلى أدعيتي"
                                else "Moved back to My Du'as"
                            },
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onEditNote = if (dua.isAnswered) {
                        {
                            noteEditingDua = dua
                            noteDraft = dua.answeredNote
                        }
                    } else null,
                    onShare = {
                        PosterCardExporter.openEditorialPreview(
                            fileName = "miad_dua_vault_${dua.id}.png",
                            chooserTitle = if (isArabic) "مشاركة بطاقة دعاء" else "Share Du'a Card",
                            eyebrow = if (isArabic) {
                                "خزنة الدعاء · ${dua.tag.labelAr}"
                            } else {
                                "DU'A VAULT · ${dua.tag.labelEn.uppercase()}"
                            },
                            bodyText = dua.text,
                            reference = if (dua.isAnswered) {
                                if (isArabic) "الحمد لله، استُجيب ✓" else "Alhamdulillah, Answered ✓"
                            } else {
                                if (isArabic) "دعاء شخصي" else "Personal Du'a"
                            },
                            footnote = dua.answeredNote.takeIf { it.isNotBlank() },
                            footerBrand = if (isArabic) "ميعاد · خزنة الدعاء" else "Miad · Du'a Vault",
                            isArabic = isArabic,
                            bodyFontSize = 50f
                        )
                    },
                    onEdit = {
                        editingDuaId = dua.id
                        composerText = dua.text
                        composerTag = dua.tag
                        composerOpen = true
                    },
                    onDelete = {
                        pendingDeleteDua = dua
                    }
                )
            }

            // 4. Du'as List or Warm Empty State
            if (visibleDuas.isEmpty() && rainGeneralDuas.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MiadStudioCard.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 18.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (selectedTab == 1) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (selectedTab == 1) VaultEmerald else gold,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = when {
                            selectedTab == 1 -> if (isArabic) "سجل الاستجابة بانتظار بشائرك" else "Your Answered Archive Awaits"
                            selectedTag != null -> if (isArabic) "لا توجد أدعية محفوظة لوسم «${selectedTag!!.labelAr}»" else "No Du'as tagged «${selectedTag!!.labelEn}»"
                            else -> if (isArabic) "خزنتك الخاصة جاهزة لأدعيتك" else "Your Private Du'a Vault is Ready"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MiadStudioInk,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (selectedTab == 1) {
                            if (isArabic) "اضغط «استُجيب ✓» على أي دعاء عند تحقق الرجاء ليظل شاهداً على فضل الله."
                            else "Tap «Answered ✓» on any Du'a when Allah answers it to treasure His blessings."
                        } else {
                            if (isArabic) "احفظ ما في قلبك بخصوصية تامة، وسنذكّرك بها في ساعة الإجابة والثلث الأخير ووقت نزول المطر."
                            else "Write private Du'as safely offline; we'll gently surface them during blessed hours and rainfall."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MiadStudioMuted,
                        textAlign = TextAlign.Center
                    )
                    if (selectedTab == 0) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedTag != null) {
                                MiadStudioSecondaryButton(
                                    label = if (isArabic) "عرض الكل" else "Show All",
                                    onClick = { selectedTag = null }
                                )
                            }
                            MiadStudioPrimaryButton(
                                label = if (isArabic) "أضف دعاءً" else "Add Du'a",
                                icon = Icons.Rounded.Add,
                                accent = gold,
                                onClick = {
                                    editingDuaId = null
                                    composerText = ""
                                    composerTag = selectedTag ?: BlessedMomentTag.GENERAL
                                    composerOpen = true
                                }
                            )
                        }
                    }
                }
            } else {
                visibleDuas.forEach { dua ->
                    renderCard(dua)
                }

                // When filtering by Rain (وقت المطر), also surface General du'as for this blessed moment
                if (rainGeneralDuas.isNotEmpty()) {
                    if (visibleDuas.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiadStudioSectionLabel(
                            text = if (isArabic) "أدعيتك العامة · مناسبة لوقت المطر" else "Your General Du'as · For Rainfall"
                        )
                        if (visibleDuas.isEmpty()) {
                            Text(
                                text = if (isArabic) "+ دعاء للمطر" else "+ Rain Du'a",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = gold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(gold.copy(alpha = 0.14f))
                                    .border(0.8.dp, gold.copy(alpha = 0.40f), RoundedCornerShape(100.dp))
                                    .miadPressable {
                                        editingDuaId = null
                                        composerText = ""
                                        composerTag = BlessedMomentTag.RAIN
                                        composerOpen = true
                                    }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                    rainGeneralDuas.forEach { dua ->
                        renderCard(dua)
                    }
                }
            }

            // 5. Privacy & Blessed-Time Alerts Footer Strip
            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(thickness = 0.8.dp, color = Color.White.copy(alpha = 0.08f))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        tint = gold,
                        modifier = Modifier.size(15.dp)
                    )
                    MiadStudioSectionLabel(
                        text = if (isArabic) "الخصوصية وتنبيهات أوقات الإجابة" else "Privacy & Blessed-Time Alerts"
                    )
                }

                // Biometric Lock Toggle
                MiadStudioToggleRow(
                    title = if (isArabic) "قفل الخزنة بالبصمة" else "Biometric Vault Lock",
                    subtitle = if (isArabic) "طلب البصمة أو قفل الجهاز عند فتح خزنة الدعاء" else "Require fingerprint or device lock to open",
                    checked = biometricEnabled,
                    accent = gold,
                    onCheckedChange = { enable ->
                        if (enable && !isBiometricAvailable(context)) {
                            Toast.makeText(
                                context,
                                if (isArabic) "لم يتم تفعيل بصمة أو قفل شاشة على جهازك بعد"
                                else "No biometrics or screen lock enrolled on this device",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        biometricEnabled = enable
                        repo.setBiometricLockEnabled(enable)
                        onVaultChanged()
                    }
                )

                // Friday Hour of Istijaba Alert
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = gold,
                        modifier = Modifier.size(14.dp)
                    )
                    MiadStudioSectionLabel(
                        text = if (isArabic) "تنبيهات أوقات الإجابة" else "Blessed-Time Reminders"
                    )
                }

                MiadStudioToggleRow(
                    title = if (isArabic) "ساعة الإجابة يوم الجمعة" else "Friday Hour of Istijaba",
                    subtitle = if (isArabic) "تنبيه قبل مغرب الجمعة للاستعداد بالدعاء" else "Alert before Friday Maghrib for Du'a",
                    checked = fridayAlertEnabled,
                    accent = gold,
                    onCheckedChange = { enable ->
                        fridayAlertEnabled = enable
                        CompanionAlertScheduler.setFridayIstijabaEnabled(context, enable)
                        if (enable) ensureNotifPermissionIfNeeded()
                        CompanionAlertScheduler.rescheduleAll(context)
                    }
                )

                MiadStudioToggleRow(
                    title = if (isArabic) "الثلث الأخير من الليل" else "Last Third of Night",
                    subtitle = if (isArabic) "تذكير ليلي هادئ ببداية الثلث الأخير قبل الفجر" else "Nightly reminder when the Last Third begins",
                    checked = lastThirdAlertEnabled,
                    accent = gold,
                    onCheckedChange = { enable ->
                        lastThirdAlertEnabled = enable
                        CompanionAlertScheduler.setLastThirdEnabled(context, enable)
                        if (enable) ensureNotifPermissionIfNeeded()
                        CompanionAlertScheduler.rescheduleAll(context)
                    }
                )
            }
        }
    }

    // Gratitude Note Dialog for Answered Du'a
    val editingNoteTarget = noteEditingDua
    if (editingNoteTarget != null) {
        MiadStudioDialog(
            title = if (isArabic) "ملاحظة حمد وشكر" else "Gratitude Note",
            subtitle = if (isArabic) "سجّل كيف استجاب الله دعاءك لتذكّر فضله" else "Record how Allah answered this Du'a",
            isArabic = isArabic,
            accent = VaultEmerald,
            maxWidthFraction = 0.90f,
            onDismiss = { noteEditingDua = null },
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiadStudioSecondaryButton(
                        label = if (isArabic) "إلغاء" else "Cancel",
                        onClick = { noteEditingDua = null },
                        modifier = Modifier.weight(1f)
                    )
                    MiadStudioPrimaryButton(
                        label = if (isArabic) "حفظ" else "Save",
                        accent = VaultEmerald,
                        modifier = Modifier.weight(1.15f),
                        onClick = {
                            allDuas = repo.markAnswered(editingNoteTarget.id, true, noteDraft)
                            onVaultChanged()
                            noteEditingDua = null
                        }
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                placeholder = {
                    Text(
                        text = if (isArabic) "الحمد لله، تحقّق بفضله..." else "Alhamdulillah, fulfilled by His grace...",
                        color = MiadStudioMuted.copy(alpha = 0.7f)
                    )
                },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VaultEmerald,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                    focusedTextColor = MiadStudioInk,
                    unfocusedTextColor = MiadStudioInk,
                    cursorColor = VaultEmerald
                ),
                shape = RoundedCornerShape(14.dp)
            )
        }
    }

    // Delete Confirmation Dialog
    val deleteTarget = pendingDeleteDua
    if (deleteTarget != null) {
        MiadConfirmDialog(
            title = if (isArabic) "حذف الدعاء؟" else "Delete Du'a?",
            message = deleteTarget.text,
            confirmLabel = if (isArabic) "حذف" else "Delete",
            cancelLabel = if (isArabic) "إلغاء" else "Cancel",
            isArabic = isArabic,
            isDestructive = true,
            onConfirm = {
                allDuas = repo.deleteDua(deleteTarget.id)
                onVaultChanged()
                pendingDeleteDua = null
            },
            onDismiss = { pendingDeleteDua = null }
        )
    }
}

@Composable
private fun DuaVaultItemCard(
    dua: PersonalDua,
    config: MiadConfig,
    accent: Color,
    dateLabel: String,
    onToggleAnswered: () -> Unit,
    onEditNote: (() -> Unit)?,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isArabic = config.isArabic
    val borderBrush = if (dua.isAnswered) {
        Brush.verticalGradient(listOf(VaultEmerald.copy(alpha = 0.50f), VaultEmerald.copy(alpha = 0.15f)))
    } else {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0.30f), Color.White.copy(alpha = 0.06f)))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MiadStudioCard)
            .border(1.dp, borderBrush, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top tag + date row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(accent.copy(alpha = 0.15f))
                        .border(0.8.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(100.dp))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = dua.tag.label(isArabic),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (dua.isAnswered) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(VaultEmerald.copy(alpha = 0.16f))
                            .border(0.8.dp, VaultEmerald.copy(alpha = 0.48f), RoundedCornerShape(100.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isArabic) "استُجيب ✓" else "Answered ✓",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = VaultEmerald,
                            maxLines = 1
                        )
                    }
                }
            }
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MiadStudioMuted
            )
        }

        // Du'a body text
        Text(
            text = dua.text,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 15.5.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Medium
            ),
            color = MiadStudioInk
        )

        // Optional Gratitude Note on Answered items
        if (dua.isAnswered && dua.answeredNote.isNotBlank()) {
            Text(
                text = "❝ ${dua.answeredNote} ❞",
                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                color = VaultEmerald.copy(alpha = 0.90f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(VaultEmerald.copy(alpha = 0.08f))
                    .clickable(enabled = onEditNote != null) { onEditNote?.invoke() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        // Action Bar: 1-tap Answered toggle + Note (if answered) + Share + Edit + Delete
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(
                            if (dua.isAnswered) Color.White.copy(alpha = 0.07f)
                            else VaultEmerald.copy(alpha = 0.16f)
                        )
                        .border(
                            width = 1.dp,
                            color = if (dua.isAnswered) Color.White.copy(alpha = 0.14f)
                            else VaultEmerald.copy(alpha = 0.50f),
                            shape = RoundedCornerShape(100.dp)
                        )
                        .miadPressable(onClick = onToggleAnswered)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (dua.isAnswered) Icons.Rounded.Undo else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (dua.isAnswered) MiadStudioMuted else VaultEmerald,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (dua.isAnswered) {
                            if (isArabic) "إعادة" else "Restore"
                        } else {
                            if (isArabic) "استُجيب ✓" else "Answered ✓"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (dua.isAnswered) MiadStudioInk else VaultEmerald
                    )
                }

                if (dua.isAnswered && onEditNote != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(100.dp))
                            .miadPressable(onClick = onEditNote)
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (dua.answeredNote.isBlank()) {
                                if (isArabic) "+ ملاحظة شكر" else "+ Note"
                            } else {
                                if (isArabic) "تعديل الملاحظة" else "Edit Note"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MiadStudioMuted
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Share Card
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.13f))
                        .border(1.dp, accent.copy(alpha = 0.35f), CircleShape)
                        .miadPressable(onClick = onShare),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = if (isArabic) "مشاركة بطاقة" else "Share Card",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                // Edit
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .miadPressable(onClick = onEdit),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = if (isArabic) "تعديل" else "Edit",
                        tint = MiadStudioInk,
                        modifier = Modifier.size(15.dp)
                    )
                }
                // Delete
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MiadStudioDanger.copy(alpha = 0.13f))
                        .border(1.dp, MiadStudioDanger.copy(alpha = 0.35f), CircleShape)
                        .miadPressable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = if (isArabic) "حذف" else "Delete",
                        tint = MiadStudioDanger,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
