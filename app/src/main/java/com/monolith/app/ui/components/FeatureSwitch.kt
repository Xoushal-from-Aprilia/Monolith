package com.monolith.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.monolith.app.Graph
import com.monolith.app.core.t

/**
 * Whether a feature is on. The developer can turn one off for everybody from the dashboard, for a while,
 * if it misbehaves (the list is [com.monolith.app.net.DevChannel.FEATURES]); it comes back on by itself
 * when the developer turns it on again.
 */
@Composable
fun featureOn(feature: String): Boolean {
    val st by Graph.dev.state.collectAsState()
    return feature !in st.off
}

private const val OFF_TEXT = "Lo sviluppatore l'ha spenta per un po', per sistemarla. Torna da sola appena è pronta." /*i18n*/

/** a whole screen standing in for a feature that is off */
@Composable
fun FeatureOffScreen(title: String, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(28.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(t("Questa funzione è spenta per ora"), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(t(OFF_TEXT), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onBack, shape = CircleShape) { Text(t("Indietro")) }
    }
}

/** the same, in a sheet */
@Composable
fun FeatureOffSheet(onDismiss: () -> Unit) {
    MonoSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp)) {
            Text(t("Questa funzione è spenta per ora"), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(t(OFF_TEXT), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
