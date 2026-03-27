package io.jadu.emojicannon

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform