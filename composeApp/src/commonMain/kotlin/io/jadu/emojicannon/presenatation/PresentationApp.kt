package io.jadu.emojicannon.presenatation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import io.jadu.emojicannon.model.GameState
import io.jadu.emojicannon.model.ServerMessage
import io.jadu.emojicannon.shared.resources.Res
import io.jadu.emojicannon.shared.resources.confident
import io.jadu.emojicannon.shared.resources.happy_emoji_2
import io.jadu.emojicannon.shared.resources.noidea
import io.jadu.emojicannon.shared.resources.stressed
import io.jadu.emojicannon.shared.resources.uncertain
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.ws
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import kotlin.random.Random

private data class FlyingEmoji(val id: Long, val teamEmoji: String, val xFraction: Float)
private var emojiIdCounter = 0L

private data class ParsedUrl(val host: String, val port: Int, val secure: Boolean)

//Helpers

private fun emojiResource(teamEmoji: String): DrawableResource = when (teamEmoji) {
    "confident" -> Res.drawable.confident
    "happy"     -> Res.drawable.happy_emoji_2
    "noidea"    -> Res.drawable.noidea
    "stressed"  -> Res.drawable.stressed
    else        -> Res.drawable.uncertain
}

/** Extracts host, port, and TLS flag from a URL such as "https://abc.ngrok-free.app". */
private fun parseUrl(url: String): ParsedUrl? {
    if (url.isBlank()) return null
    val secure = url.startsWith("https") || url.startsWith("wss")
    val host = url
        .removePrefix("https://").removePrefix("http://")
        .removePrefix("wss://").removePrefix("ws://")
        .trimEnd('/')
        .substringBefore("/")
    if (host.isBlank()) return null
    return ParsedUrl(host, port = if (secure) 443 else 80, secure)
}

