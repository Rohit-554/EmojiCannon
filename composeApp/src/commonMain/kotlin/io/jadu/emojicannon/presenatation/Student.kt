package io.jadu.emojicannon.presenatation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.jadu.emojicannon.model.TapEvent
import io.jadu.emojicannon.shared.resources.Res
import io.jadu.emojicannon.shared.resources.confident
import io.jadu.emojicannon.shared.resources.happy_emoji_2
import io.jadu.emojicannon.shared.resources.noidea
import io.jadu.emojicannon.shared.resources.stressed
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.ws
import io.ktor.websocket.Frame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private enum class ConnStatus { IDLE, CONNECTING, CONNECTED, FAILED }

private data class EmojiOption(
    val label: String,
    val teamEmoji: String,
    val resource: DrawableResource
)

// Student controller
@Composable
fun StudentControllerApp(
    serverHost: String  = "localhost",
    serverPort: Int     = 8080,
    isSecure: Boolean   = false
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
        val scheme     = if (isSecure) "wss" else "ws"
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
                session    = this
                connStatus = ConnStatus.CONNECTED
                for (frame in incoming) { /* keep-alive */ }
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
            JoinScreen(
                playerName  = playerName,
                onNameChange = { playerName = it },
                onJoin       = { if (playerName.isNotBlank()) hasJoined = true }
            )
        } else {
            GameScreen(
                playerName   = playerName,
                connStatus   = connStatus,
                emojiOptions = emojiOptions,
                onTap        = { emoji ->
                    scope.launch {
                        session?.send(Frame.Text(Json.encodeToString(TapEvent(playerName, emoji.teamEmoji))))
                    }
                }
            )
        }
    }
}

//Join screen
@Composable
private fun JoinScreen(
    playerName: String,
    onNameChange: (String) -> Unit,
    onJoin: () -> Unit
) {
    Column(
        modifier             = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment  = Alignment.CenterHorizontally,
        verticalArrangement  = Arrangement.Center
    ) {
        Text("Join the Battle!", fontSize = 28.sp, color = Color.White)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value         = playerName,
            onValueChange = onNameChange,
            label         = { Text("Your name", color = Color.Gray) },
            singleLine    = true,
            modifier      = Modifier.fillMaxWidth(),
            colors        = OutlinedTextFieldDefaults.colors(
                focusedBorderColor   = Color.White,
                unfocusedBorderColor = Color.Gray,
                focusedTextColor     = Color.White,
                unfocusedTextColor   = Color.White
            )
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick  = onJoin,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape    = RoundedCornerShape(14.dp)
        ) {
            Text("Join Game", fontSize = 18.sp)
        }
    }
}

// Game screen

@Composable
private fun GameScreen(
    playerName: String,
    connStatus: ConnStatus,
    emojiOptions: List<EmojiOption>,
    onTap: (EmojiOption) -> Unit
) {
    Column(
        modifier            = Modifier.fillMaxSize().padding(16.dp),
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
                modifier            = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { emoji ->
                    EmojiButton(
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                        emoji    = emoji,
                        enabled  = connStatus == ConnStatus.CONNECTED,
                        onClick  = { onTap(emoji) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

//Emoji button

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
        onClick        = { tapped = true; onClick() },
        modifier       = modifier,
        enabled        = enabled,
        shape          = RoundedCornerShape(16.dp),
        colors         = ButtonDefaults.buttonColors(
            containerColor         = if (tapped) Color(0xFF2E7D32) else Color(0xFF1E1E1E),
            disabledContainerColor = Color(0xFF2A2A2A)
        ),
        contentPadding = PaddingValues(8.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter            = painterResource(emoji.resource),
                contentDescription = emoji.label,
                modifier           = Modifier.fillMaxWidth(0.65f).aspectRatio(1f)
            )
            Spacer(Modifier.height(4.dp))
            Text(emoji.label, fontSize = 14.sp, color = Color.White)
        }
    }
}
