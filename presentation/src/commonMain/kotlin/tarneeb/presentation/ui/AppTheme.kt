package tarneeb.presentation.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val TableGreen = Color(0xFF0B6E4F)
val TableGreenDark = Color(0xFF085339)
val Gold = Color(0xFFD4A017)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = TableGreen,
            secondary = Gold,
            background = Color(0xFFF5F5F0),
        ),
        content = content,
    )
}
