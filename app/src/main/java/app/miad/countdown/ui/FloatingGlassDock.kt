package app.miad.countdown.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    val dockBg = if (isLightTheme) {
        Color(0xEBFFFFFF)
    } else {
        Color(0xE00D111B)
    }
    val dockBorderBrush = Brush.verticalGradient(
        if (isLightTheme) {
            listOf(Color.White.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.12f))
        } else {
            listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f))
        }
    )
    val inactiveInk = if (isLightTheme) {
        Color(0xFF475569)
    } else {
        Color.White.copy(alpha = 0.58f)
    }
    val activeInk = if (isLightTheme) Color(0xFF0F172A) else Color(0xFFFAF8F5)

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
                .shadow(
                    elevation = if (isLightTheme) 12.dp else 18.dp,
                    shape = RoundedCornerShape(100.dp),
                    ambientColor = Color.Black.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.45f)
                )
                .clip(RoundedCornerShape(100.dp))
                .background(dockBg)
                .border(1.dp, dockBorderBrush, RoundedCornerShape(100.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val pillBg by animateColorAsState(
                    targetValue = if (selected) accent.copy(alpha = if (isLightTheme) 0.18f else 0.24f) else Color.Transparent,
                    animationSpec = tween(220),
                    label = "dock_pill_bg"
                )
                val pillBorder by animateColorAsState(
                    targetValue = if (selected) accent.copy(alpha = 0.58f) else Color.Transparent,
                    animationSpec = tween(220),
                    label = "dock_pill_border"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) accent else inactiveInk,
                    animationSpec = tween(200),
                    label = "dock_icon_tint"
                )
                val labelColor by animateColorAsState(
                    targetValue = if (selected) activeInk else inactiveInk,
                    animationSpec = tween(200),
                    label = "dock_label_color"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.08f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "dock_icon_scale"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(100.dp))
                        .background(pillBg)
                        .border(
                            width = 1.dp,
                            color = pillBorder,
                            shape = RoundedCornerShape(100.dp)
                        )
                        .miadPressable(scaleDown = 0.94f) {
                            if (!selected) {
                                onSelect(tab)
                            }
                        }
                        .padding(vertical = 7.5.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = if (isArabic) tab.labelAr else tab.labelEn,
                        tint = iconTint,
                        modifier = Modifier
                            .size(19.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                    )
                    Text(
                        text = if (isArabic) tab.labelAr else tab.labelEn,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = labelColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
