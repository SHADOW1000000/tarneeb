package tarneeb.presentation.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import tarneeb.domain.model.*
import tarneeb.presentation.GameUiState
import tarneeb.presentation.GameViewModel
import tarneeb.presentation.ShopCatalog
import tarneeb.presentation.ShopCategory

fun bidLabel(bid: Bid): String =
    (if (bid.isKabout) "13" else "${bid.level}") + " " + (if (bid.strain == Strain.SANS) "SUN" else suitSymbol(bid.strain.trump!!))

fun seatName(seat: Int): String = when (seat) {
    0 -> "You"
    2 -> "Partner"
    1 -> "Bot 1"
    else -> "Bot 3"
}

private val seatColors = mapOf(1 to Color(0xFFE57373), 2 to Color(0xFFF48FB1), 3 to Color(0xFFBA68C8))

@Composable
fun GameScreen(ui: GameUiState, vm: GameViewModel? = null, historyShown: Boolean = false) {
    var settingsOpen by remember { mutableStateOf(false) }
    var chatOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(historyShown) }
    val table = TableStyles.of(ui.shop.selectedTable)
    androidx.compose.runtime.CompositionLocalProvider(LocalCardStyle provides CardStyles.of(ui.shop.selectedCard)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(TableStyles.brush(table))) {
            val w = maxWidth.value
            val h = maxHeight.value
            // Diagonal streak, like the real table texture
            Canvas(Modifier.fillMaxSize()) {
                val p = Path().apply {
                    moveTo(size.width * 0.78f, 0f); lineTo(size.width * 0.92f, 0f); lineTo(size.width * 0.55f, size.height); lineTo(size.width * 0.45f, size.height); close()
                }
                drawPath(p, table.streak)
            }
            // ---- grid: seat centers on a symmetric layout (fractions of the safe width / height) ----
            val inset = LocalSafeInsets.current.side
            val sw = w - 2 * inset
            val colL = inset + sw * 0.10f              // left column: you (top) and your left opponent
            val colR = w - inset - sw * 0.10f          // right column: mirror of the left one
            val rowTop = h * 0.085f                    // top edge of the top row
            val rowMid = h * 0.37f                     // top edge of the opponents' row (same for both)
            val av = 56f                               // avatar size
            val seatTop = mapOf(                       // top-left of each avatar
                0 to Offset(colL - av / 2, rowTop),
                2 to Offset(w / 2 - av / 2, rowTop),
                3 to Offset(colL - av / 2, rowMid),
                1 to Offset(colR - av / 2, rowMid),
            )
            val tableCenter = Offset(w / 2, h * 0.50f)
            val handTop = h * 0.74f
            for (seat in 0..3) SeatView(ui, seat, seatTop.getValue(seat), vm)
            // Revealed partner cards (only for the caller who earned the reveal)
            if (ui.revealedCards.isNotEmpty()) {
                Column(Modifier.offset((w / 2 + 78f).dp, (rowTop + 2f).dp)) {
                    Text("Partner's cards", color = GoldA, fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) { ui.revealedCards.forEach { CardView(it, width = 28.dp) } }
                }
            }
            ScoreCounter(ui, Modifier.offset((w / 2 - 31f - 170f).dp, (rowTop - 2f).dp).clickable { historyOpen = !historyOpen })
            // Top right: the called suit with each team's tricks / goal, and the last collected trick
            if (ui.highBid != null && ui.phase != Phase.BIDDING && ui.phase != Phase.REVEAL && ui.phase != Phase.DOUBLING) {
                TrumpCounts(ui, Modifier.offset((w - inset - 56f).dp, (rowTop - 2f).dp))
            }
            if (ui.lastTrick.isNotEmpty()) LastTrickPanel(ui.lastTrick, Modifier.offset((w - inset - 56f - 108f).dp, (rowTop - 2f).dp))
            // Played cards in the middle, swept to the winner when the trick is complete
            PlayedCards(ui, tableCenter, seatTop.mapValues { (_, o) -> Offset(o.x + av / 2, o.y + av / 2) })
            // Gear (settings) under the left column, like the real game
            Box(
                Modifier.offset((colL - 20f).dp, (h * 0.60f).dp).size(40.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF8B1E1E))
                    .border(1.dp, Color(0xFFFF8A80), RoundedCornerShape(8.dp)).clickable { settingsOpen = true },
                contentAlignment = Alignment.Center,
            ) { GearIcon(26.dp, Color(0xFFFFB3B3)) }
            // Chat button next to the human avatar, below its name
            Box(
                Modifier.offset((colL + av / 2 + 6f).dp, (rowTop + av - 8f).dp).size(30.dp).clip(RoundedCornerShape(15.dp)).background(Color(0xFF2B2B2B)).border(1.dp, Color(0xFF777777), RoundedCornerShape(15.dp))
                    .clickable { chatOpen = !chatOpen },
                contentAlignment = Alignment.Center,
            ) { ChatIcon(18.dp, Color.White) }
            // Hand: the 13 cards span the whole screen width (edge to edge)
            HandRow(ui, vm, Modifier.align(Alignment.BottomCenter), h)
            // Status
            if (ui.winner == null && !ui.redeal && ui.turn != ui.humanSeat && ui.turn >= 0) {
                Text(
                    "${seatName(ui.turn)} " + when (ui.phase) { Phase.BIDDING -> "is bidding..."; Phase.DOUBLING -> "is thinking about double..."; Phase.REVEAL -> "is looking..."; else -> "is playing..." },
                    color = Color(0xCCFFFFFF), fontSize = 12.sp, modifier = Modifier.align(Alignment.TopCenter).offset(y = (handTop - 18f).dp),
                )
            }
            // Center panels. The bidding popup shrinks to fit between the seats and above the hand.
            val popupTop = h * 0.32f
            Box(Modifier.align(Alignment.TopCenter).offset(y = popupTop.dp)) {
                when {
                    // The winner screen uses the whole table area: the hands are empty, and FitBox keeps it inside the
                    // window on small screens instead of cutting the button off.
                    ui.winner != null -> FitBox(sw * 0.56f, h - popupTop - 6f) { MatchEndPanel(ui, vm) }
                    // Safety net only: a finished round that somehow has no next deal still gets a way forward. In
                    // normal play the next round is dealt before anything is published, so this never appears.
                    ui.phase == Phase.FINISHED -> ActionButton("NEXT ROUND", BtnGreen, Modifier.width(200.dp), fontSize = 15) { vm?.nextRound() }
                    ui.redeal -> RedealPanel()
                    ui.doubleAsk -> DoubleAskPanel(vm)
                    ui.phase == Phase.BIDDING && ui.turn == ui.humanSeat -> FitBox(sw * 0.52f, handTop - popupTop + h * 0.03f) { BiddingPopup(ui, vm) }
                    ui.phase == Phase.REVEAL && ui.turn == ui.humanSeat -> FitBox(sw * 0.52f, handTop - popupTop + h * 0.03f) { RevealPanel(ui, vm) }
                    ui.phase == Phase.DOUBLING && ui.turn == ui.humanSeat -> FitBox(sw * 0.52f, handTop - popupTop + h * 0.03f) { DoublingPanel(ui, vm) }
                }
            }
            if (historyOpen) Box(Modifier.offset((w / 2 - 31f - 190f).dp, (rowTop + 42f).dp)) { HistoryPanel(ui, (h * 0.62f)) { historyOpen = false } }
            if (chatOpen) ChatPanel(ui, vm) { chatOpen = false }
            if (settingsOpen) SettingsPanel(ui, vm) { settingsOpen = false }
        }
    }
}

