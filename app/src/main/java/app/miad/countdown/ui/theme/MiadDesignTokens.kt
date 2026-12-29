package app.miad.countdown.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Shared "Calm Luxury Glass" design tokens for Miad (v23.0+).
 * Enforces consistent corner radii, glass elevation, horizontal gutters,
 * dock clearance, and snappy 220ms motion across all 5 sanctuary screens.
 */
object MiadDesignTokens {
    val HeroRadius = 24.dp
    val CardRadius = 20.dp
    val TileRadius = 14.dp
    val PillRadius = 100.dp

    val HeroShape = RoundedCornerShape(HeroRadius)
    val CardShape = RoundedCornerShape(CardRadius)
    val TileShape = RoundedCornerShape(TileRadius)
    val PillShape = RoundedCornerShape(PillRadius)

    val ScreenPaddingH = 18.dp
    val DockBottomClearance = 96.dp
    val SectionSpacing = 14.dp

    val HeroBorderWidth = 0.9.dp
    val CardBorderWidth = 0.8.dp

    const val HeroSurfaceAlpha = 0.22f
    const val CardSurfaceAlpha = 0.14f
    const val TabTransitionMs = 220
}
