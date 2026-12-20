package io.github.beppe2880.opencodemobile.feature.settings.update

import io.github.beppe2880.opencodemobile.core.domain.AppRelease
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AppUpdate
import io.github.beppe2880.opencodemobile.core.domain.DownloadedUpdate
import io.github.beppe2880.opencodemobile.core.domain.GitHubRateLimitException
import io.github.beppe2880.opencodemobile.core.domain.ReleaseApk
import io.github.beppe2880.opencodemobile.core.domain.ReleaseNote
import io.github.beppe2880.opencodemobile.core.domain.ReleaseSectionKind
import io.github.beppe2880.opencodemobile.core.domain.UpdateDownloadProgress
import io.github.beppe2880.opencodemobile.core.domain.UpdateInstaller
import io.github.beppe2880.opencodemobile.core.domain.UpdateNoticeStyle
import io.github.beppe2880.opencodemobile.core.domain.UpdateRepository
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.feature.settings.FakeSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class UpdateNoticeViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val release = release("1.0.0", "### Features\n\n* **chat:** Newest ([#2](https://x/2))")
    private val older = release("0.9.5", "### Bug fixes\n\n* Older fix")
    private val updates = FakeUpdates(AppUpdate(release, listOf(release, older)))
    private val settings = FakeSettings()
    private val session = UpdateSheetSession()
    private val installer = FakeInstaller()
    private var clock = 0L

    private val apk = ReleaseApk("${DOWNLOAD}v1.0.0/OpenCode-Mobile-v1.0.0.apk", 8_544_396, "${DOWNLOAD}v1.0.0/SHA256SUMS")

    /** [release] with its APK attached, as GitHub lists it. */
    private fun downloadable() = release.copy(apk = apk).also { updates.update = AppUpdate(it, listOf(it)) }

    private fun release(version: String, notes: String) =
        AppRelease(version, "https://github.com/beppe2880/opencode-mobile/releases/tag/v$version", notes)

    /** The session list's ViewModel, or with [automatic] false the one of Settings. */
    private fun vm(target: UpdateTarget = UpdateTarget.Android, automatic: Boolean = true, installed: String = "0.9.0") =
        UpdateNoticeViewModel(updates, settings, AppInfo(installed, "2.0.27", target), installer, session, automatic, now = { clock })

    private fun style(style: UpdateNoticeStyle) {
        settings.settings.value = AppSettings(updateNotice = style)
    }

    @Test
    fun `by default a newer release opens the sheet with what changed in every version`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        val state = vm.state.value
        assertTrue(state.sheetVisible)
        assertFalse(state.bannerVisible)
        assertEquals(release, state.release)
        assertEquals("0.9.0", state.installedVersion)
        assertEquals(listOf("1.0.0", "0.9.5"), state.changes.map { it.version })
        assertEquals(ReleaseSectionKind.Features, state.changes[0].sections.single().kind)
        assertEquals(listOf(ReleaseNote("Newest", "chat")), state.changes[0].sections.single().items)
        assertEquals(listOf(ReleaseNote("Older fix")), state.changes[1].sections.single().items)
        // The window shows what changed at once.
        assertTrue(state.changelogVisible)
        assertEquals(listOf("0.9.0"), updates.checkedWith)
    }

    @Test
    fun `the main action opens the release page and closes the sheet`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        assertEquals(UpdateActionKind.Download, vm.state.value.action?.kind)
        vm.onEvent(UpdateNoticeEvent.Open)
        assertEquals(UpdateNoticeEffect.OpenUrl(release.url), vm.effect.first())
        assertFalse(vm.state.value.sheetVisible)
        assertEquals(emptyList<AppRelease>(), updates.dismissed)
    }

    @Test
    fun `iOS opens the release notes, a store page wins when the platform has one`() = runTest(main.testDispatcher) {
        val ios = vm(UpdateTarget.Ios)
        advanceUntilIdle()
        assertEquals(UpdateAction(UpdateActionKind.ReleaseNotes, release.url), ios.state.value.action)

        val store = vm(UpdateTarget(releaseHasDownload = false, storeUrl = "https://apps.apple.com/app/id1"))
        advanceUntilIdle()
        assertEquals(UpdateActionKind.Store, store.state.value.action?.kind)
    }

    @Test
    fun `a build the store updates never announces a GitHub release, not even when asked`() = runTest(main.testDispatcher) {
        val play = UpdateTarget(releaseHasDownload = false, storeUrl = PLAY, updatedByStore = true)
        val list = vm(play)
        val inSettings = vm(play, automatic = false)
        advanceUntilIdle()
        inSettings.onEvent(UpdateNoticeEvent.CheckNow)
        advanceUntilIdle()

        for (vm in listOf(list, inSettings)) {
            assertNull(vm.state.value.release)
            assertFalse(vm.state.value.sheetVisible)
            assertFalse(vm.state.value.bannerVisible)
        }
        assertEquals(emptyList<String>(), updates.checkedWith)
        assertEquals(emptyList<String>(), updates.checkedNowWith)
    }

    @Test
    fun `later closes the sheet for this app run only`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.Later)
        assertFalse(vm.state.value.sheetVisible)
        assertEquals(emptyList<AppRelease>(), updates.dismissed)
        // The window becomes a banner, as a reminder.
        assertTrue(vm.state.value.bannerVisible)

        // The session list is opened again in the same process: no sheet, the banner.
        val again = vm()
        advanceUntilIdle()
        assertEquals(release, again.state.value.release)
        assertFalse(again.state.value.sheetVisible)
        assertTrue(again.state.value.bannerVisible)

        // A new process (a new session holder) asks again.
        val nextStart = UpdateNoticeViewModel(updates, settings, AppInfo("0.9.0", "2.0.27", UpdateTarget.Android), installer, UpdateSheetSession())
        advanceUntilIdle()
        assertTrue(nextStart.state.value.sheetVisible)
    }

    @Test
    fun `skip hides the release and remembers it`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.Dismiss)
        advanceUntilIdle()

        assertNull(vm.state.value.release)
        assertNull(vm.state.value.action)
        assertFalse(vm.state.value.sheetVisible)
        assertEquals(listOf(release), updates.dismissed)

        val nextStart = UpdateNoticeViewModel(updates, settings, AppInfo("0.9.0", "2.0.27", UpdateTarget.Android), installer, UpdateSheetSession())
        advanceUntilIdle()
        assertNull(nextStart.state.value.release)
        assertFalse(nextStart.state.value.sheetVisible)
    }

    @Test
    fun `banner mode shows the banner and never the sheet`() = runTest(main.testDispatcher) {
        style(UpdateNoticeStyle.Banner)
        val vm = vm()
        advanceUntilIdle()

        assertTrue(vm.state.value.bannerVisible)
        assertFalse(vm.state.value.sheetVisible)
        assertFalse(session.shown)

        vm.onEvent(UpdateNoticeEvent.Dismiss)
        advanceUntilIdle()
        assertFalse(vm.state.value.bannerVisible)
        assertEquals(listOf(release), updates.dismissed)
    }

    @Test
    fun `nothing is checked while the notice is off`() = runTest(main.testDispatcher) {
        style(UpdateNoticeStyle.Off)
        val vm = vm()
        advanceUntilIdle()

        assertNull(vm.state.value.release)
        assertFalse(vm.state.value.sheetVisible)
        assertFalse(vm.state.value.bannerVisible)
        assertEquals(emptyList<String>(), updates.checkedWith)

        style(UpdateNoticeStyle.Banner)
        advanceUntilIdle()
        assertTrue(vm.state.value.bannerVisible)

        style(UpdateNoticeStyle.Off)
        advanceUntilIdle()
        assertNull(vm.state.value.release)
        assertFalse(vm.state.value.bannerVisible)
    }

    @Test
    fun `without notes the window falls back to the banner until the next check brings them`() = runTest(main.testDispatcher) {
        // As saved by the former app: version and page only.
        val bare = AppRelease(release.version, release.url)
        updates.update = AppUpdate(bare, listOf(bare, older.copy(notes = "")))
        val vm = vm()
        advanceUntilIdle()

        assertFalse(vm.state.value.sheetVisible)
        assertTrue(vm.state.value.bannerVisible)
        assertEquals(emptyList<VersionChanges>(), vm.state.value.changes)
        assertFalse(session.shown)

        // The next daily check, at a later start, stored the notes: the sheet shows, once.
        updates.update = AppUpdate(release, listOf(release, older))
        val nextStart = vm()
        advanceUntilIdle()
        assertTrue(nextStart.state.value.sheetVisible)
        assertFalse(nextStart.state.value.bannerVisible)
        nextStart.onEvent(UpdateNoticeEvent.Later)
        // Closed with Later: the banner stays as a reminder.
        assertTrue(nextStart.state.value.bannerVisible)
        val again = vm()
        advanceUntilIdle()
        assertFalse(again.state.value.sheetVisible)
        assertTrue(again.state.value.bannerVisible)
    }

    @Test
    fun `a nightly build asks about the next nightly even without user-facing changes`() = runTest(main.testDispatcher) {
        val next = AppRelease("0.9.0-nightly.121", "https://github.com/beppe2880/opencode-mobile/releases/tag/nightly", "No user-facing changes.", apk = apk)
        updates.update = AppUpdate(next, listOf(next))
        val vm = vm(installed = "0.9.0-nightly.120+abc1234")
        advanceUntilIdle()

        assertTrue(vm.state.value.sheetVisible)
        assertEquals(UpdateActionKind.DownloadAndInstall, vm.state.value.action?.kind)
        assertTrue(session.shown)
    }

    @Test
    fun `versions without notes are left out of the sheet`() = runTest(main.testDispatcher) {
        updates.update = AppUpdate(release, listOf(release, older.copy(notes = "Nothing structured here.")))
        val vm = vm()
        advanceUntilIdle()

        assertTrue(vm.state.value.sheetVisible)
        assertEquals(listOf("1.0.0"), vm.state.value.changes.map { it.version })
    }

    @Test
    fun `no update, as in the demo or offline before any check, shows nothing`() = runTest(main.testDispatcher) {
        val vm = UpdateNoticeViewModel(FakeUpdates(null), settings, AppInfo("0.9.0", "2.0.27", UpdateTarget.Android), installer, session)
        advanceUntilIdle()

        assertNull(vm.state.value.release)
        assertFalse(vm.state.value.sheetVisible)
        assertFalse(vm.state.value.bannerVisible)
        // Nothing was shown, so a later start with an update still gets its sheet.
        assertFalse(session.shown)
        vm.onEvent(UpdateNoticeEvent.Open)
        vm.onEvent(UpdateNoticeEvent.Dismiss)
    }

    @Test
    fun `tapping the banner opens the sheet with the changelog folded`() = runTest(main.testDispatcher) {
        style(UpdateNoticeStyle.Banner)
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.ShowSheet)
        assertTrue(vm.state.value.sheetVisible)
        assertFalse(vm.state.value.bannerVisible)
        assertFalse(vm.state.value.changelogVisible)

        vm.onEvent(UpdateNoticeEvent.ToggleChangelog)
        assertTrue(vm.state.value.changelogVisible)

        vm.onEvent(UpdateNoticeEvent.Later)
        assertFalse(vm.state.value.sheetVisible)
        assertTrue(vm.state.value.bannerVisible)
    }

    @Test
    fun `settings never looks for updates on its own`() = runTest(main.testDispatcher) {
        val settingsVm = vm(automatic = false)
        advanceUntilIdle()

        assertNull(settingsVm.state.value.release)
        assertFalse(settingsVm.state.value.sheetVisible)
        assertEquals(emptyList<String>(), updates.checkedWith)
        assertFalse(session.shown)
    }

    @Test
    fun `check now says when the installed version is the newest`() = runTest(main.testDispatcher) {
        updates.now = Result.success(null)
        val gate = CompletableDeferred<Unit>()
        updates.gate = gate
        val vm = vm(automatic = false)
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.CheckNow)
        advanceUntilIdle()
        assertEquals(UpdateCheck.Checking, vm.state.value.check)
        // A second tap while checking does not ask again.
        vm.onEvent(UpdateNoticeEvent.CheckNow)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(UpdateCheck.UpToDate, vm.state.value.check)
        assertFalse(vm.state.value.sheetVisible)
        assertEquals(listOf("0.9.0"), updates.checkedNowWith)
    }

    @Test
    fun `check now says when GitHub's rate limit is over`() = runTest(main.testDispatcher) {
        updates.now = Result.failure(GitHubRateLimitException(123L))
        val vm = vm(automatic = false)
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.CheckNow)
        advanceUntilIdle()
        assertEquals(UpdateCheck.RateLimited(123L), vm.state.value.check)
        assertFalse(vm.state.value.sheetVisible)
    }

    @Test
    fun `check now with a rate limit of no known end still says so`() = runTest(main.testDispatcher) {
        updates.now = Result.failure(GitHubRateLimitException(null))
        val vm = vm(automatic = false)
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.CheckNow)
        advanceUntilIdle()
        assertEquals(UpdateCheck.RateLimited(null), vm.state.value.check)
    }

    @Test
    fun `check now reports a failure`() = runTest(main.testDispatcher) {
        updates.now = Result.failure(IllegalStateException("offline"))
        val vm = vm(automatic = false)
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.CheckNow)
        advanceUntilIdle()
        assertEquals(UpdateCheck.Failed, vm.state.value.check)
        assertFalse(vm.state.value.sheetVisible)

        // Tried again once back online.
        updates.now = Result.success(null)
        vm.onEvent(UpdateNoticeEvent.CheckNow)
        advanceUntilIdle()
        assertEquals(UpdateCheck.UpToDate, vm.state.value.check)
    }

    @Test
    fun `check now opens the sheet for a skipped version and the list shows it after Later`() = runTest(main.testDispatcher) {
        style(UpdateNoticeStyle.Banner)
        updates.dismissed += release
        val list = vm()
        val settingsVm = vm(automatic = false)
        advanceUntilIdle()
        assertFalse(list.state.value.bannerVisible)

        settingsVm.onEvent(UpdateNoticeEvent.CheckNow)
        advanceUntilIdle()
        val state = settingsVm.state.value
        assertEquals(UpdateCheck.Idle, state.check)
        assertTrue(state.sheetVisible)
        assertEquals(release, state.release)
        assertFalse(state.changelogVisible)
        assertEquals(listOf("1.0.0", "0.9.5"), state.changes.map { it.version })

        settingsVm.onEvent(UpdateNoticeEvent.Later)
        assertTrue(list.state.value.bannerVisible)
        assertFalse(list.state.value.sheetVisible)
    }

    @Test
    fun `with the notice off check now still opens the sheet but no banner follows`() = runTest(main.testDispatcher) {
        style(UpdateNoticeStyle.Off)
        val list = vm()
        val settingsVm = vm(automatic = false)
        advanceUntilIdle()

        settingsVm.onEvent(UpdateNoticeEvent.CheckNow)
        advanceUntilIdle()
        assertTrue(settingsVm.state.value.sheetVisible)
        assertEquals(emptyList<String>(), updates.checkedWith)

        settingsVm.onEvent(UpdateNoticeEvent.Later)
        assertFalse(list.state.value.bannerVisible)
        assertFalse(list.state.value.sheetVisible)
    }

    @Test
    fun `an update found by check now does not open the window again`() = runTest(main.testDispatcher) {
        val settingsVm = vm(automatic = false)
        advanceUntilIdle()
        settingsVm.onEvent(UpdateNoticeEvent.CheckNow)
        advanceUntilIdle()
        assertTrue(session.shown)

        val list = vm()
        advanceUntilIdle()
        assertFalse(list.state.value.sheetVisible)
        assertTrue(list.state.value.bannerVisible)
    }

    @Test
    fun `skipping the version found by check now hides the banner too`() = runTest(main.testDispatcher) {
        style(UpdateNoticeStyle.Banner)
        val list = vm()
        val settingsVm = vm(automatic = false)
        advanceUntilIdle()
        settingsVm.onEvent(UpdateNoticeEvent.CheckNow)
        advanceUntilIdle()

        settingsVm.onEvent(UpdateNoticeEvent.Dismiss)
        advanceUntilIdle()
        assertFalse(settingsVm.state.value.sheetVisible)
        assertEquals(listOf(release), updates.dismissed)
        assertNull(list.state.value.release)
        assertFalse(list.state.value.bannerVisible)
    }

    @Test
    fun `open downloads in the app once the install permission is granted`() = runTest(main.testDispatcher) {
        val release = downloadable()
        installer.allowed = false
        val vm = vm()
        advanceUntilIdle()
        assertEquals(UpdateActionKind.DownloadAndInstall, vm.state.value.action?.kind)

        // The sheet stays open, asking for the system setting instead of downloading.
        vm.onEvent(UpdateNoticeEvent.Open)
        assertTrue(vm.state.value.sheetVisible)
        assertEquals(UpdateDownload.NeedsPermission, vm.state.value.download)

        // Back from the settings without the permission: still nothing downloaded.
        vm.onEvent(UpdateNoticeEvent.Resumed)
        advanceUntilIdle()
        assertEquals(UpdateDownload.NeedsPermission, vm.state.value.download)
        assertEquals(emptyList<AppRelease>(), installer.started)

        // Allowed: the download starts.
        installer.allowed = true
        vm.onEvent(UpdateNoticeEvent.Resumed)
        advanceUntilIdle()
        assertEquals(listOf(release), installer.started)
        assertEquals(UpdateDownload.Running(0, apk.size), vm.state.value.download)

        installer.steps.send(UpdateDownloadProgress.Progress(1_000_000, apk.size))
        advanceUntilIdle()
        assertEquals(UpdateDownload.Running(1_000_000, apk.size), vm.state.value.download)

        installer.steps.send(UpdateDownloadProgress.Done)
        advanceUntilIdle()
        assertEquals(UpdateDownload.Ready(apk.size), vm.state.value.download)

        // Install hands the APK to the system installer and leaves the sheet ready.
        vm.onEvent(UpdateNoticeEvent.Install)
        assertEquals(listOf("1.0.0"), installer.installed)
        assertEquals(UpdateDownload.Ready(apk.size), vm.state.value.download)
    }

    @Test
    fun `the download speed is the bytes of the last seconds`() = runTest(main.testDispatcher) {
        downloadable()
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(UpdateNoticeEvent.Open)
        advanceUntilIdle()

        clock = 0
        installer.steps.send(UpdateDownloadProgress.Progress(0, apk.size))
        advanceUntilIdle()
        assertEquals(0L, (vm.state.value.download as UpdateDownload.Running).bytesPerSecond)

        clock = 1_000
        installer.steps.send(UpdateDownloadProgress.Progress(2_000_000, apk.size))
        advanceUntilIdle()
        assertEquals(2_000_000L, (vm.state.value.download as UpdateDownload.Running).bytesPerSecond)

        // Samples older than the window are dropped: the last second alone counts.
        clock = 3_000
        installer.steps.send(UpdateDownloadProgress.Progress(4_000_000, apk.size))
        advanceUntilIdle()
        assertEquals(1_000_000L, (vm.state.value.download as UpdateDownload.Running).bytesPerSecond)
    }

    @Test
    fun `the install settings open and cancel stops the download`() = runTest(main.testDispatcher) {
        downloadable()
        installer.allowed = false
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(UpdateNoticeEvent.Open)

        vm.onEvent(UpdateNoticeEvent.OpenInstallSettings)
        assertEquals(1, installer.openedSettings)

        installer.allowed = true
        vm.onEvent(UpdateNoticeEvent.RetryDownload)
        advanceUntilIdle()
        assertTrue(vm.state.value.download is UpdateDownload.Running)

        vm.onEvent(UpdateNoticeEvent.CancelDownload)
        advanceUntilIdle()
        assertNull(vm.state.value.download)
        assertEquals(1, installer.cancelled)
        assertTrue(vm.state.value.sheetVisible)
    }

    @Test
    fun `a failed download can be retried`() = runTest(main.testDispatcher) {
        downloadable()
        installer.failure = IOException("offline")
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.Open)
        advanceUntilIdle()
        assertEquals(UpdateDownload.Failed, vm.state.value.download)

        installer.failure = null
        vm.onEvent(UpdateNoticeEvent.RetryDownload)
        advanceUntilIdle()
        assertTrue(vm.state.value.download is UpdateDownload.Running)
        assertEquals(2, installer.started.size)
    }

    @Test
    fun `a cancelled download is no failure`() = runTest(main.testDispatcher) {
        downloadable()
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(UpdateNoticeEvent.Open)
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.CancelDownload)
        advanceUntilIdle()
        assertNull(vm.state.value.download)
    }

    @Test
    fun `closing the sheet stops a running download and keeps a finished one`() = runTest(main.testDispatcher) {
        downloadable()
        val vm = vm()
        advanceUntilIdle()

        // Running: closed for now, the partial file goes away.
        vm.onEvent(UpdateNoticeEvent.Open)
        advanceUntilIdle()
        vm.onEvent(UpdateNoticeEvent.Later)
        advanceUntilIdle()
        assertNull(vm.state.value.download)
        assertEquals(1, installer.cancelled)

        // Done: reopening the sheet still offers Install.
        vm.onEvent(UpdateNoticeEvent.ShowSheet)
        vm.onEvent(UpdateNoticeEvent.Open)
        advanceUntilIdle()
        installer.steps.send(UpdateDownloadProgress.Done)
        advanceUntilIdle()
        vm.onEvent(UpdateNoticeEvent.Later)
        advanceUntilIdle()
        assertEquals(UpdateDownload.Ready(apk.size), vm.state.value.download)

        // The install permission asked for does not outlive the sheet on its own.
        installer.allowed = false
        vm.onEvent(UpdateNoticeEvent.ShowSheet)
        vm.onEvent(UpdateNoticeEvent.RetryDownload)
        assertEquals(UpdateDownload.NeedsPermission, vm.state.value.download)
        vm.onEvent(UpdateNoticeEvent.Later)
        assertNull(vm.state.value.download)
    }

    @Test
    fun `opening the release page stops the download and opens the browser`() = runTest(main.testDispatcher) {
        val release = downloadable()
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(UpdateNoticeEvent.Open)
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.OpenReleasePage)
        advanceUntilIdle()
        assertEquals(UpdateNoticeEffect.OpenUrl(release.url), vm.effect.first())
        assertNull(vm.state.value.download)
        assertFalse(vm.state.value.sheetVisible)
        assertEquals(1, installer.cancelled)
    }

    @Test
    fun `skipping the version stops the download`() = runTest(main.testDispatcher) {
        downloadable()
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(UpdateNoticeEvent.Open)
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.Dismiss)
        advanceUntilIdle()
        assertNull(vm.state.value.download)
        assertNull(vm.state.value.release)
        assertEquals(1, installer.cancelled)
    }

    @Test
    fun `a newer release announced again resets the download`() = runTest(main.testDispatcher) {
        downloadable()
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(UpdateNoticeEvent.Open)
        advanceUntilIdle()
        assertTrue(vm.state.value.download is UpdateDownload.Running)

        // The same release announced again keeps it.
        style(UpdateNoticeStyle.Banner)
        advanceUntilIdle()
        assertTrue(vm.state.value.download is UpdateDownload.Running)

        // A newer one does not.
        val newer = release.copy(version = "1.1.0", apk = null)
        updates.update = AppUpdate(newer, listOf(newer))
        style(UpdateNoticeStyle.Window)
        advanceUntilIdle()
        assertEquals(newer, vm.state.value.release)
        assertNull(vm.state.value.download)
        assertEquals(1, installer.cancelled)
    }

    @Test
    fun `an APK kept by an earlier app run is offered again`() = runTest(main.testDispatcher) {
        installer.kept = DownloadedUpdate("1.0.0", apk.size)
        val vm = vm()
        advanceUntilIdle()

        assertEquals(DownloadedUpdate("1.0.0", apk.size), vm.state.value.downloaded)
        // The sheet's release is downloaded already: it offers Install.
        assertEquals(UpdateDownload.Ready(apk.size), vm.state.value.download)
        assertEquals(0, installer.deleted)
        assertEquals(emptyList<AppRelease>(), installer.started)
    }

    @Test
    fun `a kept APK of the installed or an older version is deleted`() = runTest(main.testDispatcher) {
        installer.kept = DownloadedUpdate("0.9.0", apk.size)
        val installed = vm(automatic = false)
        advanceUntilIdle()
        assertNull(installed.state.value.downloaded)
        assertEquals(1, installer.deleted)

        installer.kept = DownloadedUpdate("0.8.0", apk.size)
        val older = vm(automatic = false)
        advanceUntilIdle()
        assertNull(older.state.value.downloaded)
        assertEquals(2, installer.deleted)
    }

    @Test
    fun `a finished download is kept for the next app run`() = runTest(main.testDispatcher) {
        downloadable()
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(UpdateNoticeEvent.Open)
        advanceUntilIdle()

        installer.steps.send(UpdateDownloadProgress.Done)
        advanceUntilIdle()
        assertEquals(DownloadedUpdate("1.0.0", apk.size), vm.state.value.downloaded)
        assertEquals(UpdateDownload.Ready(apk.size), vm.state.value.download)
    }

    @Test
    fun `later keeps the kept APK`() = runTest(main.testDispatcher) {
        installer.kept = DownloadedUpdate("1.0.0", apk.size)
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.Later)
        advanceUntilIdle()
        assertEquals(DownloadedUpdate("1.0.0", apk.size), vm.state.value.downloaded)
        assertEquals(UpdateDownload.Ready(apk.size), vm.state.value.download)
        assertEquals(0, installer.deleted)
    }

    @Test
    fun `install works from settings where no release is shown`() = runTest(main.testDispatcher) {
        installer.kept = DownloadedUpdate("1.0.0", apk.size)
        val vm = UpdateNoticeViewModel(
            FakeUpdates(null),
            settings,
            AppInfo("0.9.0", "2.0.27", UpdateTarget.Android),
            installer,
            session,
            automatic = false,
        )
        advanceUntilIdle()
        assertNull(vm.state.value.release)
        assertEquals(DownloadedUpdate("1.0.0", apk.size), vm.state.value.downloaded)

        vm.onEvent(UpdateNoticeEvent.Install)
        assertEquals(listOf("1.0.0"), installer.installed)
    }

    @Test
    fun `skipping the version deletes its kept APK`() = runTest(main.testDispatcher) {
        installer.kept = DownloadedUpdate("1.0.0", apk.size)
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(UpdateNoticeEvent.Dismiss)
        advanceUntilIdle()
        assertNull(vm.state.value.downloaded)
        assertEquals(1, installer.deleted)
        assertNull(installer.downloaded())
    }

    @Test
    fun `skipping a newer version keeps the kept APK of the one before`() = runTest(main.testDispatcher) {
        installer.kept = DownloadedUpdate("1.0.0", apk.size)
        val vm = vm()
        advanceUntilIdle()

        val newer = release.copy(version = "1.1.0", apk = null)
        updates.update = AppUpdate(newer, listOf(newer))
        style(UpdateNoticeStyle.Banner)
        advanceUntilIdle()
        assertEquals(newer, vm.state.value.release)
        // The kept APK is not the announced one: the sheet offers no download.
        assertNull(vm.state.value.download)

        vm.onEvent(UpdateNoticeEvent.Dismiss)
        advanceUntilIdle()
        assertEquals(DownloadedUpdate("1.0.0", apk.size), vm.state.value.downloaded)
        assertEquals(0, installer.deleted)
    }

    private companion object {
        const val DOWNLOAD = "https://github.com/beppe2880/opencode-mobile/releases/download/"
        const val PLAY = "https://play.google.com/store/apps/details?id=io.github.beppe2880.opencodemobile"
    }
}

