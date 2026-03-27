package io.jadu.emojicannon.model

import kotlinx.serialization.Serializable

@Serializable
data class EmojiRank(
    val emoji: String,
    val score: Int
)

@Serializable
data class GameState(
    val topEmojis: List<EmojiRank>,
    val topPlayers: List<PlayerRank>
)