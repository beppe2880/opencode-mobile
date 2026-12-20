package io.github.beppe2880.opencodemobile.feature.settings.update

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.AppRelease
import io.github.beppe2880.opencodemobile.core.domain.AppUpdate
import io.github.beppe2880.opencodemobile.core.domain.AppVersion
import io.github.beppe2880.opencodemobile.core.domain.DownloadedUpdate
import io.github.beppe2880.opencodemobile.core.domain.GitHubRateLimitException
import io.github.beppe2880.opencodemobile.core.domain.ReleaseNotes
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.UpdateChannel
import io.github.beppe2880.opencodemobile.core.domain.UpdateDownloadProgress
import io.github.beppe2880.opencodemobile.core.domain.UpdateInstaller
import io.github.beppe2880.opencodemobile.core.domain.UpdateNoticeStyle
import io.github.beppe2880.opencodemobile.core.domain.UpdateRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Clock

/**
 * What the app knows about updates for the whole app run, shared by the ViewModels of the
 * session list and of Settings. One instance for the whole app.
 */
class UpdateSheetSession {
    /**
     * The sheet was offered: answered or not, it does not open on its own again until the
     * process restarts. Read and written on the main thread by the ViewModels.
     */
    var shown: Boolean = false
        internal set

    private val found = MutableStateFlow<AppUpdate?>(null)

    /**
     * The newer release found by "Check for updates" in this app run: announced by the banner
     * even when it was skipped before, until it is skipped again.
     */
    internal val checked: StateFlow<AppUpdate?> = found.asStateFlow()

    internal fun check(update: AppUpdate?) {
        found.value = update
    }
}

/**
 * Announces a newer release of the app as chosen in Settings: a sheet with what changed, once per
 * app start, then a banner as a reminder; or only the banner. Nothing is checked on its own while
 * the notice is off. Without any release notes (a release saved by an older version of the app,
 * or an empty body) the window would have nothing to show: the banner stands in until the next
 * check brings them. Tapping the banner opens the sheet.
 *
 * With [automatic] false (Settings) it never looks for updates or opens the sheet on its own: only
 * "Check for updates" does, asking GitHub at once.
 *
 * Where [installer] supports it, "Download and install" downloads the release's APK inside the app
 * and then hands it to the system installer; elsewhere the notice opens the release page.
 */
