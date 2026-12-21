package io.github.matteosmilz.stonemark.map.details

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import java.util.Locale

object PlaceActions {
    fun call(context: Context, phone: String) =
        start(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")))

    fun open(context: Context, url: String) = start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    fun share(context: Context, place: Place, title: String) {
        val text = "$title\n${mapLink(place)}"
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        start(context, Intent.createChooser(intent, null))
    }

    fun openElsewhere(context: Context, place: Place, title: String) {
        val (lat, lon) = coordinates(place)
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon(${Uri.encode(title)})")))
    }

    fun copy(context: Context, text: String) {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Coordinate", text))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, "Copiate", Toast.LENGTH_SHORT).show()
        }
    }

    private fun mapLink(place: Place): String {
        val (lat, lon) = coordinates(place)
        return "https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=16/$lat/$lon"
    }

    private fun coordinates(place: Place) = String.format(Locale.ROOT, "%.5f", place.position.latitude) to
        String.format(Locale.ROOT, "%.5f", place.position.longitude)

    private fun start(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Nessuna app per aprirlo", Toast.LENGTH_SHORT).show()
        }
    }
}
