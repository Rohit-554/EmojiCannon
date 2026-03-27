package io.jadu.emojicannon.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed class ServerMessage {

    /** Full leaderboard update broadcast after every tap. */
    @Serializable
    @SerialName("state")
    data class State(val gameState: GameState) : ServerMessage()

    /** Individual tap notification — used to trigger emoji fly-up animations. */
    @Serializable
    @SerialName("reaction")
    data class Reaction(val emoji: String) : ServerMessage()
}
