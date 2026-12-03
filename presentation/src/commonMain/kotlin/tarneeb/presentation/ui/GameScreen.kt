package tarneeb.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tarneeb.domain.model.Bid
import tarneeb.domain.model.Card
import tarneeb.domain.model.MatchMode
import tarneeb.domain.model.Multiplier
import tarneeb.domain.model.Phase
import tarneeb.domain.model.Strain
import tarneeb.domain.model.teamOf
import tarneeb.presentation.GameUiState

fun bidLabel(bid: Bid): String =
    (if (bid.isKabout) "كبوت" else "${bid.tricksNeeded}") + " " + strainLabel(bid.strain)

fun seatLabel(seat: Int): String = when (seat) {
    0 -> "انت"
    2 -> "شريكك"
    else -> "خصم"
}

@Composable
fun GameScreen(
    ui: GameUiState,
    onBid: (Bid) -> Unit = {},
    onPass: () -> Unit = {},
    onDouble: () -> Unit = {},
    onRedouble: () -> Unit = {},
    onDeclineDouble: () -> Unit = {},
    onPlayCard: (Card) -> Unit = {},
    onNextRound: () -> Unit = {},
    onNewMatch: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    Surface(Modifier.fillMaxSize(), color = TableGreen) {
        Column(Modifier.fillMaxSize()) {
            ScoreBar(ui, onBack)
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp)) {
                SeatsRow(ui, Modifier.align(Alignment.TopCenter).fillMaxWidth())
                TrickArea(ui, Modifier.align(Alignment.Center))
            }
            when {
                ui.winner != null -> MatchEndPanel(ui, onNewMatch, onBack)
                ui.redeal -> RedealPanel(onNextRound)
                ui.roundScore != null -> RoundEndPanel(ui, onNextRound)
                ui.phase == Phase.BIDDING && ui.turn == ui.humanSeat -> BiddingPanel(ui, onBid, onPass)
                ui.phase == Phase.DOUBLING && ui.turn == ui.humanSeat ->
                    DoublingPanel(ui, onDouble, onRedouble, onDeclineDouble)
                else -> StatusLine(ui)
            }
            HandRow(ui, onPlayCard)
        }
    }
}

@Composable
private fun ScoreBar(ui: GameUiState, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(TableGreenDark).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onBack) { Text("خروج", color = Color.White) }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "إحنا ${ui.scores[0]}  :  ${ui.scores[1]} هما",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp,
            )
            Text(
                "الهدف ${ui.mode.target} • الجولة ${ui.roundNumber}" +
                    (ui.highBid?.let { " • ${bidLabel(it)}" } ?: "") +
                    when (ui.multiplier) {
                        Multiplier.DOUBLED -> " • دبل"
                        Multiplier.REDOUBLED -> " • ريدبل"
                        else -> ""
                    },
                color = Color(0xFFE0F2E9), fontSize = 12.sp,
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            "لمة ${ui.tricksWon[0]} : ${ui.tricksWon[1]}",
            color = Color.White, fontSize = 13.sp,
        )
    }
}

