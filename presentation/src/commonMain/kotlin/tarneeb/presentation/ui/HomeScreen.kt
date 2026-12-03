package tarneeb.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tarneeb.domain.model.MatchMode

@Composable
fun HomeScreen(
    mode: MatchMode,
    onSelectMode: (MatchMode) -> Unit = {},
    onPlay: () -> Unit = {},
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("طرنيب", style = MaterialTheme.typography.displayLarge, color = TableGreen)
            Spacer(Modifier.height(4.dp))
            Text("الطرنيب المصري", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(40.dp))
            Text("نقاط الماتش", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MatchMode.entries.forEach { m ->
                    FilterChip(selected = m == mode, onClick = { onSelectMode(m) }, label = { Text("${m.target}") })
                }
            }
            Spacer(Modifier.height(48.dp))
            Button(onClick = onPlay, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("العب ضد الكمبيوتر", fontSize = 20.sp)
            }
        }
    }
}
