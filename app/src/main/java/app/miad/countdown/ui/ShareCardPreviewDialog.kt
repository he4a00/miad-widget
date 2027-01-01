package app.miad.countdown.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.miad.countdown.ui.theme.MiadTheme
import app.miad.countdown.widget.PosterCardExporter
import app.miad.countdown.widget.ShareCardAccent
import app.miad.countdown.widget.ShareCardAlignment
import app.miad.countdown.widget.ShareCardAspect
import app.miad.countdown.widget.ShareCardBackgroundMode
import app.miad.countdown.widget.ShareCardFontFamily
import app.miad.countdown.widget.ShareCardFontSize
import app.miad.countdown.widget.ShareCardFontWeight
import app.miad.countdown.widget.ShareCardFrameStyle
import app.miad.countdown.widget.ShareCardGradient
import app.miad.countdown.widget.ShareCardLineSpacing
import app.miad.countdown.widget.ShareCardOptions
import app.miad.countdown.widget.ShareCardScenicArt
import app.miad.countdown.widget.ShareCardStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class ShareStudioTab(val labelAr: String, val labelEn: String) {
    BACKGROUND("الخلفية", "Background"),
    TYPOGRAPHY("النص", "Text"),
    FRAME("الإطار", "Frame"),
    ELEMENTS("العناصر", "Elements")
}

