package tarneeb.presentation.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF151515)
val PanelDark = Color(0xFF262626)
val PanelMid = Color(0xFF333333)
val PanelLight = Color(0xFF454545)
val GoldA = Color(0xFFFFC21A)
val GoldB = Color(0xFFB07A00)
val GoldDim = Color(0xFF7A5A12)
val BtnGreen = Color(0xFF47B21B)
val BtnGreenDark = Color(0xFF2E7D12)
val BtnRed = Color(0xFFE53935)
val BtnBlue = Color(0xFF1E6BE6)
val BtnYellow = Color(0xFFFFC21A)
val TextSoft = Color(0xFFD0D0D0)

// kept for older call sites
val TableGreen = Color(0xFF0B6E4F)
val TableGreenDark = Color(0xFF085339)
val Gold = GoldA

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = GoldA,
            secondary = GoldB,
            background = BgDark,
            surface = PanelDark,
        ),
        content = content,
    )
}