@Composable
fun PresentationApp() {
    var gameState    by remember { mutableStateOf(GameState(emptyList(), emptyList())) }
    var timeLeft     by remember { mutableStateOf(60) }
    var isRunning    by remember { mutableStateOf(false) }
    var isOver       by remember { mutableStateOf(false) }
    var ngrokUrl     by remember { mutableStateOf("") }
    var screenStatus by remember { mutableStateOf("Not connected") }
    var flyingEmojis by remember { mutableStateOf(listOf<FlyingEmoji>()) }

    val client = remember { HttpClient { install(WebSockets) } }
    val json   = remember { Json { ignoreUnknownKeys = true } }
    val parsed = remember(ngrokUrl) { parseUrl(ngrokUrl) }

    LaunchedEffect(parsed) {
        if (parsed == null) {
            screenStatus = "Paste your ngrok URL above to connect"
            return@LaunchedEffect
        }
        val scheme     = if (parsed.secure) "wss" else "ws"
        val portSuffix = when {
            parsed.secure  && parsed.port == 443 -> ""
            !parsed.secure && parsed.port == 80  -> ""
            else -> ":${parsed.port}"
        }
        val wsUrl = "$scheme://${parsed.host}$portSuffix/screen"
        screenStatus = "Connecting to $wsUrl…"

        try {
            client.ws(urlString = wsUrl) {
                screenStatus = "● Live — ${parsed.host}"
                while (isActive) {
                    val frame = incoming.receive()
                    if (frame is Frame.Text) {
                        when (val msg = json.decodeFromString<ServerMessage>(frame.readText())) {
                            is ServerMessage.State    -> gameState = msg.gameState
                            is ServerMessage.Reaction -> flyingEmojis = flyingEmojis + FlyingEmoji(
                                id         = emojiIdCounter++,
                                teamEmoji  = msg.emoji,
                                xFraction  = Random.nextFloat() * 0.8f + 0.1f
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            screenStatus = "⚠ ${e.message ?: "Connection failed"}"
        }
    }

    LaunchedEffect(isRunning) {
        if (isRunning) {
            while (timeLeft > 0) { delay(1000L); timeLeft-- }
            isRunning = false
            isOver = true
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0D0D0D)) {
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when {
                    !isRunning && !isOver -> PreGameScreen(
                        ngrokUrl     = ngrokUrl,
                        onUrlChange  = { ngrokUrl = it },
                        screenStatus = screenStatus,
                        onStart      = { isRunning = true; timeLeft = 60 }
                    )
                    isRunning -> GameRunningScreen(
                        timeLeft = timeLeft,
                        gameState = gameState,
                        onCancel  = { isRunning = false; timeLeft = 60; flyingEmojis = emptyList() }
                    )
                    isOver    -> GameOverScreen(gameState) { isOver = false; timeLeft = 60 }
                }
            }

            if (isRunning) {
                FlyingEmojiLayer(
                    reactions = flyingEmojis,
                    onExpired = { id -> flyingEmojis = flyingEmojis.filter { it.id != id } }
                )
            }
        }
    }
}

//Pre-game screen

@Composable
private fun PreGameScreen(
    ngrokUrl: String,
    onUrlChange: (String) -> Unit,
    screenStatus: String,
    onStart: () -> Unit
) {
    Text("Emoji Battle 🎯", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White)
    Spacer(Modifier.height(8.dp))

    val statusColor = when {
        screenStatus.startsWith("●")          -> Color(0xFF4CAF50)
        screenStatus.startsWith("⚠")          -> Color.Red
        screenStatus.startsWith("Connecting") -> Color(0xFFFFA500)
        else                                  -> Color.Gray
    }
    Text(screenStatus, fontSize = 12.sp, color = statusColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(20.dp))

    Surface(shape = RoundedCornerShape(20.dp), color = Color.White, modifier = Modifier.size(200.dp)) {
        if (ngrokUrl.isNotBlank()) {
            Image(
                painter = rememberQrCodePainter("$ngrokUrl?ngrok-skip-browser-warning=true"),
                contentDescription = "Scan to join",
                modifier = Modifier.padding(12.dp).fillMaxSize()
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Paste ngrok URL\nbelow for QR", color = Color.Gray, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
    }
    Spacer(Modifier.height(16.dp))

    OutlinedTextField(
        value = ngrokUrl,
        onValueChange = onUrlChange,
        label = { Text("ngrok URL  (used for QR + server connection)", color = Color.Gray) },
        placeholder = { Text("https://xxxx.ngrok-free.app", color = Color.DarkGray) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor   = Color.White,
            unfocusedBorderColor = Color.Gray,
            focusedTextColor     = Color.White,
            unfocusedTextColor   = Color.White
        )
    )
    Spacer(Modifier.height(24.dp))

    Button(
        onClick  = onStart,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape    = RoundedCornerShape(14.dp),
        enabled  = screenStatus.startsWith("●")
    ) {
        Text("START 60s BATTLE", fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
    if (!screenStatus.startsWith("●")) {
        Spacer(Modifier.height(6.dp))
        Text("Connect to server first", fontSize = 12.sp, color = Color.Gray)
    }
}

// Game running screen

@Composable
private fun GameRunningScreen(timeLeft: Int, gameState: GameState, onCancel: () -> Unit) {
    Column(
        modifier            = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text       = "00:${timeLeft.toString().padStart(2, '0')}",
            fontSize   = 88.sp,
            fontWeight = FontWeight.Bold,
            color      = if (timeLeft <= 10) Color.Red else Color.White
        )
        Spacer(Modifier.height(20.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Column(horizontalAlignment = Alignment.Start, modifier = Modifier.weight(1f)) {
                Text("Top Emojis", fontSize = 16.sp, color = Color(0xFF888888), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                gameState.topEmojis.take(5).forEach { rank ->
                    Text(
                        text     = "${rank.emoji}  ${rank.score}",
                        fontSize = 22.sp,
                        color    = Color.White,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.Start, modifier = Modifier.weight(1f)) {
                Text("Top Tappers", fontSize = 16.sp, color = Color(0xFF888888), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                gameState.topPlayers.forEachIndexed { i, rank ->
                    Text(
                        text     = "${i + 1}. ${rank.name}  ${rank.totalTaps}",
                        fontSize = 22.sp,
                        color    = if (i == 0) Color(0xFFFFD700) else Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick  = onCancel,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape    = RoundedCornerShape(14.dp),
            colors   = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2A2A))
        ) {
            Text("Cancel", fontSize = 16.sp, color = Color(0xFFCCCCCC))
        }
    }
}

// Game over screen

@Composable
private fun GameOverScreen(gameState: GameState, onPlayAgain: () -> Unit) {
    val winner = gameState.topEmojis.firstOrNull()
    val champ  = gameState.topPlayers.firstOrNull()

    Text("TIME'S UP! ⏰", fontSize = 38.sp, color = Color.Red, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(28.dp))
    if (winner != null) {
        Text("🏆 Winning Emoji", fontSize = 16.sp, color = Color(0xFF888888))
        Text(winner.emoji, fontSize = 72.sp, color = Color.White)
        Text("${winner.score} taps", fontSize = 18.sp, color = Color.Gray)
    }
    Spacer(Modifier.height(20.dp))
    if (champ != null) {
        Text("👑 Top Tapper", fontSize = 16.sp, color = Color(0xFF888888))
        Text(champ.name, fontSize = 28.sp, color = Color(0xFFFFD700), fontWeight = FontWeight.Bold)
        Text("${champ.totalTaps} taps", fontSize = 18.sp, color = Color.Gray)
    }
    Spacer(Modifier.height(36.dp))
    Button(
        onClick  = onPlayAgain,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape    = RoundedCornerShape(14.dp)
    ) {
        Text("Play Again", fontSize = 18.sp)
    }
}

// Flying emoji overlay

@Composable
private fun FlyingEmojiLayer(reactions: List<FlyingEmoji>, onExpired: (Long) -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        reactions.forEach { r ->
            key(r.id) { FlyingEmojiItem(r, w, h) { onExpired(r.id) } }
        }
    }
}

@Composable
private fun FlyingEmojiItem(r: FlyingEmoji, screenW: Float, screenH: Float, onExpired: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(2200, easing = LinearEasing))
        onExpired()
    }
    val xDp   = (r.xFraction * (screenW - 72f)).dp
    val yDp   = (screenH * (1f - progress.value) - 72f).dp
    val alpha = if (progress.value < 0.65f) 1f else 1f - ((progress.value - 0.65f) / 0.35f)

    Image(
        painter           = painterResource(emojiResource(r.teamEmoji)),
        contentDescription = null,
        modifier           = Modifier
            .size(72.dp)
            .offset(x = xDp, y = yDp)
            .alpha(alpha.coerceIn(0f, 1f))
    )
}
