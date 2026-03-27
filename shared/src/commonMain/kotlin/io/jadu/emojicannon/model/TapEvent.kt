package io.jadu.emojicannon.model

import kotlinx.serialization.Serializable

@Serializable
data class TapEvent (
    val playerName: String,
    val teamEmoji: String
)