/** An [UpdateInstaller] whose steps the test sends, one by one. */
private class FakeInstaller(var allowed: Boolean = true) : UpdateInstaller {
    override val supported = true

    var openedSettings = 0
    var cancelled = 0
    var deleted = 0

    /** The releases [download] was asked for. */
    val started = mutableListOf<AppRelease>()
    val installed = mutableListOf<String>()

    /** The APK the installer keeps on disk, as left by an earlier app run. */
    var kept: DownloadedUpdate? = null

    /** When set, [download] fails at once. */
    var failure: Exception? = null

    /** What [download] emits, in the order the test sends it; closing it ends the flow. */
    val steps = Channel<UpdateDownloadProgress>(Channel.UNLIMITED)

    override fun canInstall(): Boolean = allowed

    override fun openInstallSettings() {
        openedSettings++
    }

    override fun install(version: String) {
        installed += version
    }

    override fun downloaded(): DownloadedUpdate? = kept

    override fun deleteDownloaded() {
        kept = null
        deleted++
    }

    override fun download(release: AppRelease): Flow<UpdateDownloadProgress> = flow {
        started += release
        failure?.let { throw it }
        try {
            for (step in steps) emit(step)
        } catch (e: CancellationException) {
            cancelled++
            throw e
        }
    }
}

private class FakeUpdates(var update: AppUpdate?) : UpdateRepository {
    val checkedWith = mutableListOf<String>()
    val checkedNowWith = mutableListOf<String>()
    val dismissed = mutableListOf<AppRelease>()

    /** What [checkNow] answers; by default [update], skipped or not. */
    var now: Result<AppUpdate?>? = null

    /** When set, [checkNow] waits for it. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun availableUpdate(installedVersion: String): AppUpdate? {
        checkedWith += installedVersion
        return update?.takeIf { it.latest !in dismissed }
    }

    override suspend fun checkNow(installedVersion: String): Result<AppUpdate?> {
        checkedNowWith += installedVersion
        gate?.await()
        return now ?: Result.success(update)
    }

    override suspend fun dismiss(release: AppRelease) {
        dismissed += release
    }
}