class UpdateNoticeViewModel(
    private val updates: UpdateRepository,
    settings: SettingsRepository,
    private val appInfo: AppInfo,
    private val installer: UpdateInstaller,
    private val session: UpdateSheetSession,
    private val automatic: Boolean = true,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : BaseViewModel<UpdateNoticeState, UpdateNoticeEvent, UpdateNoticeEffect>(UpdateNoticeState(installedVersion = appInfo.versionName)) {

    /** The download of the announced APK, cancelled whenever it is no longer wanted. */
    private var downloadJob: Job? = null

    init {
        viewModelScope.launch {
            // An APK kept by a download of an earlier app run: offered again unless this app was
            // updated or the kept version is older than the installed one.
            // The store announces and installs its own updates.
            if (appInfo.updateTarget.updatedByStore) return@launch
            val kept = installer.downloaded()
            if (kept != null) {
                if (AppVersion.isUpdate(kept.version, appInfo.versionName)) {
                    updateState { it.copy(downloaded = kept) }
                } else {
                    installer.deleteDownloaded()
                }
            }
            val styles = settings.settings.map { it.updateNotice }.distinctUntilChanged()
            combine(styles, session.checked) { style, checked -> style to checked }.collectLatest { (style, checked) ->
                val update = when {
                    checked != null -> checked
                    !automatic || style == UpdateNoticeStyle.Off -> null
                    else -> updates.availableUpdate(appInfo.versionName)
                }
                announce(update, style)
            }
        }
    }

    private fun announce(update: AppUpdate?, style: UpdateNoticeStyle) {
        val changes = changesOf(update)
        // A nightly build asks about every new nightly, also one without user-facing changes.
        val nightly = UpdateChannel.of(appInfo.versionName) == UpdateChannel.Nightly
        val window = automatic && update != null && style == UpdateNoticeStyle.Window && (changes.isNotEmpty() || nightly) && !session.shown
        if (window) session.shown = true
        val version = update?.latest?.version
        // A different release: what was downloaded belongs to the one announced before.
        if (version != currentState.release?.version) cancelDownload()
        updateState { state ->
            val kept = state.downloaded?.takeIf { it.version == version }
            state.copy(
                release = update?.latest,
                action = update?.latest?.let(appInfo.updateTarget::actionFor),
                style = style,
                changes = changes,
                sheetVisible = window || (state.sheetVisible && update != null),
                // The window is there to show what changed.
                changelogVisible = if (window) true else state.changelogVisible,
                download = when {
                    version == null -> null
                    // The download of this release is going on, or was cancelled.
                    state.download != null && state.release?.version == version -> state.download
                    // Downloaded in an earlier app run: the sheet offers Install.
                    kept != null -> UpdateDownload.Ready(kept.size)
                    else -> null
                },
            )
        }
    }

    override fun onEvent(event: UpdateNoticeEvent) {
        if (event == UpdateNoticeEvent.CheckNow) return checkNow()
        // Settings sends Install with no release to show: it installs the kept APK.
        if (event == UpdateNoticeEvent.Install) return install()
        val release = currentState.release ?: return
        when (event) {
            UpdateNoticeEvent.Open -> open(release)
            UpdateNoticeEvent.Later -> {
                updateState { it.copy(sheetVisible = false) }
                // Only a finished download outlives the sheet: reopening it offers Install.
                if (currentState.download.let { it != null && it !is UpdateDownload.Ready }) {
                    cancelDownload()
                    updateState { it.copy(download = null) }
                }
            }
            UpdateNoticeEvent.ShowSheet -> {
                session.shown = true
                updateState { it.copy(sheetVisible = true, changelogVisible = false) }
            }
            UpdateNoticeEvent.ToggleChangelog -> updateState { it.copy(changelogVisible = !it.changelogVisible) }
            UpdateNoticeEvent.CancelDownload -> {
                cancelDownload()
                updateState { it.copy(download = null) }
            }
            UpdateNoticeEvent.RetryDownload -> startDownload(release)
            UpdateNoticeEvent.OpenInstallSettings -> installer.openInstallSettings()
            UpdateNoticeEvent.Resumed ->
                if (currentState.download == UpdateDownload.NeedsPermission && installer.canInstall()) startDownload(release)
            UpdateNoticeEvent.Install -> Unit
            UpdateNoticeEvent.OpenReleasePage -> {
                cancelDownload()
                updateState { it.copy(download = null, sheetVisible = false) }
                sendEffect(UpdateNoticeEffect.OpenUrl(release.url))
            }
            UpdateNoticeEvent.Dismiss -> {
                cancelDownload()
                // Skipping the version drops the APK kept for it too.
                val skipped = currentState.downloaded?.version == release.version
                if (skipped) installer.deleteDownloaded()
                updateState {
                    it.copy(
                        release = null,
                        action = null,
                        changes = emptyList(),
                        sheetVisible = false,
                        download = null,
                        downloaded = if (skipped) null else it.downloaded,
                    )
                }
                viewModelScope.launch {
                    updates.dismiss(release)
                    if (session.checked.value?.latest == release) session.check(null)
                }
            }
            UpdateNoticeEvent.CheckNow -> Unit
        }
    }

    /** Hands the kept APK to the system installer: the one of the sheet's release, or the kept one. */
    private fun install() {
        val ready = currentState.download is UpdateDownload.Ready
        val version = currentState.downloaded?.version
            ?: currentState.release?.version?.takeIf { ready }
            ?: return
        installer.install(version)
    }

    /** The main action: download the APK inside the app, or open the release page or the store. */
    private fun open(release: AppRelease) {
        if (currentState.action?.kind == UpdateActionKind.DownloadAndInstall) {
            // The sheet stays open: it shows the download in place of its actions.
            startDownload(release)
            return
        }
        currentState.action?.let { sendEffect(UpdateNoticeEffect.OpenUrl(it.url)) }
        updateState { it.copy(sheetVisible = false) }
    }

    /**
     * Downloads [release]'s APK, or asks for the install permission first. The bytes go to the
     * state as they arrive, with the speed of the last second or so.
     */
    private fun startDownload(release: AppRelease) {
        if (!installer.supported) return
        cancelDownload()
        if (!installer.canInstall()) {
            updateState { it.copy(download = UpdateDownload.NeedsPermission) }
            return
        }
        updateState { it.copy(download = UpdateDownload.Running(0, release.apk?.size ?: 0)) }
        downloadJob = viewModelScope.launch {
            val samples = ArrayDeque<Pair<Long, Long>>()
            try {
                installer.download(release).collect { progress ->
                    when (progress) {
                        is UpdateDownloadProgress.Progress -> {
                            val time = now()
                            samples.addLast(time to progress.downloaded)
                            while (samples.size > 2 && time - samples.first().first > SPEED_WINDOW_MS) samples.removeFirst()
                            updateState {
                                it.copy(download = UpdateDownload.Running(progress.downloaded, progress.total, speedOf(samples)))
                            }
                        }
                        UpdateDownloadProgress.Done -> {
                            val size = release.apk?.size ?: 0
                            updateState {
                                it.copy(
                                    download = UpdateDownload.Ready(size),
                                    // Kept across restarts until it is installed or skipped.
                                    downloaded = DownloadedUpdate(release.version, size),
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Offline, or the checksums did not match: try again, or open the release page.
                updateState { it.copy(download = UpdateDownload.Failed) }
            }
        }
    }

    private fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    /** Bytes per second over the samples of the last [SPEED_WINDOW_MS]; 0 until one is long enough. */
    private fun speedOf(samples: List<Pair<Long, Long>>): Long {
        if (samples.size < 2) return 0
        val last = samples.last()
        val inside = samples.indexOfFirst { last.first - it.first <= SPEED_WINDOW_MS }
        // The oldest sample in the window; the one before when the window holds only the newest.
        val first = if (inside in 0 until samples.lastIndex) samples[inside] else samples[samples.lastIndex - 1]
        val span = last.first - first.first
        if (span < SPEED_MIN_SPAN_MS) return 0
        return ((last.second - first.second) * 1000 / span).coerceAtLeast(0)
    }

    private fun checkNow() {
        if (currentState.check == UpdateCheck.Checking || appInfo.updateTarget.updatedByStore) return
        updateState { it.copy(check = UpdateCheck.Checking) }
        viewModelScope.launch {
            updates.checkNow(appInfo.versionName).fold(
                onSuccess = { update ->
                    if (update == null) {
                        updateState { it.copy(check = UpdateCheck.UpToDate) }
                    } else {
                        // Asked for: no window of its own on top of this one later.
                        session.shown = true
                        updateState {
                            it.copy(
                                check = UpdateCheck.Idle,
                                release = update.latest,
                                action = appInfo.updateTarget.actionFor(update.latest),
                                changes = changesOf(update),
                                sheetVisible = true,
                                changelogVisible = false,
                            )
                        }
                        // The session list shows it too, as a banner once the sheet is closed.
                        session.check(update)
                    }
                },
                onFailure = { e ->
                    updateState {
                        it.copy(
                            check = if (e is GitHubRateLimitException) UpdateCheck.RateLimited(e.retryAtMillis) else UpdateCheck.Failed,
                        )
                    }
                },
            )
        }
    }

    /** Versions without notes are left out of the sheet. */
    private fun changesOf(update: AppUpdate?): List<VersionChanges> = update?.releases.orEmpty()
        .map { VersionChanges(it.version, ReleaseNotes.parse(it.notes)) }
        .filter { it.sections.isNotEmpty() }

    private companion object {
        /** How far back the download speed is averaged. */
        const val SPEED_WINDOW_MS = 1_500L

        /** Below this span the speed of two samples is noise. */
        const val SPEED_MIN_SPAN_MS = 500L
    }
}
