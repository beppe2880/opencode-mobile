package io.github.beppe2880.opencodemobile.runtime

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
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

    /** The Debian files on disk, refreshed on start and after changes. */
    private val debianInfo = MutableStateFlow(DebianInfo(0, extracted = false))
    private var claudeSkipped by mutableStateOf(false)

    private class DebianInfo(val usage: Long, val extracted: Boolean)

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
        )
        val initial = RuntimeScreenState(engine = app.engines.engine.value)
        setContent {
            val state by remember { base }.collectAsStateWithLifecycle(initial)
            OcTheme { RuntimeScreen(state.copy(claudeSkipped = claudeSkipped), actions) }
        }
    }

    private fun screenState(status: RuntimeStatus, engine: RuntimeEngine, phase: DebianPhase, debian: DebianInfo, claude: ClaudeAgentState) =
        RuntimeScreenState(
            status = status,
            engine = engine,
            phase = phase,
            nativeBundled = app.nativeBundled,
            debianUsable = app.debianBundled,
            debianNote = if (app.debianBundled) null else R.string.runtime_debian_not_bundled,
            debianBytes = debian.usage,
            debianInstalled = debian.extracted,
            nativeChosen = app.engines.nativeChosen,
            claude = claude,
            clientInstalled = clientIntent() != null,
        )

    override fun onStart() {
        super.onStart()
        refreshDebian()
    }

    private fun clientIntent(): Intent? = packageManager.getLaunchIntentForPackage(BuildConfig.CLIENT_PACKAGE)

    private fun openClient() {
        clientIntent()?.let(::startActivity)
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
                val sha256 = app.debianArchive.sha256()
                DebianInfo(
                    usage = runCatching { app.debianFiles?.usage() ?: 0L }.getOrDefault(0L),
                    extracted = sha256 != null && app.debianFiles?.extracted(sha256) == true,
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
