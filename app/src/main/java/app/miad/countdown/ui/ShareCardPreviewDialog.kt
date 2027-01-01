package app.miad.countdown.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.miad.countdown.widget.PosterCardExporter
import app.miad.countdown.widget.ShareCardAspect
import app.miad.countdown.widget.ShareCardStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ShareCardPreviewHost() {
    val req by PosterCardExporter.previewRequest.collectAsState()
    val current = req ?: return
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isArabic = current.isArabic
    val accent = Color(0xFFD4B475)

    var style by remember(current) { mutableStateOf(PosterCardExporter.readShareStyle(context)) }
    var aspect by remember(current) { mutableStateOf(ShareCardAspect.POST_4_5) }
    var showFootnote by remember(current) { mutableStateOf(!current.footnote.isNullOrBlank()) }
    var artisticFrame by remember(current) { mutableStateOf(PosterCardExporter.readShareArtisticFrame(context)) }
    var previewBitmap by remember(current) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(current, style, aspect, showFootnote, artisticFrame) {
        val rendered = withContext(Dispatchers.Default) {
            PosterCardExporter.renderMinimalEditorialCard(
                context = context.applicationContext,
                style = style,
                aspect = aspect,
                eyebrow = current.eyebrow,
                bodyText = current.bodyText,
                reference = current.reference,
                footnote = if (showFootnote) current.footnote else null,
                footerBrand = current.footerBrand,
                bodyFontSize = current.bodyFontSize,
                artisticFrame = artisticFrame
            )
        }
        previewBitmap = rendered
    }

    Dialog(
        onDismissRequest = { PosterCardExporter.dismissPreview() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF10141F))
                .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(26.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "معاينة بطاقة المشاركة" else "Share Card Preview",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFF8F1E3)
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { PosterCardExporter.dismissPreview() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFF8F1E3), modifier = Modifier.size(16.dp))
                }
            }

            // Live Card Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 230.dp, max = 340.dp),
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .heightIn(max = 335.dp)
                            .aspectRatio(aspect.widthPx.toFloat() / aspect.heightPx.toFloat())
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    )
                } else {
                    CircularProgressIndicator(color = accent, modifier = Modifier.size(28.dp))
                }
            }

            // Style Pills: Obsidian · Ivory · Sand
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShareCardStyle.entries.forEach { st ->
                    val sel = style == st
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (sel) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f))
                            .border(1.dp, if (sel) accent else Color.White.copy(alpha = 0.12f), RoundedCornerShape(100.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                style = st
                                PosterCardExporter.saveShareStyle(context, st)
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) st.labelAr else st.labelEn,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                            color = if (sel) accent else Color(0xFFCBD5E1)
                        )
                    }
                }
            }

            // Aspect Ratio Pills: 4:5 · 9:16 · 1:1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShareCardAspect.entries.forEach { asp ->
                    val sel = aspect == asp
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (sel) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f))
                            .border(1.dp, if (sel) accent else Color.White.copy(alpha = 0.12f), RoundedCornerShape(100.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                aspect = asp
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isArabic) asp.labelAr else asp.labelEn,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                            color = if (sel) accent else Color(0xFFCBD5E1)
                        )
                    }
                }
            }

            // Artistic Paper & Botanical Frame Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "خلفية وإطار فني" else "Artistic Frame",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFE2E8F0)
                )
                Switch(
                    checked = artisticFrame,
                    onCheckedChange = {
                        artisticFrame = it
                        PosterCardExporter.saveShareArtisticFrame(context, it)
                    }
                )
            }

            // Optional Show/Hide Tafsir / Footnote toggle
            if (!current.footnote.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "إظهار التفسير / الملاحظة" else "Show Tafsir / Note",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE2E8F0)
                    )
                    Switch(
                        checked = showFootnote,
                        onCheckedChange = { showFootnote = it }
                    )
                }
            }

            // Share CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        PosterCardExporter.exportEditorialCardNow(
                            context = context,
                            request = current,
                            style = style,
                            aspect = aspect,
                            showFootnote = showFootnote,
                            artisticFrame = artisticFrame
                        )
                        PosterCardExporter.dismissPreview()
                    }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, tint = Color(0xFF0E1117), modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = if (isArabic) "مشاركة البطاقة" else "Share Card",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF0E1117)
                )
            }
        }
    }
}
