package io.github.matteosmilz.stonemark.map.online

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.util.Connectivity
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

@Composable
fun FirstLaunchScreen(session: MapSession, state: OnlineState.Failed, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val retrying by session.retrying.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(session) {
        Connectivity.availability(context).drop(1).filter { it }.collect { session.retry() }
    }
    LaunchedEffect(state.noNetwork) {
        if (state.noNetwork) return@LaunchedEffect
        while (true) {
            delay(RETRY_INTERVAL)
            session.retry()
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.systemBarsPadding().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Stonemark", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(32.dp))
            Text(
                text = if (state.noNetwork) "Serve internet per iniziare" else "Il server non risponde",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (state.noNetwork) {
                    "Al primo avvio Stonemark scarica l'elenco delle mappe e la panoramica dell'Italia, " +
                        "circa 8 MB. Dopo funziona anche senza rete."
                } else {
                    "Non riesco a raggiungere il server delle mappe. Riprovo da solo ogni 30 secondi."
                },
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            Box(modifier = Modifier.height(48.dp), contentAlignment = Alignment.Center) {
                if (retrying) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                } else {
                    Button(onClick = { scope.launch { session.retry() } }) {
                        Text("Riprova")
                    }
                }
            }
            if (state.noNetwork) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { openNetworkSettings(context) }) {
                    Text("Impostazioni di rete")
                }
            }
        }
    }
}

private fun openNetworkSettings(context: Context) {
    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Settings.Panel.ACTION_INTERNET_CONNECTIVITY
    } else {
        Settings.ACTION_WIRELESS_SETTINGS
    }
    context.startActivity(Intent(action))
}

private val RETRY_INTERVAL = 30.seconds
