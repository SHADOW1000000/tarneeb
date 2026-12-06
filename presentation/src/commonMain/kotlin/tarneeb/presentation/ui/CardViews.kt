package tarneeb.presentation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tarneeb.domain.model.Card
import tarneeb.domain.model.Strain
import tarneeb.domain.model.Suit

fun rankLabel(rank: Int): String = when (rank) {
    14 -> "A"; 13 -> "K"; 12 -> "Q"; 11 -> "J"; else -> "$rank"
}

fun suitSymbol(suit: Suit): String = when (suit) {
    Suit.CLUBS -> "♣"; Suit.DIAMONDS -> "♦"; Suit.HEARTS -> "♥"; Suit.SPADES -> "♠"
}

fun isRedSuit(suit: Suit) = suit == Suit.HEARTS || suit == Suit.DIAMONDS

fun suitColor(suit: Suit): Color =
    if (isRedSuit(suit)) Color(0xFFC62828) else Color(0xFF212121)

/** The strain a suit symbol belongs to, or null when the text is not a call. */
fun strainOfSymbol(sym: Char): Strain? = when (sym) {
    '♣' -> Strain.CLUBS; '♦' -> Strain.DIAMONDS; '♥' -> Strain.HEARTS; '♠' -> Strain.SPADES; else -> null
}

/**
 * A suit drawn on a small white chip in its deck colour (hearts and diamonds red, spades and clubs black),
 * so a call reads the same on a light bubble and on a dark panel.
 */
@Composable
fun SuitChip(strain: Strain, size: Int = 12) {
    Box(
        Modifier.clip(RoundedCornerShape(2.dp)).background(Color.White).padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (strain == Strain.SANS) "SUN" else suitSymbol(strain.trump!!),
            color = if (strain == Strain.SANS) Color(0xFFB8860B) else suitColor(strain.trump!!),
            fontSize = size.sp, fontWeight = FontWeight.Bold, maxLines = 1,
        )
    }
}

/** One call, written the same way on every surface: the level, then the suit chip. */
@Composable
fun CallLabel(bid: tarneeb.domain.model.Bid, color: Color, size: Int = 12) {
    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            (if (bid.isKabout) "13" else "${bid.level}") + " ",
            color = color, fontSize = size.sp, fontWeight = FontWeight.Bold, maxLines = 1,
        )
        SuitChip(bid.strain, size)
    }
}

fun strainLabel(strain: Strain): String =
    if (strain == Strain.SANS) "صن" else suitSymbol(strain.trump!!)

@Composable
fun CardView(
    card: Card,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    width: Dp = 52.dp,
    onClick: (() -> Unit)? = null,
) {
    val style = LocalCardStyle.current
    val color = if (isRedSuit(card.suit)) style.red else style.black
    val height = width * 1.42f
    val rankSize = (width.value * 0.40f).sp
    val suitSize = (width.value * 0.34f).sp
    Box(
        modifier = modifier
            .size(width, height)
            .alpha(if (enabled) 1f else 0.55f)
            .shadow(if (enabled) 3.dp else 0.dp, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .background(style.face)
            .border(1.dp, if (enabled) style.border else style.border.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .let { m -> if (onClick != null && enabled) m.clickable { onClick() } else m },
    ) {
        Column(
            Modifier.align(Alignment.TopStart).padding(start = 3.dp, top = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                rankLabel(card.rank), color = color, fontWeight = FontWeight.Bold,
                fontSize = rankSize, lineHeight = rankSize, maxLines = 1, softWrap = false,
            )
            Text(
                suitSymbol(card.suit), color = color,
                fontSize = suitSize, lineHeight = suitSize, maxLines = 1, softWrap = false,
            )
        }
        Text(
            suitSymbol(card.suit), color = color.copy(alpha = 0.22f), fontSize = (width.value * 0.9f).sp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 0.dp),
            maxLines = 1, softWrap = false,
        )
    }
}

/** A face-down card back. */
@Composable
fun CardBack(modifier: Modifier = Modifier, width: Dp = 22.dp) {
    val style = LocalCardStyle.current
    Box(
        modifier
            .size(width, width * 1.42f)
            .clip(RoundedCornerShape(4.dp))
            .background(style.back)
            .border(1.dp, style.backAccent, RoundedCornerShape(4.dp)),
    ) {
        Canvas(Modifier.size(width, width * 1.42f)) {
            val w = size.width; val h = size.height
            drawRect(style.backAccent.copy(alpha = 0.35f), Offset(w * 0.15f, h * 0.12f), androidx.compose.ui.geometry.Size(w * 0.7f, h * 0.76f), style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.05f))
            drawLine(style.backAccent.copy(alpha = 0.35f), Offset(w * 0.15f, h * 0.12f), Offset(w * 0.85f, h * 0.88f), strokeWidth = w * 0.04f)
            drawLine(style.backAccent.copy(alpha = 0.35f), Offset(w * 0.85f, h * 0.12f), Offset(w * 0.15f, h * 0.88f), strokeWidth = w * 0.04f)
        }
    }
}