// ---------------------------------------------------------------- seats

@Composable
private fun TrickBadge(n: Int) {
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xAA000000)).padding(horizontal = 5.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.size(11.dp, 15.dp).clip(RoundedCornerShape(2.dp)).background(Color.White))
        Text("$n", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun DakekTag(level: DakekLevel) {
    val (txt, bg, fg) = when (level) {
        DakekLevel.RED -> Triple("RED DAKEK", Color(0xFFD32F2F), Color.White)
        DakekLevel.ZERO -> Triple("DAKEK 0", Color(0xFF8E0000), Color.White)
        else -> Triple("JUST DAKEK", GoldA, Color.Black)
    }
    Box(Modifier.clip(RoundedCornerShape(3.dp)).background(bg).padding(horizontal = 5.dp, vertical = 1.dp)) {
        Text(txt, color = fg, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun Bubble(text: String, chat: Boolean) {
    val signal = text == "HELPER" || text.startsWith("JUST IN")
    val bg = if (chat) Color.White else when {
        text == "PASS" -> GoldA
        signal -> BtnBlue
        else -> Color(0xFFEDEDED)
    }
    val fg = if (signal) Color.White else Color.Black
    Box(Modifier.clip(RoundedCornerShape(5.dp)).background(bg).padding(horizontal = 6.dp, vertical = 2.dp)) {
        // A call shows its suit as a coloured chip; anything else is plain text.
        val at = text.indexOfFirst { strainOfSymbol(it) != null }
        if (at < 0) {
            Text(text, color = fg, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (at > 0) Text(text.substring(0, at).trimEnd() + " ", color = fg, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                SuitChip(strainOfSymbol(text[at])!!, 12)
                if (at < text.length - 1) Text(text.substring(at + 1), color = fg, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SeatView(ui: GameUiState, seat: Int, pos: Offset, vm: GameViewModel?) {
    val isTurn = ui.turn == seat
    val avatarColor = if (seat == ui.humanSeat) avatarColor(ui.shop.selectedAvatar) else seatColors[seat] ?: Color.Gray
    val info: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), horizontalAlignment = if (seat == 1) Alignment.End else Alignment.Start) {
            TrickBadge(ui.tricksBySeat.getOrElse(seat) { 0 })
            ui.dakekTags.getOrNull(seat)?.takeIf { it != DakekLevel.DAKEK }?.let { DakekTag(it) }
            if (seat == ui.dealer) Text("dealer", color = Color(0xCCFFFFFF), fontSize = 10.sp)
        }
    }
    Box(Modifier.offset(pos.x.dp, pos.y.dp)) {
        Row(
            // The avatar always sits exactly at pos; the badges hang to the right (left side for Bot 1).
            Modifier.layout { m, c ->
                val p = m.measure(c.copy(maxWidth = androidx.compose.ui.unit.Constraints.Infinity))
                val shift = if (seat == 1) p.width - 56.dp.roundToPx() else 0
                layout(56.dp.roundToPx(), p.height) { p.place(-shift, 0) }
            },
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top,
        ) {
            if (seat == 1) info()
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AvatarArt(avatarColor, 56.dp, variant = seat, frame = if (isTurn) BtnGreen else GoldDim)
                Text(seatName(seat), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
            }
            if (seat != 1) info()
        }
        // Bid / pass bubble and chat bubble above the avatar
        val bubble = ui.chat[seat] ?: ui.bubbles[seat]
        if (bubble != null) {
            Box(Modifier.offset(x = if (seat == 1) (-30).dp else if (seat == 3) (-10).dp else 40.dp, y = (-20).dp)) { Bubble(bubble, ui.chat[seat] != null) }
        }
        if (seat == ui.humanSeat && ui.timeLeft != null) {
            Box(Modifier.offset(x = 40.dp, y = 34.dp).clip(RoundedCornerShape(10.dp)).background(BtnRed).padding(horizontal = 6.dp, vertical = 1.dp)) {
                Text("${ui.timeLeft}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

/** Drop-down game history: one row per finished round with each team's call (tricks won / needed), made-or-not marker and running score. */
@Composable
private fun HistoryPanel(ui: GameUiState, maxHeight: Float, onClose: () -> Unit) {
    val green = Color(0xFF3DDC3D)
    PopupFrame(Modifier.width(380.dp).clickable { onClose() }) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.width(26.dp))
                Text("US", Modifier.weight(1f), color = green, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
                Text("THEM", Modifier.weight(1f), color = Color(0xFFFF5252), fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
            }
            Gap(h = 4.dp)
            if (ui.history.isEmpty()) {
                Text("No rounds finished yet", color = TextSoft, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
            } else {
                val totals = IntArray(2)
                Column(Modifier.heightIn(max = (maxHeight - 90f).dp).verticalScroll(rememberScrollState())) {
                    ui.history.forEachIndexed { i, s ->
                        totals[0] += s.points[0]; totals[1] += s.points[1]
                        val t0 = totals[0]; val t1 = totals[1]
                        Row(Modifier.fillMaxWidth().background(if (i % 2 == 0) Color(0x22FFFFFF) else Color.Transparent).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}", Modifier.width(26.dp), color = Color(0xFFBDBDBD), fontSize = 12.sp, textAlign = TextAlign.Center)
                            for (team in 0..1) {
                                val bidder = s.bidderTeam == team
                                val made = if (bidder) s.success else !s.success
                                val tricks = if (bidder) s.bidderTricks else 13 - s.bidderTricks
                                val goal = if (bidder) s.bid.tricksNeeded else 14 - s.bid.tricksNeeded
                                val total = if (team == 0) t0 else t1
                                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (made && s.points[team] > 0) "▲" else if (bidder && !s.success) "▼" else "○",
                                        color = if (made && s.points[team] > 0) green else if (bidder && !s.success) Color(0xFFFF5252) else Color(0xFFFFB300), fontSize = 11.sp)
                                    Text("$total", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("$tricks/$goal", color = Color(0xFFDDDDDD), fontSize = 12.sp)
                                        if (bidder) SuitChip(s.bid.strain, 12)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Text("▲  tap to close", Modifier.fillMaxWidth().padding(top = 4.dp), color = Color(0xFF9E9E9E), fontSize = 10.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun TrumpCounts(ui: GameUiState, modifier: Modifier) {
    val bid = ui.highBid ?: return
    val bidderTeam = teamOf(ui.bidder)
    val need = bid.tricksNeeded
    Column(modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SuitGlyph(bid.strain, 26)
        for (team in 0..1) {
            val goal = if (team == bidderTeam) need else 14 - need
            Text("${ui.tricksWon.getOrElse(team) { 0 }}/$goal", color = if (team == 0) Color(0xFF3DDC3D) else Color(0xFFFF5252), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

/** The previous trick's four cards, laid out by seat in a small box (you at the bottom, partner on top). */
@Composable
private fun LastTrickPanel(plays: List<Pair<Int, Card>>, modifier: Modifier) {
    val cw = 26f
    val ch = cw * 1.42f
    val slots = mapOf(0 to Offset(37f, 38f), 2 to Offset(37f, 2f), 3 to Offset(8f, 20f), 1 to Offset(66f, 20f))
    Box(modifier.size(104.dp, 84.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x99000000)).border(1.dp, Color(0xFF444444), RoundedCornerShape(8.dp))) {
        for ((seat, card) in plays) {
            val o = slots.getValue(seat)
            CardView(card, Modifier.offset(o.x.dp, o.y.dp), width = cw.dp)
        }
    }
}

@Composable
private fun ScoreCounter(ui: GameUiState, modifier: Modifier) {
    Column(modifier.width(150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF7A1F1F)).border(1.dp, Color(0xFFFF8A80), RoundedCornerShape(6.dp))) {
            Box(Modifier.background(Color(0xFFEEEEEE)).padding(horizontal = 8.dp, vertical = 3.dp), contentAlignment = Alignment.Center) {
                Text("${ui.roundNumber}", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Column(Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                Text("US   ${ui.scores[0]}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("THEM ${ui.scores[1]}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Box(Modifier.padding(end = 8.dp).align(Alignment.CenterVertically)) {
                Text("/${ui.mode.target}", color = Color(0xFFFFCDD2), fontSize = 11.sp)
            }
        }
        val contract = ui.highBid
        if (contract != null && ui.phase != Phase.BIDDING) {
            Gap(h = 3.dp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Bid", color = Color.White, fontSize = 11.sp)
                CallLabel(contract, Color.White, 12)
                Text("(${seatName(ui.bidder)})" + when (ui.multiplier) { Multiplier.DOUBLED -> " x2"; Multiplier.REDOUBLED -> " x4"; else -> "" },
                    color = Color.White, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}

// ---------------------------------------------------------------- played cards

@Composable
private fun PlayedCards(ui: GameUiState, center: Offset, seatCenters: Map<Int, Offset>) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(ui.collectingTo, ui.table.size) {
        if (ui.collectingTo != null) { progress.snapTo(0f); delay(450); progress.animateTo(1f, tween(450)) } else progress.snapTo(0f)
    }
    val cw = 44f
    val ch = cw * 1.42f
    val slots = mapOf(0 to Offset(0f, 30f), 2 to Offset(0f, -30f), 3 to Offset(-38f, 0f), 1 to Offset(38f, 0f))
    for ((seat, card) in ui.table) {
        val slot = slots.getValue(seat)
        val from = Offset(center.x + slot.x, center.y + slot.y)
        val target = ui.collectingTo?.let { seatCenters[it] }
        val p = if (target != null) progress.value else 0f
        val x = from.x + ((target?.x ?: from.x) - from.x) * p - cw / 2
        val y = from.y + ((target?.y ?: from.y) - from.y) * p - ch / 2
        CardView(card, Modifier.offset(x.dp, y.dp).alpha(1f - 0.5f * p), width = cw.dp)
    }
}

// ---------------------------------------------------------------- hand

@Composable
private fun HandRow(ui: GameUiState, vm: GameViewModel?, modifier: Modifier, screenH: Float) {
    val hand = ui.hands[ui.humanSeat]
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val total = maxWidth.value                       // the real, full width (edge to edge)
        val n = hand.size.coerceAtLeast(1)
        // Card size is limited by height (cards use about a quarter of the screen); then the 13 cards are spread to span the whole width.
        val cardW = minOf(total / 6.5f, screenH * 0.36f / 1.42f).coerceAtLeast(40f)
        val step = if (n > 1) ((total - cardW) / (n - 1)).coerceAtMost(cardW * 0.95f) else 0f
        val used = cardW + step * (n - 1)
        val startX = (total - used) / 2
        val cardH = cardW * 1.42f
        val shown = cardH * 0.80f                        // the bottom fifth is cut off by the screen edge
        Box(Modifier.fillMaxWidth().height(shown.dp)) {
            hand.forEachIndexed { i, card ->
                val myTurnToPlay = ui.phase == Phase.PLAYING && ui.turn == ui.humanSeat
                val playable = myTurnToPlay && card in ui.legalNow
                CardView(
                    card, width = cardW.dp,
                    enabled = !myTurnToPlay || playable,
                    modifier = Modifier.offset((startX + step * i).dp, if (playable) 0.dp else (cardH * 0.06f).dp),
                    onClick = { vm?.play(card) },
                )
            }
        }
    }
}

/** Shrinks its content (never enlarges) so it fits inside [maxW] x [maxH] layout dp. */
@Composable
private fun FitBox(maxW: Float, maxH: Float, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content = content) { ms, _ ->
        val p = ms[0].measure(androidx.compose.ui.unit.Constraints())
        val s = minOf(1f, maxW.dp.toPx() / p.width, maxH.dp.toPx() / p.height)
        layout((p.width * s).toInt(), (p.height * s).toInt()) {
            p.placeWithLayer(0, 0) { scaleX = s; scaleY = s; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) }
        }
    }
}

// ---------------------------------------------------------------- popups

@Composable
private fun PopupFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xF2121212)).border(2.dp, Color(0xFF3A3A3A), RoundedCornerShape(12.dp)).padding(10.dp),
    ) { content() }
}

@Composable
private fun SuitGlyph(strain: Strain, size: Int, enabled: Boolean = true) {
    if (strain == Strain.SANS) SunIcon(size.dp, if (enabled) GoldA else Color(0xFF6B5A22))
    else {
        val s = strain.trump!!
        val col = if (isRedSuit(s)) Color(0xFFE53935) else Color(0xFFEDEDED)
        Text(suitSymbol(s), color = if (enabled) col else col.copy(alpha = 0.3f), fontSize = size.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BiddingPopup(ui: GameUiState, vm: GameViewModel?) {
    val legal = ui.legalBids
    val first = legal.minOrNull() ?: Bid(1, Strain.SPADES)
    var level by remember(legal) { mutableStateOf(first.level) }
    var strain by remember(legal) { mutableStateOf(first.strain) }
    val candidate = Bid(level, strain)
    val canCall = candidate in legal
    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    PopupFrame(Modifier.width(350.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val hint = dakekHint(ui)
            if (ui.confirmBid) Text("Everyone passed. Raise your bid, or CONFIRM it.", color = GoldA, fontSize = 11.sp, textAlign = TextAlign.Center)
            else if (hint != null) Text(hint, color = GoldA, fontSize = 11.sp, textAlign = TextAlign.Center)
            else if (ui.highBid != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Current:", color = TextSoft, fontSize = 11.sp)
                CallLabel(ui.highBid!!, TextSoft, 12)
                Text("(${seatName(ui.bidder)})", color = TextSoft, fontSize = 11.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                (1..7).forEach { l ->
                    val ok = legal.any { it.level == l }
                    val sel = level == l
                    Box(
                        Modifier.size(if (l == 7) 40.dp else 36.dp, 34.dp).clip(RoundedCornerShape(6.dp))
                            .background(if (sel) Color(0xFF4A4A4A) else Color.Transparent)
                            .border(if (sel) 2.dp else 0.dp, Color(0xFFCCCCCC), RoundedCornerShape(6.dp))
                            .let { if (ok) it.clickable {
                                level = l
                                // keep the suit if it is legal at this level, else pick the lowest legal suit
                                if (Bid(l, strain) !in legal) legal.filter { b -> b.level == l }.minOrNull()?.let { b -> strain = b.strain }
                            } else it },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (l == 7) "13" else "$l", color = if (ok) (if (sel) Color.White else Color(0xFFBDBDBD)) else Color(0xFF555555), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                listOf(Strain.SANS, Strain.SPADES, Strain.HEARTS, Strain.DIAMONDS, Strain.CLUBS).forEach { s ->
                    val ok = Bid(level, s) in legal
                    val sel = strain == s
                    Box(
                        Modifier.size(52.dp, 38.dp).clip(RoundedCornerShape(6.dp))
                            .background(if (sel) Color(0xFF4A4A4A) else Color.Transparent)
                            .border(if (sel) 2.dp else 0.dp, Color(0xFFCCCCCC), RoundedCornerShape(6.dp))
                            .let { if (ok) it.clickable { strain = s } else it },
                        contentAlignment = Alignment.Center,
                    ) { SuitGlyph(s, 26, ok) }
                }
            }
            ActionButton("CALL", BtnRed, Modifier.fillMaxWidth(), enabled = canCall, fontSize = 20) { vm?.bid(candidate) }
            ActionButton("X   DOUBLE", BtnBlue, Modifier.fillMaxWidth(), enabled = ui.canDouble, fontSize = 16) { vm?.doubleCall() }
            if (ui.confirmBid) {
                ActionButton("CONFIRM  ${ui.highBid?.let { bidLabel(it) } ?: ""}", BtnGreen, Modifier.fillMaxWidth(), fontSize = 18) { vm?.confirmBid() }
            } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ActionButton("PASS", BtnYellow, Modifier.weight(1f), textColor = Color.Black, fontSize = 15) { vm?.pass() }
                ActionButton("HELPER", BtnBlue, Modifier.weight(1.1f), enabled = ui.canHelper, fontSize = 15) { vm?.helper() }
            }
        }
    }
    // Side panel to the right of the popup: JUST IN and the optional plain-Dakek announcement
    if (!ui.confirmBid) PopupFrame(Modifier.width(118.dp).fillMaxHeight()) {
        Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            ActionButton("JUST IN", Color(0xFF00897B), Modifier.fillMaxWidth(), enabled = ui.canJustIn, fontSize = 14) { vm?.justIn() }
            ActionButton("JUST DAKEK", Color(0xFFEF6C00), Modifier.fillMaxWidth(), enabled = ui.canAnnounceDakek, fontSize = 11) { vm?.announceDakek() }
            ActionButton("DOUBLE", Color(0xFFD32F2F), Modifier.fillMaxWidth(), enabled = ui.canAskDouble, fontSize = 12) { vm?.askDouble() }
        }
    }
    }
}

/** Short reminder of the Dakek restriction that applies to the human right now. */
private fun dakekHint(ui: GameUiState): String? {
    val me = ui.humanSeat
    val opp = (0..3).filter { teamOf(it) != teamOf(me) }
    val partner = (me + 2) % 4
    return when {
        opp.any { ui.dakekTags[it] == DakekLevel.ZERO } -> "Dakek Zero against you: only 13 (Kabout) is allowed"
        opp.any { ui.dakekTags[it] == DakekLevel.RED } -> "Red Dakek against you: you must call 5 SUN or higher"
        ui.dakekLevels[partner] == DakekLevel.RED || ui.dakekLevels[partner] == DakekLevel.ZERO ->
            "Your partner is Dakek: you may call from 2 up"
        else -> null
    }
}

@Composable
private fun RevealPanel(ui: GameUiState, vm: GameViewModel?) {
    val left = ui.revealAllowed - ui.revealedSuits.size
    PopupFrame(Modifier.width(330.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (left > 0) "Tap a suit to see your partner's cards ($left left)" else "You have seen all you may",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Suit.SPADES, Suit.HEARTS, Suit.DIAMONDS, Suit.CLUBS).forEach { s ->
                    val sel = s in ui.revealedSuits
                    val canTap = !sel && left > 0
                    Box(
                        Modifier.size(54.dp, 46.dp).clip(RoundedCornerShape(6.dp)).background(if (sel) Color(0xFF4A4A4A) else Color(0xFF242424))
                            .border(if (sel) 2.dp else 1.dp, if (sel) GoldA else Color(0xFF555555), RoundedCornerShape(6.dp))
                            .let { if (canTap) it.clickable { vm?.revealSuit(s) } else it },
                        contentAlignment = Alignment.Center,
                    ) { SuitGlyph(if (s == Suit.SPADES) Strain.SPADES else if (s == Suit.HEARTS) Strain.HEARTS else if (s == Suit.DIAMONDS) Strain.DIAMONDS else Strain.CLUBS, 30, enabled = sel || canTap) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // X: cancel the call and deal the round again. Only while at most one suit has been revealed.
                ActionButton("X", BtnRed, Modifier.width(64.dp), enabled = ui.canCancelCall, fontSize = 20) { vm?.cancelCall() }
                ActionButton("CONTINUE", BtnGreen, Modifier.width(180.dp)) { vm?.skipReveal() }
            }
        }
    }
}

@Composable
private fun DoublingPanel(ui: GameUiState, vm: GameViewModel?) {
    PopupFrame(Modifier.width(320.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val bid = ui.highBid
            if (ui.humanSeat == ui.bidder && ui.multiplier == Multiplier.DOUBLED) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Doubled on", color = Color.White, fontWeight = FontWeight.Bold)
                    if (bid != null) CallLabel(bid, Color.White, 13)
                    Text(". Redouble?", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton("NO", BtnYellow, Modifier.width(100.dp), textColor = Color.Black) { vm?.declineDouble() }
                    ActionButton("REDOUBLE", BtnRed, Modifier.width(150.dp)) { vm?.redouble() }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("${seatName(ui.bidder)} called", color = Color.White, fontWeight = FontWeight.Bold)
                    if (bid != null) CallLabel(bid, Color.White, 13)
                    Text(". Double?", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton("NO", BtnYellow, Modifier.width(100.dp), textColor = Color.Black) { vm?.declineDouble() }
                    ActionButton("DOUBLE", BtnRed, Modifier.width(150.dp)) { vm?.double() }
                }
            }
        }
    }
}

@Composable
private fun RedealPanel() {
    PopupFrame {
        Text("Everyone passed. Dealing a new round...", color = Color.White, fontWeight = FontWeight.Bold)
    }
}

private fun signed(n: Int) = if (n >= 0) "+$n" else "$n"

/** The partner bot asks "double?": YES doubles the opponents' call, NO leaves it. */
@Composable
private fun DoubleAskPanel(vm: GameViewModel?) {
    PopupFrame(Modifier.width(260.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Your partner asks: DOUBLE?", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton("YES", BtnGreen, Modifier.weight(1f), fontSize = 16) { vm?.answerDouble(true) }
                ActionButton("NO", BtnRed, Modifier.weight(1f), fontSize = 16) { vm?.answerDouble(false) }
            }
        }
    }
}

@Composable
private fun MatchEndPanel(ui: GameUiState, vm: GameViewModel?) {
    val weWon = ui.winner == teamOf(ui.humanSeat)
    PopupFrame(Modifier.width(320.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (weWon) "YOU WON THE MATCH!" else "YOU LOST THE MATCH", color = if (weWon) BtnGreen else BtnRed, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("US ${ui.scores[0]} : ${ui.scores[1]} THEM", color = Color.White, fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton("MENU", PanelLight, Modifier.width(110.dp)) { vm?.goHome() }
                ActionButton("لعبة جديدة", BtnGreen, Modifier.width(160.dp)) { vm?.startNewMatch() }
            }
        }
    }
}

@Composable
private fun ChatPanel(ui: GameUiState, vm: GameViewModel?, onClose: () -> Unit) {
    val lines = ui.shop.ownedIn(ShopCategory.EMOTIONS)
    Box(Modifier.offset(112.dp, 40.dp)) {
        PopupFrame(Modifier.width(300.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Chat", color = GoldA, fontWeight = FontWeight.Bold)
                lines.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { e ->
                            Box(
                                Modifier.clip(RoundedCornerShape(10.dp)).background(Color(e.color)).clickable { vm?.say(e.name); onClose() }.padding(horizontal = 10.dp, vertical = 6.dp),
                            ) { Text(e.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPanel(ui: GameUiState, vm: GameViewModel?, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable { onClose() }, contentAlignment = Alignment.Center) {
        PopupFrame(Modifier.width(260.dp).clickable { }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Settings", color = GoldA, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                ActionButton(if (ui.soundOn) "Sound: ON" else "Sound: MUTED", if (ui.soundOn) BtnGreenDark else PanelLight, Modifier.fillMaxWidth()) { vm?.toggleSound() }
                ActionButton("Restart Round", BtnBlue, Modifier.fillMaxWidth()) { onClose(); vm?.restartRound() }
                ActionButton("Exit to menu", BtnRed, Modifier.fillMaxWidth()) { onClose(); vm?.goHome() }
                ActionButton("Resume", BtnYellow, Modifier.fillMaxWidth(), textColor = Color.Black) { onClose() }
            }
        }
    }
}
