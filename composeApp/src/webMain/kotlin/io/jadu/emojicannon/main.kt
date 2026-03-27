package io.jadu.emojicannon

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import io.jadu.emojicannon.presenatation.StudentControllerApp
import kotlinx.browser.window

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val hostname = window.location.hostname
    val isSecure = window.location.protocol == "https:"
    val port = window.location.port
        .takeIf { it.isNotEmpty() }
        ?.toInt()
        ?: if (isSecure) 443 else 80

    ComposeViewport {
        StudentControllerApp(
            serverHost = hostname,
            serverPort = port,
            isSecure = isSecure
        )
    }
}
