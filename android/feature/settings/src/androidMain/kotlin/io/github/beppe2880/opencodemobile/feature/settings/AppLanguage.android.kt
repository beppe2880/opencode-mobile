package io.github.beppe2880.opencodemobile.feature.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

actual val appLanguageSettingsSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

@Composable
internal actual fun rememberOpenAppLanguage(): () -> Unit {
    val context = LocalContext.current
    return remember(context) {
        {
            val app = Uri.fromParts("package", context.packageName, null)
            fun open(action: String) = context.startActivity(Intent(action, app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) open(Settings.ACTION_APP_LOCALE_SETTINGS)
            } catch (_: ActivityNotFoundException) {
                // Some phones leave that page out: the language is then on the page of the app.
                open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            }
        }
    }
}
