package io.jadu.emojicannon.model

import kotlinx.serialization.Serializable

@Serializable
data class PlayerRank(
    val name: String,
    val totalTaps: Int
)