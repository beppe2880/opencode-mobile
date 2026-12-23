package io.github.beppe2880.opencodemobile.runtime

import android.Manifest
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shows the runtime state with Start and Stop, the engine choice and what can be added; the service
 * never starts from here without the user.
 */
class RuntimeActivity : ComponentActivity() {

    private val app by lazy { runtimeApplication }
    private val controller by lazy { runtimeController }

    /** The add-on and the Debian files on disk, refreshed on start and after changes. */
    private val debianInfo = MutableStateFlow(DebianInfo(DebianAddon.NotInstalled, 0, extracted = false))
    private var claudeSkipped by mutableStateOf(false)
    private var claudeCopied by mutableStateOf(false)

    private class DebianInfo(val addon: DebianAddon, val usage: Long, val extracted: Boolean)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        claudeSkipped = app.claudeSkipped
        // Files appear while Debian prepares and leave when its archive is cleaned up.
        lifecycleScope.launch { controller.status.distinctUntilChangedBy { it::class }.collect { refreshDebian() } }
        val base = combine(controller.status, app.engines.engine, app.debian.phase, debianInfo, app.claudeAgent.state, ::screenState)
        val actions = RuntimeActions(
            start = ::onStartClicked,
            stop = controller::stop,
            openClient = ::openClient,
            // A running service follows the choice at once; a stopped one uses it on the next start.
            selectEngine = { if (app.engines.select(it)) controller.restart() },
            removeDebian = ::confirmRemove,
            downloadDebian = { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ThisDevice.DOWNLOAD_URL))) } },
            // Its first start copies and unpacks the files.
            installDebian = {
                app.engines.select(RuntimeEngine.DEBIAN)
                if (!controller.restart()) onStartClicked()
            },
            skipClaude = {
                app.claudeSkipped = true
                claudeSkipped = true
            },
            installClaude = ::confirmClaude,
            cancelClaude = app.claudeAgent::remove,
            removeClaude = { lifecycleScope.launch(Dispatchers.IO) { app.claudeAgent.remove() } },
            copyLogin = ::copyLogin,
        )
        val initial = RuntimeScreenState(engine = app.engines.engine.value)
        setContent {
            val state by remember { base }.collectAsStateWithLifecycle(initial)
            OcTheme { RuntimeScreen(state.copy(claudeCopied = claudeCopied, claudeSkipped = claudeSkipped), actions) }
        }
    }

    private fun screenState(status: RuntimeStatus, engine: RuntimeEngine, phase: DebianPhase, debian: DebianInfo, claude: ClaudeAgentState) =
        RuntimeScreenState(
            status = status,
            engine = engine,
            phase = phase,
            nativeBundled = app.nativeBundled,
            debianUsable = app.debianBundled && debian.addon is DebianAddon.Available,
            debianNote = when {
                !app.debianBundled -> R.string.runtime_debian_not_bundled
                debian.addon == DebianAddon.NotInstalled -> R.string.runtime_debian_not_installed
                debian.addon == DebianAddon.Untrusted -> R.string.runtime_debian_untrusted
                debian.addon == DebianAddon.OtherAbi || app.debianFiles == null -> R.string.runtime_debian_other_abi
                else -> null
            },
            debianBytes = debian.usage,
            debianInstalled = debian.extracted,
            nativeChosen = app.engines.nativeChosen,
            claude = claude,
            clientInstalled = clientIntent() != null,
        )

    /** Follows the add-on being installed, updated or removed while this screen shows. */
    private val packageChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.data?.schemeSpecificPart == BuildConfig.DEBIAN_PACKAGE) refreshDebian()
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        // Package broadcasts come from the system, which still reaches a receiver that is not exported.
        ContextCompat.registerReceiver(this, packageChanges, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        // The add-on may have been installed, updated or removed meanwhile.
        refreshDebian()
    }

    override fun onStop() {
        unregisterReceiver(packageChanges)
        super.onStop()
    }

    private fun clientIntent(): Intent? = packageManager.getLaunchIntentForPackage(BuildConfig.CLIENT_PACKAGE)

    private fun openClient() {
        clientIntent()?.let(::startActivity)
    }

    private fun copyLogin() {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(CLAUDE_LOGIN, CLAUDE_LOGIN))
        claudeCopied = true
    }

    private fun confirmClaude() {
        AlertDialog.Builder(this)
            .setTitle(R.string.runtime_claude_title)
            .setMessage(R.string.runtime_claude_confirm)
            .setPositiveButton(R.string.runtime_claude_accept) { _, _ -> app.claudeAgent.install() }
            .setNeutralButton(R.string.runtime_claude_terms) { _, _ ->
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ClaudeAgent.TERMS_URL))) }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmRemove() {
        AlertDialog.Builder(this)
            .setMessage(R.string.runtime_debian_remove_confirm)
            .setPositiveButton(R.string.runtime_debian_remove) { _, _ -> removeDebian() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun removeDebian() {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { runCatching { app.debian.remove { app.debianInUse() } } }
            refreshDebian()
        }
    }

    private fun refreshDebian() {
        lifecycleScope.launch {
            debianInfo.value = withContext(Dispatchers.IO) {
                app.engines.refresh()
                val addon = app.debianAddon.check()
                DebianInfo(
                    addon = addon,
                    usage = runCatching { app.debianFiles?.usage() ?: 0L }.getOrDefault(0L),
                    extracted = addon is DebianAddon.Available && app.debianFiles?.extracted(addon.sha256) == true,
                )
            }
        }
    }

    private fun onStartClicked() {
        // The Stop action lives in the notification: ask once, the service runs either way.
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(permission), 0)
        }
        startForegroundService(RuntimeService.startIntent(this))
    }
}
