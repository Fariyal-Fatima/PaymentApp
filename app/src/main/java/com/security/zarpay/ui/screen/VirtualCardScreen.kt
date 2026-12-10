package com.security.zarpay.ui.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

data class FakeCard(
    val name: String,
    val number: String,
    val expiry: String,
    val cvv: String,
    val brand: String,
    val colors: List<Color>,
    val frozen: Boolean = false
)

@Composable
fun VirtualCardScreen() {
    val cards = remember {
        mutableStateListOf(
            FakeCard("Shopping Card", "4242 4242 4242 4242", "12/29", "123", "VISA",
                listOf(Color(0xFF7F00FF), Color(0xFFE100FF))),
            FakeCard("Travel Card", "5555 5555 5555 4444", "08/28", "456", "MASTERCARD",
                listOf(Color(0xFF0F2027), Color(0xFF2C7A7B))),
            FakeCard("Anime Card", "4000 0566 5566 5556", "03/30", "789", "VISA",
                listOf(Color(0xFFFF512F), Color(0xFFDD2476)))
        )
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF0A1628)).padding(vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("My Virtual Cards", color = Color.White, fontSize = 22.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp))
        Text("Tap card to reveal credentials", color = Color.Gray,
            modifier = Modifier.padding(horizontal = 24.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            itemsIndexed(cards) { index, card ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FlipCard(card)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (card.frozen) "🧊 Frozen" else "✅ Active", color = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Switch(card.frozen, { cards[index] = card.copy(frozen = it) })
                    }
                }
            }
        }
    }
}

@Composable
fun FlipCard(card: FakeCard) {
    var revealed by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (revealed) 180f else 0f, tween(600), label = "flip")
    val density = LocalDensity.current.density

    // 10 second baad apne aap hide
    LaunchedEffect(revealed) {
        if (revealed) { delay(10_000); revealed = false }
    }

    Box(
        Modifier
            .width(300.dp).height(180.dp)
            .graphicsLayer { rotationY = rotation; cameraDistance = 12f * density }
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(card.colors))
            .clickable(enabled = !card.frozen) { revealed = !revealed }
            .padding(20.dp)
    ) {
        if (rotation <= 90f) {
            // FRONT: masked number
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(card.name, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(card.brand, color = Color.White, fontSize = 12.sp)
                }
                Text("••••  ••••  ••••  ${card.number.takeLast(4)}",
                    color = Color.White, fontSize = 20.sp, fontFamily = FontFamily.Monospace)
                Text("Shivani  •  SANDBOX", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
        } else {
            // BACK: full credentials (mirror fix: 180 ghuma ke seedha karo)
            Column(
                Modifier.fillMaxSize().graphicsLayer { rotationY = 180f },
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("🔓 Credentials (auto-hide 10s)", color = Color.White, fontSize = 12.sp)
                Text(card.number, color = Color.White, fontSize = 20.sp, fontFamily = FontFamily.Monospace)
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Text("EXP ${card.expiry}", color = Color.White, fontFamily = FontFamily.Monospace)
                    Text("CVV ${card.cvv}", color = Color.White, fontFamily = FontFamily.Monospace)
                }
            }
        }

        if (card.frozen) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) { Text("🧊 FROZEN", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        }
    }
}