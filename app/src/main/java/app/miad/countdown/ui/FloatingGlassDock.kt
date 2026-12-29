package app.miad.countdown.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class MainTab(
    val icon: ImageVector,
    val labelAr: String,
    val labelEn: String
) {
    COUNTDOWN(Icons.Rounded.Schedule, "ميعاد", "Miad"),
    WEATHER(Icons.Rounded.Cloud, "الطقس", "Weather"),
    PRAYER(Icons.Rounded.Explore, "الصلاة", "Prayer"),
    QURAN(Icons.AutoMirrored.Rounded.MenuBook, "القرآن", "Quran"),
    ADHKAR(Icons.Rounded.AutoAwesome, "أذكار", "Adhkar")
}

@Composable
fun FloatingGlassDock(
    activeTab: MainTab,
    isArabic: Boolean,
    isLightTheme: Boolean,
    accent: Color,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val dockBg = if (isLightTheme) {
        Color(0xE8FFFFFF)
    } else {
        Color(0xD811131B)
    }
    val dockBorder = if (isLightTheme) {
        Color.Black.copy(alpha = 0.10f)
    } else {
        Color.White.copy(alpha = 0.15f)
    }
    val inactiveInk = if (isLightTheme) {
        Color(0xFF475569)
    } else {
        Color.White.copy(alpha = 0.62f)
    }
    val activeInk = if (isLightTheme) Color(0xFF0F172A) else Color.White

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(100.dp))
                .background(dockBg)
                .border(1.dp, dockBorder, RoundedCornerShape(100.dp))
                .padding(horizontal = 5.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == activeTab
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(100.dp))
                        .background(
                            if (selected) accent.copy(alpha = if (isLightTheme) 0.18f else 0.24f)
                            else Color.Transparent
                        )
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) accent.copy(alpha = 0.55f) else Color.Transparent,
                            shape = RoundedCornerShape(100.dp)
                        )
                        .clickable {
                            if (!selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(tab)
                            }
                        }
                        .padding(vertical = 6.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = if (isArabic) tab.labelAr else tab.labelEn,
                        tint = if (selected) accent else inactiveInk,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = if (isArabic) tab.labelAr else tab.labelEn,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) activeInk else inactiveInk,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
