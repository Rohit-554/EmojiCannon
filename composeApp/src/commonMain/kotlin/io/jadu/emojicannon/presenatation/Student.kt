package io.jadu.emojicannon.presenatation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.jadu.emojicannon.model.TapEvent
import io.jadu.emojicannon.shared.resources.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import io.ktor.client.*
import io.ktor.client.plugins.websocket.*
import io.ktor.websocket.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private enum class ConnStatus { IDLE, CONNECTING, CONNECTED, FAILED }

private data class EmojiOption(
    val label: String,
    val teamEmoji: String,
    val resource: DrawableResource
)

@Composable
fun StudentControllerApp(
    serverHost: String = "localhost",
    serverPort: Int = 8080,
    isSecure: Boolean = false
) {
    var playerName by remember { mutableStateOf("") }
    var hasJoined  by remember { mutableStateOf(false) }
    var connStatus by remember { mutableStateOf(ConnStatus.IDLE) }
    var session    by remember { mutableStateOf<DefaultClientWebSocketSession?>(null) }

    val scope  = rememberCoroutineScope()
    val client = remember { HttpClient { install(WebSockets) } }

    val emojiOptions = remember {
        listOf(
            EmojiOption("Confident", "confident", Res.drawable.confident),
            EmojiOption("Happy",     "happy",     Res.drawable.happy_emoji_2),
            EmojiOption("No Idea",   "noidea",    Res.drawable.noidea),
            EmojiOption("Stressed",  "stressed",  Res.drawable.stressed)
        )
    }

    val wsUrl = remember(serverHost, serverPort, isSecure) {
        val scheme = if (isSecure) "wss" else "ws"
        val portSuffix = when {
            isSecure  && serverPort == 443 -> ""
            !isSecure && serverPort == 80  -> ""
            else -> ":$serverPort"
        }
        "$scheme://$serverHost$portSuffix/tap"
    }

    LaunchedEffect(hasJoined) {
        if (!hasJoined) return@LaunchedEffect
        connStatus = ConnStatus.CONNECTING
        try {
            client.ws(urlString = wsUrl) {
                session = this
                connStatus = ConnStatus.CONNECTED
                for (frame in incoming) { /* keep alive */ }
            }
        } catch (e: Exception) {
            connStatus = ConnStatus.FAILED
        } finally {
            session = null
            if (connStatus == ConnStatus.CONNECTED) connStatus = ConnStatus.FAILED
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF121212)) {
        if (!hasJoined) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Join the Battle!", fontSize = 28.sp, color = Color.White)
                Spacer(Modifier.height(24.dp))
                OutlinedTextField(
                    value = playerName,
                    onValueChange = { playerName = it },
                    label = { Text("Your name", color = Color.Gray) },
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
                    onClick = { if (playerName.isNotBlank()) hasJoined = true },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Join Game", fontSize = 18.sp)
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Hi $playerName!", fontSize = 22.sp, color = Color.White)
                Spacer(Modifier.height(4.dp))

                val (statusText, statusColor) = when (connStatus) {
                    ConnStatus.CONNECTING -> "Connecting…"            to Color(0xFFFFA500)
                    ConnStatus.CONNECTED  -> "● Live"                 to Color(0xFF4CAF50)
                    ConnStatus.FAILED     -> "Disconnected — refresh" to Color.Red
                    ConnStatus.IDLE       -> ""                       to Color.Transparent
                }
                Text(statusText, fontSize = 13.sp, color = statusColor)
                Spacer(Modifier.height(20.dp))

                Text("Tap how you feel!", fontSize = 18.sp, color = Color.Gray)
                Spacer(Modifier.height(16.dp))

                emojiOptions.chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        row.forEach { emoji ->
                            EmojiButton(
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                emoji = emoji,
                                enabled = connStatus == ConnStatus.CONNECTED,
                                onClick = {
                                    scope.launch {
                                        session?.send(
                                            Frame.Text(Json.encodeToString(TapEvent(playerName, emoji.teamEmoji)))
                                        )
                                    }
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun EmojiButton(
    modifier: Modifier = Modifier,
    emoji: EmojiOption,
    enabled: Boolean,
    onClick: () -> Unit
) {
    var tapped by remember { mutableStateOf(false) }
    LaunchedEffect(tapped) { if (tapped) { delay(300); tapped = false } }

    Button(
        onClick = { tapped = true; onClick() },
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor        = if (tapped) Color(0xFF2E7D32) else Color(0xFF1E1E1E),
            disabledContainerColor = Color(0xFF2A2A2A)
        ),
        contentPadding = PaddingValues(8.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(emoji.resource),
                contentDescription = emoji.label,
                modifier = Modifier.fillMaxWidth(0.65f).aspectRatio(1f)
            )
            Spacer(Modifier.height(4.dp))
            Text(emoji.label, fontSize = 14.sp, color = Color.White)
        }
    }
}
