package io.jadu.emojicannon

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import io.jadu.emojicannon.presenatation.PresentationApp

@Composable
@Preview
fun App() {
    MaterialTheme {
        // Transparent surface — each screen owns its own background + inset handling
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
            PresentationApp()
        }
    }
}