@Composable
fun ShareCardPreviewHost() {
    val req by PosterCardExporter.previewRequest.collectAsState()
    val current = req ?: return
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isArabic = current.isArabic
    val accent = Color(0xFFD4B475)

    var options by remember(current) { mutableStateOf(PosterCardExporter.readShareOptions(context)) }
    var activeTab by remember(current) { mutableStateOf(ShareStudioTab.BACKGROUND) }
    var previewBitmap by remember(current) { mutableStateOf<Bitmap?>(null) }
    var statusToast by remember(current) { mutableStateOf<String?>(null) }
    var isSaving by remember(current) { mutableStateOf(false) }

    fun updateOptions(next: ShareCardOptions) {
        options = next
        PosterCardExporter.saveShareOptions(context, next)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            updateOptions(
                options.copy(
                    bgMode = ShareCardBackgroundMode.CUSTOM_PHOTO,
                    customPhotoUri = uri.toString()
                )
            )
        }
    }

    LaunchedEffect(statusToast) {
        if (statusToast != null) {
            delay(2000L)
            statusToast = null
        }
    }

    LaunchedEffect(current, options) {
        val rendered = withContext(Dispatchers.Default) {
            PosterCardExporter.renderMinimalEditorialCard(
                context = context.applicationContext,
                options = options,
                eyebrow = current.eyebrow,
                bodyText = current.bodyText,
                reference = current.reference,
                footnote = current.footnote,
                footerBrand = current.footerBrand,
                bodyFontSize = current.bodyFontSize,
                isArabic = current.isArabic
            )
        }
        previewBitmap = rendered
    }

    MiadTheme {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            Dialog(
                onDismissRequest = { PosterCardExporter.dismissPreview() },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.95f)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0xFF0E121C))
                        .border(1.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(26.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header: Title + Reset + Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isArabic) "استوديو بطاقة المشاركة" else "Share Card Studio",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFF8F1E3)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        updateOptions(ShareCardOptions())
                                        statusToast = if (isArabic) "تمت الاستعادة للافتراضي" else "Reset to default"
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = if (isArabic) "إعادة ضبط" else "Reset",
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable { PosterCardExporter.dismissPreview() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = if (isArabic) "إغلاق" else "Close",
                                    tint = Color(0xFFF8F1E3),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    // Live Card Preview + floating toast feedback
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 210.dp, max = 295.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = previewBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .heightIn(max = 290.dp)
                                    .aspectRatio(options.aspect.widthPx.toFloat() / options.aspect.heightPx.toFloat())
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                            )
                        } else {
                            CircularProgressIndicator(color = accent, modifier = Modifier.size(28.dp))
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = statusToast != null,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(Color(0xE6101522))
                                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = statusToast.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = accent
                                )
                            }
                        }
                    }

                    // 4-Tab Studio Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ShareStudioTab.entries.forEach { tab ->
                            val sel = activeTab == tab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (sel) accent.copy(alpha = 0.22f) else Color.Transparent)
                                    .border(
                                        width = 1.dp,
                                        color = if (sel) accent.copy(alpha = 0.7f) else Color.Transparent,
                                        shape = RoundedCornerShape(11.dp)
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        activeTab = tab
                                    }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isArabic) tab.labelAr else tab.labelEn,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (sel) accent else Color(0xFF94A3B8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Active Tab Control Panel (fixed height ceiling so sheet never overflows)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 148.dp, max = 196.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        when (activeTab) {
                            ShareStudioTab.BACKGROUND -> {
                                // Mode Selector: Solid · Gradient · Scenic · Photo
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ShareCardBackgroundMode.entries.forEach { mode ->
                                        val sel = options.bgMode == mode
                                        StudioPill(
                                            label = if (isArabic) mode.labelAr else mode.labelEn,
                                            selected = sel,
                                            accent = accent,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (mode == ShareCardBackgroundMode.CUSTOM_PHOTO && options.customPhotoUri == null) {
                                                    photoPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                } else {
                                                    updateOptions(options.copy(bgMode = mode))
                                                }
                                            }
                                        )
                                    }
                                }

                                when (options.bgMode) {
                                    ShareCardBackgroundMode.SOLID -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ShareCardStyle.entries.forEach { st ->
                                                val sel = options.style == st
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(if (sel) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f))
                                                        .border(
                                                            1.dp,
                                                            if (sel) accent else Color.White.copy(alpha = 0.10f),
                                                            RoundedCornerShape(12.dp)
                                                        )
                                                        .clickable {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            updateOptions(options.copy(style = st))
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(st.bgColor))
                                                            .border(1.5.dp, Color(st.accentColor), CircleShape)
                                                    )
                                                    Text(
                                                        text = if (isArabic) st.labelAr else st.labelEn,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        color = if (sel) accent else Color(0xFFCBD5E1)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    ShareCardBackgroundMode.GRADIENT -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ShareCardGradient.entries.forEach { gr ->
                                                val sel = options.gradient == gr
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(if (sel) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f))
                                                        .border(
                                                            1.dp,
                                                            if (sel) accent else Color.White.copy(alpha = 0.10f),
                                                            RoundedCornerShape(12.dp)
                                                        )
                                                        .clickable {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            updateOptions(options.copy(gradient = gr))
                                                        }
                                                        .padding(horizontal = 11.dp, vertical = 8.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(width = 46.dp, height = 28.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(
                                                                Brush.verticalGradient(
                                                                    listOf(Color(gr.topColor), Color(gr.midColor), Color(gr.bottomColor))
                                                                )
                                                            )
                                                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                                    )
                                                    Text(
                                                        text = if (isArabic) gr.labelAr else gr.labelEn,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        color = if (sel) accent else Color(0xFFCBD5E1)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    ShareCardBackgroundMode.SCENIC -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ShareCardScenicArt.entries.forEach { art ->
                                                val sel = options.scenicArt == art
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(if (sel) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.04f))
                                                        .border(
                                                            1.dp,
                                                            if (sel) accent else Color.White.copy(alpha = 0.10f),
                                                            RoundedCornerShape(12.dp)
                                                        )
                                                        .clickable {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            updateOptions(options.copy(scenicArt = art))
                                                        }
                                                        .padding(6.dp)
                                                ) {
                                                    Image(
                                                        painter = painterResource(id = art.drawableRes),
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .size(width = 50.dp, height = 34.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                    )
                                                    Text(
                                                        text = if (isArabic) art.labelAr else art.labelEn,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        color = if (sel) accent else Color(0xFFCBD5E1)
                                                    )
                                                }
                                            }
                                        }
                                        StudioBackdropSliders(
                                            isArabic = isArabic,
                                            accent = accent,
                                            dim = options.backdropDim,
                                            blur = options.backdropBlur,
                                            onDimChange = { updateOptions(options.copy(backdropDim = it)) },
                                            onBlurChange = { updateOptions(options.copy(backdropBlur = it)) }
                                        )
                                    }

                                    ShareCardBackgroundMode.CUSTOM_PHOTO -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(accent.copy(alpha = 0.14f))
                                                .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                                .clickable {
                                                    photoPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                }
                                                .padding(vertical = 10.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Image, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (options.customPhotoUri == null) {
                                                    if (isArabic) "اختيار صورة من المعرض" else "Pick Photo from Gallery"
                                                } else {
                                                    if (isArabic) "تغيير الصورة من المعرض" else "Change Gallery Photo"
                                                },
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = accent
                                            )
                                        }
                                        StudioBackdropSliders(
                                            isArabic = isArabic,
                                            accent = accent,
                                            dim = options.backdropDim,
                                            blur = options.backdropBlur,
                                            onDimChange = { updateOptions(options.copy(backdropDim = it)) },
                                            onBlurChange = { updateOptions(options.copy(backdropBlur = it)) }
                                        )
                                    }
                                }
                            }

                            ShareStudioTab.TYPOGRAPHY -> {
                                // Font Family
                                StudioRowLabel(if (isArabic) "نوع الخط" else "Font Family")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ShareCardFontFamily.entries.forEach { ff ->
                                        StudioPill(
                                            label = if (isArabic) ff.labelAr else ff.labelEn,
                                            selected = options.fontFamily == ff,
                                            accent = accent,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                updateOptions(options.copy(fontFamily = ff))
                                            }
                                        )
                                    }
                                }

                                // Size & Alignment
                                StudioRowLabel(if (isArabic) "الحجم والمحاذاة" else "Size & Alignment")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ShareCardFontSize.entries.forEach { sz ->
                                        StudioPill(
                                            label = if (isArabic) sz.labelAr else sz.labelEn,
                                            selected = options.fontSize == sz,
                                            accent = accent,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                updateOptions(options.copy(fontSize = sz))
                                            }
                                        )
                                    }
                                    ShareCardAlignment.entries.forEach { al ->
                                        StudioPill(
                                            label = if (isArabic) al.labelAr else al.labelEn,
                                            selected = options.alignment == al,
                                            accent = accent,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                updateOptions(options.copy(alignment = al))
                                            }
                                        )
                                    }
                                }

                                // Weight & Line Spacing
                                StudioRowLabel(if (isArabic) "السماكة وتباعد الأسطر" else "Weight & Line Spacing")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ShareCardFontWeight.entries.forEach { fw ->
                                        StudioPill(
                                            label = if (isArabic) fw.labelAr else fw.labelEn,
                                            selected = options.fontWeight == fw,
                                            accent = accent,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                updateOptions(options.copy(fontWeight = fw))
                                            }
                                        )
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ShareCardLineSpacing.entries.forEach { ls ->
                                        StudioPill(
                                            label = if (isArabic) ls.labelAr else ls.labelEn,
                                            selected = options.lineSpacing == ls,
                                            accent = accent,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                updateOptions(options.copy(lineSpacing = ls))
                                            }
                                        )
                                    }
                                }
                            }

                            ShareStudioTab.FRAME -> {
                                StudioRowLabel(if (isArabic) "مقاس البطاقة" else "Aspect Ratio")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ShareCardAspect.entries.forEach { asp ->
                                        StudioPill(
                                            label = if (isArabic) asp.labelAr else asp.labelEn,
                                            selected = options.aspect == asp,
                                            accent = accent,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                updateOptions(options.copy(aspect = asp))
                                            }
                                        )
                                    }
                                }

                                StudioRowLabel(if (isArabic) "نمط الإطار" else "Frame Style")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ShareCardFrameStyle.entries.forEach { fr ->
                                        StudioPill(
                                            label = if (isArabic) fr.labelAr else fr.labelEn,
                                            selected = options.frameStyle == fr,
                                            accent = accent,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                updateOptions(options.copy(frameStyle = fr))
                                            }
                                        )
                                    }
                                }

                                StudioRowLabel(if (isArabic) "لون الزخرفة والعناوين" else "Accent Color")
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ShareCardAccent.entries.forEach { ac ->
                                        val sel = options.accent == ac
                                        val dotColor = ac.colorInt?.let { Color(it) } ?: accent
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(100.dp))
                                                .background(if (sel) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                                                .border(
                                                    1.dp,
                                                    if (sel) accent else Color.White.copy(alpha = 0.12f),
                                                    RoundedCornerShape(100.dp)
                                                )
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    updateOptions(options.copy(accent = ac))
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                            Text(
                                                text = if (isArabic) ac.labelAr else ac.labelEn,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (sel) accent else Color(0xFFCBD5E1)
                                            )
                                        }
                                    }
                                }
                            }

                            ShareStudioTab.ELEMENTS -> {
                                StudioToggleRow(
                                    label = if (isArabic) "شعار وتوقيع ميعاد" else "Miad Logo & Footer",
                                    checked = options.showLogo,
                                    accent = accent,
                                    onCheckedChange = { updateOptions(options.copy(showLogo = it)) }
                                )
                                StudioToggleRow(
                                    label = if (isArabic) "العنوان العلوي (${current.eyebrow})" else "Eyebrow Header",
                                    checked = options.showEyebrow,
                                    accent = accent,
                                    onCheckedChange = { updateOptions(options.copy(showEyebrow = it)) }
                                )
                                StudioToggleRow(
                                    label = if (isArabic) "المصدر / السورة" else "Source Reference",
                                    checked = options.showReference,
                                    accent = accent,
                                    onCheckedChange = { updateOptions(options.copy(showReference = it)) }
                                )
                                if (!current.footnote.isNullOrBlank()) {
                                    StudioToggleRow(
                                        label = if (isArabic) "التفسير / الملاحظة" else "Show Tafsir / Note",
                                        checked = options.showFootnote,
                                        accent = accent,
                                        onCheckedChange = { updateOptions(options.copy(showFootnote = it)) }
                                    )
                                }
                                StudioToggleRow(
                                    label = if (isArabic) "التاريخ الهجري" else "Hijri Date Stamp",
                                    checked = options.showHijriDate,
                                    accent = accent,
                                    onCheckedChange = { updateOptions(options.copy(showHijriDate = it)) }
                                )
                            }
                        }
                    }

                    // Bottom Action Bar: Share + Save PNG + Copy Text
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Primary Share CTA
                        Row(
                            modifier = Modifier
                                .weight(1.35f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    PosterCardExporter.exportEditorialCardNow(
                                        context = context,
                                        request = current,
                                        options = options
                                    )
                                    PosterCardExporter.dismissPreview()
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = Color(0xFF0E1117), modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isArabic) "مشاركة" else "Share",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF0E1117)
                            )
                        }

                        // Save to Gallery (PNG)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .clickable(enabled = !isSaving) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isSaving = true
                                    PosterCardExporter.saveEditorialCardToGallery(
                                        context = context,
                                        request = current,
                                        options = options
                                    ) { saved ->
                                        isSaving = false
                                        statusToast = if (saved) {
                                            if (isArabic) "تم الحفظ في المعرض ✓" else "Saved to Gallery ✓"
                                        } else {
                                            if (isArabic) "تعذّر حفظ الصورة" else "Could not save image"
                                        }
                                    }
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isArabic) "حفظ" else "Save",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFF8F1E3)
                            )
                        }

                        // Copy Formatted Text
                        Row(
                            modifier = Modifier
                                .weight(0.95f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val textToCopy = PosterCardExporter.buildShareCopyText(current, options)
                                    cm?.setPrimaryClip(ClipData.newPlainText("Miad Card", textToCopy))
                                    statusToast = if (isArabic) "تم نسخ النص ✓" else "Text Copied ✓"
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isArabic) "نسخ" else "Copy",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioRowLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = Color(0xFF94A3B8),
        modifier = Modifier.padding(horizontal = 2.dp)
    )
}

@Composable
private fun StudioPill(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
            .border(
                width = 1.dp,
                color = if (selected) accent else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(100.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) accent else Color(0xFFCBD5E1),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StudioToggleRow(
    label: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFE2E8F0),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0E1117),
                checkedTrackColor = accent,
                checkedBorderColor = accent,
                uncheckedThumbColor = Color(0xFF94A3B8),
                uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                uncheckedBorderColor = Color.White.copy(alpha = 0.20f)
            )
        )
    }
}

@Composable
private fun StudioBackdropSliders(
    isArabic: Boolean,
    accent: Color,
    dim: Float,
    blur: Float,
    onDimChange: (Float) -> Unit,
    onBlurChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isArabic) "التعتيم" else "Dim",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF94A3B8),
                modifier = Modifier.width(46.dp)
            )
            Slider(
                value = dim,
                onValueChange = onDimChange,
                valueRange = 0.10f..0.85f,
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp),
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                )
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isArabic) "الضبابية" else "Blur",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF94A3B8),
                modifier = Modifier.width(46.dp)
            )
            Slider(
                value = blur,
                onValueChange = onBlurChange,
                valueRange = 0f..1f,
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp),
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                )
            )
        }
    }
}
