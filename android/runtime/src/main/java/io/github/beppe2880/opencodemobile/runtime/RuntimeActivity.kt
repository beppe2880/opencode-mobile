package io.github.beppe2880.opencodemobile.runtime

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.format.Formatter
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shows the runtime state with Start and Stop, and the engine choice; the service never starts
 * without the user.
 */
class RuntimeActivity : Activity() {

    private val app by lazy { runtimeApplication }
    private val controller by lazy { runtimeController }
    private val scope: CoroutineScope = MainScope()
    private var observer: Job? = null

    /** The add-on and the Debian files on disk, refreshed on start and after changes. */
    private val debianInfo = MutableStateFlow(DebianInfo(DebianAddon.NotInstalled, 0))
    private lateinit var state: TextView
    private lateinit var detail: TextView
    private lateinit var start: Button
    private lateinit var stop: Button
    private lateinit var engines: RadioGroup
    private lateinit var native: RadioButton
    private lateinit var debian: RadioButton
    private lateinit var debianNote: TextView
    private lateinit var usage: TextView
    private lateinit var remove: Button
    private lateinit var claudeStatus: TextView
    private lateinit var claude: Button

    private class DebianInfo(val addon: DebianAddon, val usage: Long)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val padding = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 24f, resources.displayMetrics).toInt()
        state = TextView(this).apply {
            id = R.id.runtime_state
            setTextAppearance(android.R.style.TextAppearance_Material_Title)
        }
        detail = TextView(this).apply { id = R.id.runtime_detail }
        start = Button(this).apply {
            id = R.id.runtime_start
            setText(R.string.runtime_start)
            setOnClickListener { onStartClicked() }
        }
        stop = Button(this).apply {
            id = R.id.runtime_stop
            setText(R.string.runtime_stop)
            setOnClickListener { controller.stop() }
        }
        val intro = TextView(this).apply { setText(R.string.runtime_intro) }
        val engineTitle = TextView(this).apply {
            setText(R.string.runtime_engine_title)
            setTextAppearance(android.R.style.TextAppearance_Material_Subhead)
        }
        native = RadioButton(this).apply {
            id = R.id.runtime_engine_native
            setText(R.string.runtime_engine_native)
        }
        debian = RadioButton(this).apply {
            id = R.id.runtime_engine_debian
            setText(R.string.runtime_engine_debian)
        }
        engines = RadioGroup(this).apply {
            id = R.id.runtime_engine
            addView(native)
            addView(debian)
            check(if (app.engines.engine.value == RuntimeEngine.DEBIAN) R.id.runtime_engine_debian else R.id.runtime_engine_native)
            setOnCheckedChangeListener { _, checked ->
                onEngineSelected(if (checked == R.id.runtime_engine_debian) RuntimeEngine.DEBIAN else RuntimeEngine.NATIVE)
            }
        }
        val switchNote = TextView(this).apply { setText(R.string.runtime_engine_switch_note) }
        debianNote = TextView(this).apply { id = R.id.runtime_debian_note }
        usage = TextView(this).apply { id = R.id.runtime_debian_usage }
        remove = Button(this).apply {
            id = R.id.runtime_debian_remove
            setText(R.string.runtime_debian_remove)
            setOnClickListener { confirmRemove() }
        }
        val dnsNote = TextView(this).apply { setText(R.string.runtime_debian_dns_note) }
        val dataNote = TextView(this).apply {
            id = R.id.runtime_data_note
            setText(R.string.runtime_data_note)
        }
        val limitsNote = TextView(this).apply { setText(R.string.runtime_limits_note) }
        val claudeTitle = TextView(this).apply {
            setText(R.string.runtime_claude_title)
            setTextAppearance(android.R.style.TextAppearance_Material_Subhead)
        }
        claudeStatus = TextView(this).apply { id = R.id.runtime_claude_status }
        claude = Button(this).apply {
            id = R.id.runtime_claude_button
            setOnClickListener { onClaudeClicked() }
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            listOf(
                intro, state, detail, start, stop, engineTitle, engines, switchNote,
                debianNote, usage, remove, dnsNote, claudeTitle, claudeStatus, claude, dataNote, limitsNote,
            ).forEach { view ->
                addView(
                    view,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = padding / 2
                    },
                )
            }
            ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                view.setPadding(padding + bars.left, padding + bars.top, padding + bars.right, padding + bars.bottom)
                insets
            }
        }
        setContentView(ScrollView(this).apply { addView(content) })
    }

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
        observer = scope.launch {
            launch { combine(app.claudeAgent.state, app.engines.engine, ::Pair).collect { (state, engine) -> renderClaude(state, engine) } }
            combine(controller.status, app.engines.engine, app.debian.phase, debianInfo, ::Screen).collect(::render)
        }
    }

    override fun onStop() {
        unregisterReceiver(packageChanges)
        observer?.cancel()
        observer = null
        super.onStop()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private class Screen(val status: RuntimeStatus, val engine: RuntimeEngine, val phase: DebianPhase, val debian: DebianInfo)

    private var lastStatus: RuntimeStatus? = null

    private fun render(screen: Screen) {
        val status = screen.status
        state.text = statusText(this, status)
        start.isEnabled = status == RuntimeStatus.Stopped || status == RuntimeStatus.Error
        stop.isEnabled = status == RuntimeStatus.Starting || status is RuntimeStatus.Running

        val phaseText = when (val phase = screen.phase) {
            is DebianPhase.Copying -> phase.percent?.let { getString(R.string.runtime_debian_copying, it) }
                ?: getString(R.string.runtime_debian_copying_unknown)
            DebianPhase.Extracting -> getString(R.string.runtime_debian_extracting)
            DebianPhase.Unavailable -> getString(R.string.runtime_debian_unavailable)
            DebianPhase.NoSpace -> getString(R.string.runtime_debian_no_space)
            DebianPhase.Damaged -> getString(R.string.runtime_debian_damaged)
            DebianPhase.Idle -> null
        }
        detail.text = phaseText.orEmpty()
        detail.visibility = if (phaseText == null) View.GONE else View.VISIBLE

        val addon = screen.debian.addon
        val debianReady = app.debianBundled && addon is DebianAddon.Available
        engines.check(if (screen.engine == RuntimeEngine.DEBIAN) R.id.runtime_engine_debian else R.id.runtime_engine_native)
        native.isEnabled = app.nativeBundled
        // A selected but unusable engine stays selectable, so the user can switch away from it.
        debian.isEnabled = debianReady || screen.engine == RuntimeEngine.DEBIAN
        val note = when {
            !app.debianBundled -> getString(R.string.runtime_debian_not_bundled)
            addon == DebianAddon.NotInstalled -> getString(R.string.runtime_debian_not_installed)
            addon == DebianAddon.Untrusted -> getString(R.string.runtime_debian_untrusted)
            addon == DebianAddon.OtherAbi || app.debianFiles == null -> getString(R.string.runtime_debian_other_abi)
            else -> null
        }
        debianNote.text = note.orEmpty()
        debianNote.visibility = if (note == null) View.GONE else View.VISIBLE

        val bytes = screen.debian.usage
        usage.text = if (bytes > 0) {
            getString(R.string.runtime_debian_usage, Formatter.formatShortFileSize(this, bytes))
        } else {
            getString(R.string.runtime_debian_usage_none)
        }
        remove.isEnabled = bytes > 0 && !app.debianInUse()

        // Files appear while preparing and leave when the archive is cleaned up.
        val previous = lastStatus
        if (previous != null && previous::class != status::class) refreshDebian()
        lastStatus = status
    }

    private fun renderClaude(state: ClaudeAgentState, engine: RuntimeEngine) {
        claudeStatus.text = when (state) {
            ClaudeAgentState.Missing -> getString(R.string.runtime_claude_missing)
            is ClaudeAgentState.Downloading -> getString(R.string.runtime_claude_downloading, state.percent ?: 0)
            ClaudeAgentState.Installed -> getString(R.string.runtime_claude_installed)
            ClaudeAgentState.Failed -> getString(R.string.runtime_claude_failed)
            ClaudeAgentState.NoSpace -> getString(R.string.runtime_claude_no_space)
        }
        claude.setText(
            when (state) {
                ClaudeAgentState.Installed -> R.string.runtime_claude_remove
                is ClaudeAgentState.Downloading -> android.R.string.cancel
                else -> R.string.runtime_claude_install
            },
        )
        // Claude Code is a glibc program: it runs only in Debian. What is there can always be removed.
        claude.isEnabled = engine == RuntimeEngine.DEBIAN || state == ClaudeAgentState.Installed || state is ClaudeAgentState.Downloading
    }

    private fun onClaudeClicked() {
        when (app.claudeAgent.state.value) {
            is ClaudeAgentState.Downloading -> app.claudeAgent.remove()
            ClaudeAgentState.Installed -> scope.launch(Dispatchers.IO) { app.claudeAgent.remove() }
            else -> AlertDialog.Builder(this)
                .setTitle(R.string.runtime_claude_title)
                .setMessage(R.string.runtime_claude_confirm)
                .setPositiveButton(R.string.runtime_claude_accept) { _, _ -> app.claudeAgent.install() }
                .setNeutralButton(R.string.runtime_claude_terms) { _, _ ->
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ClaudeAgent.TERMS_URL))) }
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    private fun onEngineSelected(engine: RuntimeEngine) {
        if (!app.engines.select(engine)) return
        // A running service follows the choice at once; a stopped one uses it on the next start.
        controller.restart()
    }

    private fun confirmRemove() {
        AlertDialog.Builder(this)
            .setMessage(R.string.runtime_debian_remove_confirm)
            .setPositiveButton(R.string.runtime_debian_remove) { _, _ -> removeDebian() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun removeDebian() {
        remove.isEnabled = false
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { app.debian.remove { app.debianInUse() } } }
            refreshDebian()
        }
    }

    private fun refreshDebian() {
        scope.launch {
            debianInfo.value = withContext(Dispatchers.IO) {
                app.engines.refresh()
                DebianInfo(app.debianAddon.check(), runCatching { app.debianFiles?.usage() ?: 0L }.getOrDefault(0L))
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
