package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.ui.CardArtwork
import com.omnislate.app.ui.theme.ArenaCardBackView
import com.omnislate.app.ui.theme.LocalCardSleeveId

/** The catalog carries image URLs. The local card details stay visible until art is available. */
@Composable
internal fun ReadableCardFace(card: CardInstance) {
    if (card.isFaceDown) {
        ArenaCardBackView(
            sleeveId = LocalCardSleeveId.current,
            label = "MORPH",
            subLabel = "Face-Down",
            cornerRadius = 5.dp,
            modifier = Modifier.fillMaxSize()
        )
        return
    }
    CardArtwork(card.activeImageUri, card.name) { CardTextFace(card) }
}

@Composable
private fun CardTextFace(card: CardInstance) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF101F34))) {
        val large = maxWidth > 60.dp
        val font = if (large) 11.sp else 7.sp
        Text(
            card.name, fontSize = font, lineHeight = font, color = Color.White,
            textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, maxLines = 2,
            modifier = Modifier.fillMaxWidth().padding(top = 5.dp)
        )
        val mana = card.manaCost
        val center = when {
            card.power != null && card.toughness != null -> "${card.power}/${card.toughness}"
            !mana.isNullOrBlank() -> mana
            else -> card.typeLine.substringBefore(" —").take(10)
        }
        Text(
            center, color = Color(0xFFFFD98F), fontWeight = FontWeight.Bold,
            fontSize = if (large) 14.sp else 9.sp, maxLines = 1, modifier = Modifier.align(Alignment.Center)
        )
        Text(
            card.typeLine.substringAfter("— ", card.typeLine.takeUnless { it == center }.orEmpty()),
            color = Color(0xFFBBD7F4), fontSize = font, lineHeight = font,
            textAlign = TextAlign.Center, maxLines = 2,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp)
        )
    }
}
