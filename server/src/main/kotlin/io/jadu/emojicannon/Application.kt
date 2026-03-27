package io.jadu.emojicannon

import io.jadu.emojicannon.model.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.http.content.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.serialization.json.Json
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

val emojiTracker = ConcurrentHashMap<String, Int>()
val playerTracker = ConcurrentHashMap<String, Int>()
val presentationScreens: MutableSet<DefaultWebSocketServerSession> =
    Collections.synchronizedSet(LinkedHashSet())

fun main() {
    embeddedServer(Netty, port = SERVER_PORT, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    install(WebSockets)
    install(CORS) {
        anyHost()
        allowHeader(HttpHeaders.ContentType)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
    }
    routing {
        // WebSocket routes — must be declared BEFORE static fallback
        handleStudentTaps()
        handlePresentationScreen()

        get("/health") { call.respondText("OK") }

        // Serve the compiled Wasm student web-app.
        // Run `./gradlew :server:run` — the deployWeb task builds + copies it automatically.
        staticResources("/", "web") {
            default("index.html")
        }
    }
}

fun Route.handleStudentTaps() {
    webSocket("/tap") {
        for (frame in incoming) {
            if (frame is Frame.Text) {
                val tapEvent = Json.decodeFromString<TapEvent>(frame.readText())
                val newState = calculateNewGameState(tapEvent)
                // Broadcast full state update for leaderboard
                broadcastToScreens(ServerMessage.State(newState))
                // Broadcast individual reaction for fly-up animation
                broadcastToScreens(ServerMessage.Reaction(tapEvent.teamEmoji))
            }
        }
    }
}

fun Route.handlePresentationScreen() {
    webSocket("/screen") {
        presentationScreens.add(this)
        try {
            for (frame in incoming) {}
        } finally {
            presentationScreens.remove(this)
        }
    }
}

fun calculateNewGameState(tapEvent: TapEvent): GameState {
    emojiTracker[tapEvent.teamEmoji] = emojiTracker.getOrDefault(tapEvent.teamEmoji, 0) + 1
    playerTracker[tapEvent.playerName] = playerTracker.getOrDefault(tapEvent.playerName, 0) + 1

    val topEmojiList = emojiTracker.map { EmojiRank(it.key, it.value) }
        .sortedByDescending { it.score }

    val topPlayerList = playerTracker.map { PlayerRank(it.key, it.value) }
        .sortedByDescending { it.totalTaps }
        .take(5)

    return GameState(topEmojis = topEmojiList, topPlayers = topPlayerList)
}

suspend fun broadcastToScreens(message: ServerMessage) {
    val json = Json.encodeToString(message)
    presentationScreens.forEach { session -> session.send(json) }
}