@Composable
private fun SeatsRow(ui: GameUiState, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly) {
        for (seat in listOf(1, 2, 3)) {
            val isTurn = ui.turn == seat
            val isBidder = ui.bidder == seat
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isTurn) Gold else Color(0x33000000),
                ) {
                    Text(
                        seatLabel(seat) +
                            (if (seat == ui.dealer) " (الموزع)" else "") +
                            (if (isBidder) " • زايد" else ""),
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row { repeat(minOf(ui.hands[seat].size, 5)) { CardBack() } }
                Text("${ui.hands[seat].size} كارت", color = Color(0xFFE0F2E9), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun TrickArea(ui: GameUiState, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(230.dp)) {
        if (ui.table.isEmpty()) {
            Text(
                when (ui.phase) {
                    Phase.BIDDING -> "المزايدة شغالة..."
                    Phase.DOUBLING -> "مرحلة الدبل..."
                    else -> ""
                },
                color = Color(0x99FFFFFF),
                modifier = Modifier.align(Alignment.Center),
            )
        }
        val positions = mapOf(
            2 to Alignment.TopCenter,
            1 to Alignment.CenterStart,
            3 to Alignment.CenterEnd,
            0 to Alignment.BottomCenter,
        )
        for ((seat, card) in ui.table) {
            val align = positions[seat] ?: Alignment.Center
            Column(Modifier.align(align), horizontalAlignment = Alignment.CenterHorizontally) {
                CardView(card)
                Text(seatLabel(seat), color = Color(0xCCFFFFFF), fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun StatusLine(ui: GameUiState) {
    val msg = when {
        ui.phase == Phase.BIDDING -> "${seatLabel(ui.turn)} بيزايد..."
        ui.phase == Phase.DOUBLING -> "${seatLabel(ui.turn)} بيفكر في الدبل..."
        ui.phase == Phase.PLAYING -> "دور ${seatLabel(ui.turn)}..."
        else -> ""
    }
    Text(
        msg,
        color = Color.White,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    )
}

@Composable
private fun BiddingPanel(ui: GameUiState, onBid: (Bid) -> Unit, onPass: () -> Unit) {
    var level by remember { mutableIntStateOf(1) }
    var strain by remember { mutableStateOf(defaultStrain()) }
    val candidate = Bid(level, strain)
    val canBid = ui.highBid == null || candidate > ui.highBid
    Surface(color = Color(0xFF083D2C)) {
        Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "دورك في المزايدة" + (ui.highBid?.let { " • أعلى مزايدة: ${bidLabel(it)} (${seatLabel(ui.bidder)})" } ?: ""),
                color = Color.White, fontSize = 13.sp,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (1..7).forEach { l ->
                    FilterChip(
                        selected = level == l,
                        onClick = { level = l },
                        label = { Text(if (l == 7) "كبوت" else "${6 + l}", fontSize = 12.sp) },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Strain.entries.forEach { s ->
                    FilterChip(
                        selected = strain == s,
                        onClick = { strain = s },
                        label = { Text(strainLabel(s), fontSize = 13.sp) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onPass, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                    Text("باس")
                }
                Button(onClick = { if (canBid) onBid(candidate) }, enabled = canBid) {
                    Text("زايد ${bidLabel(candidate)}")
                }
            }
        }
    }
}

private fun defaultStrain() = Strain.SPADES

@Composable
private fun DoublingPanel(
    ui: GameUiState,
    onDouble: () -> Unit,
    onRedouble: () -> Unit,
    onDeclineDouble: () -> Unit,
) {
    Surface(color = Color(0xFF083D2C)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (ui.humanSeat == ui.bidder && ui.multiplier == Multiplier.DOUBLED) {
                Text("اتعملك دبل على ${ui.highBid?.let { bidLabel(it) } ?: ""}! تردبل؟", color = Color.White)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onDeclineDouble, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Text("لا، كمّل") }
                    Button(onClick = onRedouble, colors = ButtonDefaults.buttonColors(containerColor = Gold)) { Text("ريدبل") }
                }
            } else {
                Text("${seatLabel(ui.bidder)} زايد ${ui.highBid?.let { bidLabel(it) } ?: ""}. تدبل؟", color = Color.White)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onDeclineDouble, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Text("مش هدبل") }
                    Button(onClick = onDouble, colors = ButtonDefaults.buttonColors(containerColor = Gold)) { Text("دبل") }
                }
            }
        }
    }
}

@Composable
private fun RedealPanel(onNextRound: () -> Unit) {
    Surface(color = Color(0xFF083D2C)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("كل اللاعبين عدّوا، توزيعة جديدة", color = Color.White)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onNextRound) { Text("وزّع من جديد") }
        }
    }
}

@Composable
private fun RoundEndPanel(ui: GameUiState, onNextRound: () -> Unit) {
    val s = ui.roundScore ?: return
    val ours = s.points[0]
    val theirs = s.points[1]
    Surface(color = Color(0xFF083D2C)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                (if (s.success) "المزايد نجح" else "المزايد وقع") +
                    (if (s.massive) " • ماسيف!" else "") +
                    " • ${bidLabel(s.bid)}",
                color = Color.White, fontWeight = FontWeight.Bold,
            )
            Text(
                "إحنا ${if (ours >= 0) "+$ours" else "$ours"}  •  هما ${if (theirs >= 0) "+$theirs" else "$theirs"}",
                color = Color(0xFFE0F2E9),
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = onNextRound) { Text("الجولة الجاية") }
        }
    }
}

@Composable
private fun MatchEndPanel(ui: GameUiState, onNewMatch: () -> Unit, onBack: () -> Unit) {
    val weWon = ui.winner == teamOf(ui.humanSeat)
    Surface(color = if (weWon) Color(0xFF1B5E20) else Color(0xFF5D1F1F)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (weWon) "كسبتو الماتش! 🎉" else "خسرتوا الماتش",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp,
            )
            Text("النتيجة النهائية: إحنا ${ui.scores[0]} : ${ui.scores[1]} هما", color = Color(0xFFE0F2E9))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onBack, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Text("القائمة") }
                Button(onClick = onNewMatch) { Text("ماتش جديد") }
            }
        }
    }
}

@Composable
private fun HandRow(ui: GameUiState, onPlayCard: (Card) -> Unit) {
    val hand = ui.hands[ui.humanSeat]
    Surface(color = TableGreenDark) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            if (ui.phase == Phase.PLAYING && ui.turn == ui.humanSeat) {
                Text(
                    "دورك، العب كارت",
                    color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                )
            }
            LazyRow(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(hand) { card ->
                    val playable = ui.phase == Phase.PLAYING && ui.turn == ui.humanSeat && card in ui.legalNow
                    CardView(card, enabled = playable || ui.phase != Phase.PLAYING, onClick = { onPlayCard(card) })
                }
            }
        }
    }
}
