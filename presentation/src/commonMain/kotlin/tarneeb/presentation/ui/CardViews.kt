package tarneeb.presentation.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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

fun suitColor(suit: Suit): Color =
    if (suit == Suit.HEARTS || suit == Suit.DIAMONDS) Color(0xFFC62828) else Color(0xFF212121)

fun strainLabel(strain: Strain): String =
    if (strain == Strain.SANS) "صن" else suitSymbol(strain.trump!!)

@Composable
fun CardView(
    card: Card,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val color = suitColor(card.suit)
    Surface(
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (enabled) Color(0xFF9E9E9E) else Color(0xFFBDBDBD)),
        color = Color.White,
        shadowElevation = if (enabled) 2.dp else 0.dp,
        modifier = modifier
            .size(54.dp, 76.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .let { m -> if (onClick != null && enabled) m.clickable { onClick() } else m },
    ) {
        Column(Modifier.padding(5.dp), horizontalAlignment = Alignment.Start) {
            Text(rankLabel(card.rank), color = color, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(suitSymbol(card.suit), color = color, fontSize = 19.sp)
        }
    }
}

/** A face-down card back used for bot hands. */
@Composable
fun CardBack(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, Color(0xFF9E9E9E)),
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.size(34.dp, 48.dp),
    ) {}
}
