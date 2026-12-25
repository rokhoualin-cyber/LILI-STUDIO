package com.example.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.smart.WeatherSnapshot
import com.example.ui.theme.LiliTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NetworkStatusKind(val labelFr: String) {
    WIFI("Wi-Fi"),
    ETHERNET("Câble"),
    CELLULAR("4G/5G"),
    OFFLINE("Hors ligne")
}

@Composable
fun TopSystemStatusPill(
    compact: Boolean = false,
    weather: WeatherSnapshot? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LiliTheme.colors

    var clockText by remember { mutableStateOf(formatCurrentClock()) }
    var networkStatus by remember { mutableStateOf(readNetworkStatus(context)) }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = formatCurrentClock()
            networkStatus = readNetworkStatus(context)
            delay(15_000L)
        }
    }

    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                networkStatus = readNetworkStatus(context)
            }

            override fun onLost(network: Network) {
                networkStatus = readNetworkStatus(context)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                networkStatus = readNetworkStatus(context)
            }
        }
        val registered = runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm?.registerNetworkCallback(req, callback)
            true
        }.getOrDefault(false)

        onDispose {
            if (registered) {
                runCatching { cm?.unregisterNetworkCallback(callback) }
            }
        }
    }

    val netIcon = when (networkStatus) {
        NetworkStatusKind.WIFI -> Icons.Rounded.Wifi
        NetworkStatusKind.ETHERNET -> Icons.Rounded.Lan
        NetworkStatusKind.CELLULAR -> Icons.Rounded.SignalCellularAlt
        NetworkStatusKind.OFFLINE -> Icons.Rounded.WifiOff
    }
    val netTint = if (networkStatus == NetworkStatusKind.OFFLINE) {
        palette.liveBadge
    } else {
        palette.successBadge
    }

    Surface(
        color = palette.surfaceGlassElevated.copy(alpha = 0.84f),
        shape = RoundedCornerShape(99.dp),
        border = BorderStroke(0.85.dp, palette.textSecondary.copy(alpha = 0.28f)),
        modifier = modifier.testTag("top_status_clock_wifi")
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 10.dp else 13.dp,
                vertical = if (compact) 6.dp else 7.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            Icon(
                imageVector = netIcon,
                contentDescription = "État réseau ${networkStatus.labelFr}",
                tint = netTint,
                modifier = Modifier.size(if (compact) 15.dp else 17.dp)
            )
            if (!compact) {
                Text(
                    text = networkStatus.labelFr,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (networkStatus == NetworkStatusKind.OFFLINE) palette.liveBadge else palette.primarySoft
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = "Heure",
                    tint = palette.primary,
                    modifier = Modifier.size(if (compact) 14.dp else 16.dp)
                )
                Text(
                    text = clockText,
                    style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    color = palette.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!compact) {
                Text(
                    text = formatShortDate(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                if (weather != null) {
                    Text(
                        text = "${weather.tempCelsius}°C",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primarySoft,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private fun formatCurrentClock(): String =
    SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date())

private fun formatShortDate(): String =
    SimpleDateFormat("dd MMM", Locale.FRANCE).format(Date())

fun readNetworkStatus(context: Context): NetworkStatusKind {
    return runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching NetworkStatusKind.OFFLINE
        val active = cm.activeNetwork ?: return@runCatching NetworkStatusKind.OFFLINE
        val caps = cm.getNetworkCapabilities(active) ?: return@runCatching NetworkStatusKind.OFFLINE
        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkStatusKind.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkStatusKind.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkStatusKind.CELLULAR
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> NetworkStatusKind.WIFI
            else -> NetworkStatusKind.OFFLINE
        }
    }.getOrDefault(NetworkStatusKind.OFFLINE)
}
