package tarneeb.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tarneeb.presentation.GameUiState
import tarneeb.presentation.GameViewModel
import tarneeb.presentation.ShopCatalog

@Composable
fun HomeScreen(ui: GameUiState, vm: GameViewModel? = null) {
    Shell(ui, vm) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Profile card
                Panel(Modifier.fillMaxWidth().weight(1f)) {
                    Row(Modifier.fillMaxSize().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AvatarArt(avatarColor(ui.shop.selectedAvatar), 74.dp, variant = 0, frame = GoldA)
                        Column {
                            Text("Player", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Text("Red Masry • offline", color = TextSoft, fontSize = 13.sp)
                        }
                    }
                }
                // Daily streak strip (placeholder)
                Panel(Modifier.fillMaxWidth().weight(1f)) {
                    Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.Center) {
                        Text("Daily streak", color = GoldA, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Gap(h = 6.dp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri").forEachIndexed { i, d ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.size(18.dp).clip(RoundedCornerShape(9.dp)).background(if (i < 5) BtnGreen else PanelLight))
                                    Text(d, color = TextSoft, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
            Column(Modifier.weight(1.5f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Banner with original art
                Panel(Modifier.fillMaxWidth().weight(2f), gold = true) {
                    Row(Modifier.fillMaxSize().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                        Row(horizontalArrangement = Arrangement.spacedBy(-18.dp)) {
                            val style = CardStyles.of(ui.shop.selectedCard)
                            androidx.compose.runtime.CompositionLocalProvider(LocalCardStyle provides style) {
                                listOf(tarneeb.domain.model.Card(tarneeb.domain.model.Suit.DIAMONDS, 10), tarneeb.domain.model.Card(tarneeb.domain.model.Suit.CLUBS, 12),
                                    tarneeb.domain.model.Card(tarneeb.domain.model.Suit.HEARTS, 13), tarneeb.domain.model.Card(tarneeb.domain.model.Suit.SPADES, 14)).forEach { CardView(it, width = 52.dp) }
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("طرنيب", color = GoldA, fontWeight = FontWeight.Bold, fontSize = 40.sp)
                            Text("RED MASRY", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
                if (ui.hasSavedGame) ActionButton("Resume Game", BtnYellow, Modifier.fillMaxWidth().height(46.dp), fontSize = 20, textColor = Color.Black) { vm?.resumeGame() }
                ActionButton("Offline  New Game", BtnGreen, Modifier.fillMaxWidth().height(58.dp), fontSize = 22) { vm?.goOfflineSetup() }
            }
        }
    }
}

fun avatarColor(id: String): Color = Color(ShopCatalog.byId[id]?.color ?: 0xFF29B6F6)
