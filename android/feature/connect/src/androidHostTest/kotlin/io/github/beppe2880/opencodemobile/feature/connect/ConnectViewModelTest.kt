package io.github.beppe2880.opencodemobile.feature.connect

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.CloudflareAccess
import io.github.beppe2880.opencodemobile.core.domain.ConnectTarget
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.LocalRuntime
import io.github.beppe2880.opencodemobile.core.domain.LocalRuntimeState
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PairingProblem
import io.github.beppe2880.opencodemobile.core.domain.RuntimeInstaller
import io.github.beppe2880.opencodemobile.core.domain.ServerDiscovery
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.domain.ThisDeviceServer
import io.github.beppe2880.opencodemobile.core.domain.UpdateDownloadProgress
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.feature.connect.resources.Res
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_access_incomplete
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_code_required
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_loopback
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_no_reachable_url
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_pairing_damaged
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_pairing_no_address
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_url_required
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ConnectViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val repo = FakeServerRepository()
    private val discovery = FakeDiscovery()
    private val settings = FakeSettings(AppSettings(betaFeatures = true))

    @Test
    fun `servers found on the network are listed except saved ones`() = runTest(main.testDispatcher) {
        discovery.found = listOf("http://192.168.1.42:4096", "http://localhost:4096", "http://192.168.1.42:4096")
        val vm = ConnectViewModel(repo, discovery)
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals(false, state.discovering)
        assertEquals(listOf("http://192.168.1.42:4096", "http://localhost:4096"), state.discovered)
        assertEquals(listOf("http://192.168.1.42:4096"), state.newDiscovered)
    }

    @Test
    fun `discovery failures are ignored`() = runTest(main.testDispatcher) {
        discovery.error = SecurityException("no permission")
        val vm = ConnectViewModel(repo, discovery)
        advanceUntilIdle()

        assertEquals(false, vm.state.value.discovering)
        assertTrue(vm.state.value.discovered.isEmpty())
    }

    @Test
    fun `choosing a found server fills the URL and asks for the pairing code`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.MethodChanged(AuthMethod.Password))
        vm.onEvent(ConnectEvent.UseDiscovered("http://192.168.1.42:4096"))
        advanceUntilIdle()

        assertEquals("http://192.168.1.42:4096", vm.state.value.url)
        assertEquals(AuthMethod.PairingCode, vm.state.value.method)
        assertEquals(ConnectEffect.FocusSecret, vm.effect.first())
    }

    @Test
    fun `signing in again fills the saved address with an empty secret and hides other servers`() = runTest(main.testDispatcher) {
        discovery.found = listOf("http://192.168.1.42:4096")
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.SignInAgain("s1"))
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals("http://localhost:4096", state.url)
        assertEquals("", state.secret)
        assertEquals(AuthMethod.PairingCode, state.method)
        assertEquals("s1", state.signingInTo?.id)
        assertTrue(state.discovered.isEmpty())
        assertEquals(ConnectEffect.FocusSecret, vm.effect.first())
    }

    @Test
    fun `signing in again during a fallback fills the address the user chose`() = runTest(main.testDispatcher) {
        repo.servers.value = repo.servers.value.map { it.copy(chosenUrl = "https://code.example.com") }
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.SignInAgain("s1"))
        advanceUntilIdle()

        assertEquals("https://code.example.com", vm.state.value.url)
    }

    @Test
    fun `signing in again pairs through the saved address`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.SignInAgain("s1"))
        advanceUntilIdle()
        vm.onEvent(ConnectEvent.SecretChanged("NEW123"))
        vm.onEvent(ConnectEvent.Submit)
        advanceUntilIdle()

        assertEquals("http://localhost:4096" to "NEW123", repo.paired.single())
    }

    @Test
    fun `asking again for the same server keeps what was typed`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.SignInAgain("s1"))
        advanceUntilIdle()
        vm.onEvent(ConnectEvent.SecretChanged("NEW"))
        vm.onEvent(ConnectEvent.SignInAgain("s1"))
        advanceUntilIdle()

        assertEquals("NEW", vm.state.value.secret)
    }

    @Test
    fun `signing in again to an unknown server changes nothing`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.SignInAgain("gone"))
        advanceUntilIdle()

        assertNull(vm.state.value.signingInTo)
        assertEquals("", vm.state.value.url)
    }

    @Test
    fun `scanned pairing link fills fields and pairs`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.OpenScanner)
        vm.onEvent(ConnectEvent.QrScanned("http://192.168.1.5:4096/auth/connect/ABC123"))
        advanceUntilIdle()

        assertEquals("http://192.168.1.5:4096" to "ABC123", repo.paired.single())
        assertEquals(false, vm.state.value.scannerOpen)
        assertEquals(ConnectEffect.Connected, vm.effect.first())
    }

    @Test
    fun `QR code with several addresses pairs once through the first reachable one`() = runTest(main.testDispatcher) {
        repo.probeByUrl = mapOf(
            "http://172.17.0.1:4096" to null, // never answers
            "http://192.168.1.5:4096" to Result.failure(OpenCodeError.Unauthorized()),
            "http://10.0.0.9:4096" to Result.success(ServerInfo("2.0.27", emptyList())),
        )
        repo.qrTarget = ConnectTarget.Pairing(
            "http://172.17.0.1:4096",
            "ABC123",
            listOf("http://192.168.1.5:4096", "http://10.0.0.9:4096"),
        )
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.QrScanned("qr"))
        advanceUntilIdle()

        assertEquals("http://192.168.1.5:4096" to "ABC123", repo.paired.single())
        assertEquals(ConnectEffect.Connected, vm.effect.first())
    }

    @Test
    fun `QR code with no reachable address reports it without spending the code`() = runTest(main.testDispatcher) {
        repo.probeByUrl = mapOf(
            "http://172.17.0.1:4096" to null,
            "http://192.168.1.5:4096" to Result.failure(OpenCodeError.Unreachable("refused")),
        )
        repo.qrTarget = ConnectTarget.Pairing("http://172.17.0.1:4096", "ABC123", listOf("http://192.168.1.5:4096"))
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.QrScanned("qr"))
        advanceUntilIdle()

        assertTrue(repo.paired.isEmpty())
        assertEquals(UiText.Resource(Res.string.connect_error_no_reachable_url), vm.state.value.submitError)
        assertEquals(false, vm.state.value.submitting)
    }

    @Test
    fun `scanned link over public HTTP waits for the user`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.QrScanned("http://203.0.113.10:4096/auth/connect/ABC123"))
        advanceUntilIdle()

        assertTrue(repo.paired.isEmpty())
        assertEquals("http://203.0.113.10:4096", vm.state.value.url)
        assertEquals("ABC123", vm.state.value.secret)
    }

    @Test
    fun `pasted link over public HTTP waits for the user`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.LinkPasted("http://203.0.113.10:4096/auth/connect/ABC123"))
        advanceUntilIdle()

        assertTrue(repo.paired.isEmpty())
        assertEquals("http://203.0.113.10:4096", vm.state.value.url)
        assertEquals("ABC123", vm.state.value.secret)
    }

    @Test
    fun `QR code reachable only over public HTTP waits for the user`() = runTest(main.testDispatcher) {
        repo.probeByUrl = mapOf(
            "http://192.168.1.5:4096" to Result.failure(OpenCodeError.Unreachable("refused")),
            "http://203.0.113.10:4096" to Result.success(ServerInfo("2.0.27", emptyList())),
        )
        repo.qrTarget = ConnectTarget.Pairing("http://192.168.1.5:4096", "ABC123", listOf("http://203.0.113.10:4096"))
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.QrScanned("qr"))
        advanceUntilIdle()

        assertTrue(repo.paired.isEmpty())
        assertEquals("http://203.0.113.10:4096", vm.state.value.url)
        assertEquals("ABC123", vm.state.value.secret)
        assertEquals(false, vm.state.value.submitting)
    }

    @Test
    fun `the user can still connect over public HTTP`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.QrScanned("http://203.0.113.10:4096/auth/connect/ABC123"))
        advanceUntilIdle()
        assertTrue(repo.paired.isEmpty())

        vm.onEvent(ConnectEvent.Submit)
        advanceUntilIdle()

        assertEquals("http://203.0.113.10:4096" to "ABC123", repo.paired.single())
        assertEquals(ConnectEffect.Connected, vm.effect.first())
    }

    @Test
    fun `invalid pasted text shows a message and keeps the form`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.LinkPasted("not a url at all"))
        advanceUntilIdle()

        assertTrue(vm.effect.first() is ConnectEffect.ShowMessage)
        assertTrue(repo.paired.isEmpty())
    }

    @Test
    fun `a pairing code that cannot be used says why`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        repo.qrTarget = ConnectTarget.Unusable(PairingProblem.Damaged)
        vm.onEvent(ConnectEvent.LinkPasted("qr"))
        assertEquals(ConnectEffect.ShowMessage(UiText.Resource(Res.string.connect_error_pairing_damaged)), vm.effect.first())

        repo.qrTarget = ConnectTarget.Unusable(PairingProblem.NoAddress)
        vm.onEvent(ConnectEvent.QrScanned("qr"))
        assertEquals(ConnectEffect.ShowMessage(UiText.Resource(Res.string.connect_error_pairing_no_address)), vm.effect.first())

        vm.onEvent(ConnectEvent.UrlChanged("qr"))
        vm.onEvent(ConnectEvent.Submit)
        advanceUntilIdle()
        assertEquals(UiText.Resource(Res.string.connect_error_pairing_no_address), vm.state.value.urlError)
        assertTrue(repo.paired.isEmpty())
    }

    @Test
    fun `an unreachable loopback address explains that it is the computer's own`() = runTest(main.testDispatcher) {
        val unreachable = Result.failure<ServerInfo>(OpenCodeError.Unreachable("refused"))
        repo.probeByUrl = mapOf("http://127.0.0.1:4096" to unreachable, "http://[::1]:4096" to unreachable)
        repo.qrTarget = ConnectTarget.Pairing("http://127.0.0.1:4096", "ABC123", listOf("http://[::1]:4096"))
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.QrScanned("qr"))
        advanceUntilIdle()
        assertEquals(UiText.Resource(Res.string.connect_error_loopback), vm.state.value.submitError)

        repo.addResult = Result.failure(OpenCodeError.Unreachable("refused"))
        vm.onEvent(ConnectEvent.UrlChanged("http://localhost:4096"))
        vm.onEvent(ConnectEvent.MethodChanged(AuthMethod.Password))
        vm.onEvent(ConnectEvent.SecretChanged("pw"))
        vm.onEvent(ConnectEvent.Submit)
        advanceUntilIdle()
        assertEquals(UiText.Resource(Res.string.connect_error_loopback), vm.state.value.submitError)
        assertTrue(repo.paired.isEmpty())
    }

    @Test
    fun `submit validates required fields`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.Submit)
        advanceUntilIdle()

        assertEquals(UiText.Resource(Res.string.connect_error_url_required), vm.state.value.urlError)
        assertEquals(UiText.Resource(Res.string.connect_error_code_required), vm.state.value.secretError)
    }

    @Test
    fun `unauthorized password is reported on the secret field`() = runTest(main.testDispatcher) {
        repo.addResult = Result.failure(OpenCodeError.Unauthorized())
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.UrlChanged("localhost:4096"))
        vm.onEvent(ConnectEvent.MethodChanged(AuthMethod.Password))
        vm.onEvent(ConnectEvent.SecretChanged("wrong"))
        vm.onEvent(ConnectEvent.Submit)
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals("http://localhost:4096", state.url)
        assertNotNull(state.secretError)
        assertNull(state.submitError)
        assertEquals(false, state.submitting)
    }

    @Test
    fun `probe without password treats 401 as reachable pairing server`() = runTest(main.testDispatcher) {
        repo.probeResult = Result.failure(OpenCodeError.Unauthorized())
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.UrlChanged("http://localhost:4096"))
        vm.onEvent(ConnectEvent.TestConnection)
        advanceUntilIdle()

        assertEquals(ProbeResult.NeedsPairing, vm.state.value.probe)
    }

    @Test
    fun `probe reports server version`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.UrlChanged("http://localhost:4096"))
        vm.onEvent(ConnectEvent.MethodChanged(AuthMethod.Password))
        vm.onEvent(ConnectEvent.SecretChanged("pw"))
        vm.onEvent(ConnectEvent.TestConnection)
        advanceUntilIdle()

        assertEquals(ProbeResult.Reachable("2.0.27"), vm.state.value.probe)
    }

    @Test
    fun `selecting a saved server activates it`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.SelectServer("s1"))
        advanceUntilIdle()

        assertEquals("s1", repo.activated.single())
        assertEquals(ConnectEffect.Connected, vm.effect.first())
    }

    @Test
    fun `a password keeps its leading and trailing spaces`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        advanceUntilIdle()

        vm.onEvent(ConnectEvent.MethodChanged(AuthMethod.Password))
        vm.onEvent(ConnectEvent.SecretChanged("  s3cret "))

        assertEquals("  s3cret ", vm.state.value.secret)
    }

    @Test
    fun `a pasted password loses only its line breaks`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        advanceUntilIdle()

        vm.onEvent(ConnectEvent.MethodChanged(AuthMethod.Password))
        vm.onEvent(ConnectEvent.SecretChanged("  s3cret \r\n"))

        assertEquals("  s3cret ", vm.state.value.secret)
    }

    @Test
    fun `password is submitted exactly as typed`() = runTest(main.testDispatcher) {
        val password = "  correct secret\t"
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.UrlChanged("localhost:4096"))
        vm.onEvent(ConnectEvent.MethodChanged(AuthMethod.Password))
        vm.onEvent(ConnectEvent.SecretChanged(password))
        assertEquals(password, vm.state.value.secret)
        vm.onEvent(ConnectEvent.Submit)
        advanceUntilIdle()

        assertEquals(password, repo.addedPasswords.single())
        assertEquals(ConnectEffect.Connected, vm.effect.first())
    }

    @Test
    fun `connection probe preserves password whitespace`() = runTest(main.testDispatcher) {
        val password = "  "
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.UrlChanged("localhost:4096"))
        vm.onEvent(ConnectEvent.MethodChanged(AuthMethod.Password))
        vm.onEvent(ConnectEvent.SecretChanged(password))
        vm.onEvent(ConnectEvent.TestConnection)
        advanceUntilIdle()

        assertEquals(password, repo.probedPasswords.single())
        assertEquals(ProbeResult.Reachable("2.0.27"), vm.state.value.probe)
    }

    @Test
    fun `pairing code is still trimmed`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.UrlChanged("localhost:4096"))
        vm.onEvent(ConnectEvent.SecretChanged("  ABC123\n"))
        vm.onEvent(ConnectEvent.Submit)
        advanceUntilIdle()

        assertEquals("http://localhost:4096" to "ABC123", repo.paired.single())
    }

    @Test
    fun `builds without a companion show no This device entry`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        advanceUntilIdle()

        assertNull(vm.state.value.thisDevice)
    }

    @Test
    fun `without the beta features the companion is neither shown nor asked`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings()
        val runtime = FakeRuntime(status = LocalRuntimeState.Running(5000, "temp"))
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(runtime, repo, settings, betaAvailable = true))
        advanceUntilIdle()

        assertNull(vm.state.value.thisDevice)
        assertEquals(0, runtime.statuses)

        settings.settings.value = AppSettings(betaFeatures = true)
        advanceUntilIdle()
        assertEquals(ThisDeviceStatus.Running, vm.state.value.thisDevice?.status)

        settings.settings.value = AppSettings()
        advanceUntilIdle()
        assertNull(vm.state.value.thisDevice)
    }

    @Test
    fun `the companion is downloaded once allowed, installed, and its file dropped after`() = runTest(main.testDispatcher) {
        val runtime = FakeRuntime(status = LocalRuntimeState.Missing)
        val installer = FakeRuntimeInstaller(allowed = false)
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(runtime, repo, settings, betaAvailable = true), installer)
        advanceUntilIdle()

        vm.onEvent(ConnectEvent.DownloadThisDevice)
        advanceUntilIdle()
        assertEquals(ThisDeviceDownload.NeedsPermission, vm.state.value.thisDevice?.download)

        installer.allowed = true
        vm.onEvent(ConnectEvent.Resumed)
        advanceUntilIdle()
        assertEquals(ThisDeviceDownload.Ready, vm.state.value.thisDevice?.download)
        assertEquals(1, installer.installs)
        assertEquals(0, installer.deletes)

        runtime.status = LocalRuntimeState.Stopped
        vm.onEvent(ConnectEvent.Resumed)
        advanceUntilIdle()
        assertEquals(ThisDeviceStatus.Stopped, vm.state.value.thisDevice?.status)
        assertNull(vm.state.value.thisDevice?.download)
        assertEquals(1, installer.deletes)
    }

    @Test
    fun `a failed download of the companion is not installed and can be tried again`() = runTest(main.testDispatcher) {
        val installer = FakeRuntimeInstaller(failure = IllegalStateException("offline"))
        val server = ThisDeviceServer(FakeRuntime(status = LocalRuntimeState.Missing), repo, settings, betaAvailable = true)
        val vm = ConnectViewModel(repo, discovery, server, installer)
        advanceUntilIdle()

        vm.onEvent(ConnectEvent.DownloadThisDevice)
        advanceUntilIdle()
        assertEquals(ThisDeviceDownload.Failed, vm.state.value.thisDevice?.download)
        assertEquals(0, installer.installs)

        installer.failure = null
        vm.onEvent(ConnectEvent.DownloadThisDevice)
        advanceUntilIdle()
        assertEquals(ThisDeviceDownload.Ready, vm.state.value.thisDevice?.download)
    }

    @Test
    fun `the offer turns on the beta and leaves room for This device`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings()
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(FakeRuntime(status = LocalRuntimeState.Missing), repo, settings, betaAvailable = true))
        advanceUntilIdle()
        assertTrue(vm.state.value.thisDeviceOffered)

        vm.onEvent(ConnectEvent.EnableThisDevice)
        advanceUntilIdle()

        assertTrue(settings.settings.value.betaFeatures)
        assertEquals(false, vm.state.value.thisDeviceOffered)
        assertEquals(ThisDeviceStatus.Missing, vm.state.value.thisDevice?.status)
    }

    @Test
    fun `builds without beta features offer nothing`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings()
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(FakeRuntime(status = LocalRuntimeState.Missing), repo, settings, betaAvailable = false))
        advanceUntilIdle()

        assertEquals(false, vm.state.value.thisDeviceOffered)
    }

    @Test
    fun `a saved server on this device still opens and reconnects without the beta features`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings()
        repo.servers.value += repo.servers.value.first().copy(id = ThisDevice.SERVER_ID, secret = "")
        val runtime = FakeRuntime(status = LocalRuntimeState.Running(5001, "fresh"))
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(runtime, repo, settings, betaAvailable = true))
        // As ConnectRoute does, before anything was collected.
        vm.onEvent(ConnectEvent.SignInAgain(ThisDevice.SERVER_ID))
        advanceUntilIdle()

        assertTrue(vm.state.value.thisDeviceFocus)
        assertNull(vm.state.value.signingInTo)
        assertEquals(ThisDeviceStatus.Running, vm.state.value.thisDevice?.status)

        vm.onEvent(ConnectEvent.SelectServer(ThisDevice.SERVER_ID))
        advanceUntilIdle()
        assertEquals(Triple(5001, "fresh", null), repo.thisDeviceConnections.last())
    }

    @Test
    fun `a missing companion is reported and nothing connects`() = runTest(main.testDispatcher) {
        val runtime = FakeRuntime(status = LocalRuntimeState.Missing)
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(runtime, repo, settings, betaAvailable = true))
        advanceUntilIdle()

        assertEquals(ThisDeviceStatus.Missing, vm.state.value.thisDevice?.status)
        assertEquals(false, vm.state.value.thisDevice?.busy)
        assertTrue(repo.thisDeviceConnections.isEmpty())
    }

    @Test
    fun `starting the server connects to it with the reported port and password`() = runTest(main.testDispatcher) {
        val runtime = FakeRuntime(status = LocalRuntimeState.Stopped, started = LocalRuntimeState.Running(41_873, "temp"))
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(runtime, repo, settings, betaAvailable = true))
        advanceUntilIdle()

        vm.onEvent(ConnectEvent.StartThisDevice("This device"))
        advanceUntilIdle()

        assertEquals(1, runtime.starts)
        assertEquals(listOf(Triple(41_873, "temp", "This device")), repo.thisDeviceConnections)
        assertEquals(ThisDeviceStatus.Running, vm.state.value.thisDevice?.status)
        assertEquals(41_873, vm.state.value.thisDevice?.port)
        assertEquals(ConnectEffect.Connected, vm.effect.first())
    }

    @Test
    fun `a server still starting is never shown as running`() = runTest(main.testDispatcher) {
        val runtime = FakeRuntime(status = LocalRuntimeState.Stopped, started = LocalRuntimeState.Starting)
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(runtime, repo, settings, betaAvailable = true))
        advanceUntilIdle()

        vm.onEvent(ConnectEvent.StartThisDevice("This device"))
        advanceUntilIdle()

        assertEquals(ThisDeviceStatus.Starting, vm.state.value.thisDevice?.status)
        assertNull(vm.state.value.thisDevice?.port)
        assertTrue(repo.thisDeviceConnections.isEmpty())
    }

    @Test
    fun `a failed start is reported`() = runTest(main.testDispatcher) {
        val runtime = FakeRuntime(status = LocalRuntimeState.Stopped, started = LocalRuntimeState.Failed)
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(runtime, repo, settings, betaAvailable = true))
        advanceUntilIdle()

        vm.onEvent(ConnectEvent.StartThisDevice("This device"))
        advanceUntilIdle()

        assertEquals(ThisDeviceStatus.Failed, vm.state.value.thisDevice?.status)
        assertTrue(repo.thisDeviceConnections.isEmpty())
    }

    @Test
    fun `a server that rejects the reported password shows the error`() = runTest(main.testDispatcher) {
        repo.thisDeviceResult = Result.failure(OpenCodeError.Unauthorized())
        val runtime = FakeRuntime(status = LocalRuntimeState.Running(5000, "temp"))
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(runtime, repo, settings, betaAvailable = true))
        advanceUntilIdle()

        vm.onEvent(ConnectEvent.ConnectThisDevice("This device"))
        advanceUntilIdle()

        assertNotNull(vm.state.value.thisDevice?.error)
        assertEquals(false, vm.state.value.thisDevice?.busy)
    }

    @Test
    fun `stopping the server forgets its password`() = runTest(main.testDispatcher) {
        val runtime = FakeRuntime(status = LocalRuntimeState.Running(5000, "temp"), stopped = LocalRuntimeState.Stopped)
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(runtime, repo, settings, betaAvailable = true))
        advanceUntilIdle()

        vm.onEvent(ConnectEvent.StopThisDevice)
        advanceUntilIdle()

        assertEquals(1, runtime.stops)
        assertEquals(1, repo.forgotten)
        assertEquals(ThisDeviceStatus.Stopped, vm.state.value.thisDevice?.status)
    }

    @Test
    fun `choosing the saved server on this device asks the companion for its password`() = runTest(main.testDispatcher) {
        val runtime = FakeRuntime(status = LocalRuntimeState.Running(5001, "fresh"))
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(runtime, repo, settings, betaAvailable = true))
        advanceUntilIdle()

        vm.onEvent(ConnectEvent.SelectServer(ThisDevice.SERVER_ID))
        advanceUntilIdle()

        assertTrue(repo.activated.isEmpty())
        assertEquals(listOf(Triple(5001, "fresh", null)), repo.thisDeviceConnections)
    }

    @Test
    fun `signing in again to the server on this device shows its entry instead of the form`() = runTest(main.testDispatcher) {
        val runtime = FakeRuntime(status = LocalRuntimeState.Stopped)
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(runtime, repo, settings, betaAvailable = true))
        advanceUntilIdle()

        vm.onEvent(ConnectEvent.SignInAgain(ThisDevice.SERVER_ID))
        advanceUntilIdle()

        assertNull(vm.state.value.signingInTo)
        assertEquals("", vm.state.value.url)
        assertEquals(2, runtime.statuses)
        assertTrue(vm.state.value.thisDeviceFocus)
    }

    @Test
    fun `the This device view leads to every other way to connect`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery, ThisDeviceServer(FakeRuntime(status = LocalRuntimeState.Stopped), repo, settings, betaAvailable = true))
        vm.onEvent(ConnectEvent.SignInAgain(ThisDevice.SERVER_ID))
        advanceUntilIdle()

        vm.onEvent(ConnectEvent.ShowAllWays)

        assertEquals(false, vm.state.value.thisDeviceFocus)
    }

    @Test
    fun `without a companion the server on this device never gets a This device view`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.SignInAgain(ThisDevice.SERVER_ID))
        advanceUntilIdle()

        assertEquals(false, vm.state.value.thisDeviceFocus)
    }

    @Test
    fun `the service token is sent with the password and cleared after connecting`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.UrlChanged("https://oc.example.com"))
        vm.onEvent(ConnectEvent.MethodChanged(AuthMethod.Password))
        vm.onEvent(ConnectEvent.SecretChanged("pw"))
        vm.onEvent(ConnectEvent.ToggleAccess)
        vm.onEvent(ConnectEvent.AccessClientIdChanged(" id.access "))
        vm.onEvent(ConnectEvent.AccessClientSecretChanged("client-secret\n"))
        vm.onEvent(ConnectEvent.Submit)
        advanceUntilIdle()

        assertEquals(listOf(CloudflareAccess.headers("id.access", "client-secret")), repo.sentHeaders)
        assertEquals("", vm.state.value.accessClientSecret)
    }

    @Test
    fun `half a service token is refused before any request`() = runTest(main.testDispatcher) {
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.UrlChanged("https://oc.example.com"))
        vm.onEvent(ConnectEvent.MethodChanged(AuthMethod.Password))
        vm.onEvent(ConnectEvent.SecretChanged("pw"))
        vm.onEvent(ConnectEvent.AccessClientIdChanged("id.access"))
        vm.onEvent(ConnectEvent.Submit)
        advanceUntilIdle()

        assertTrue(repo.sentHeaders.isEmpty())
        assertEquals(UiText.Resource(Res.string.connect_access_incomplete), vm.state.value.accessError)
        assertTrue(vm.state.value.accessOpen)
    }

    @Test
    fun `an Access refusal opens the service token fields`() = runTest(main.testDispatcher) {
        repo.addResult = Result.failure(OpenCodeError.AccessBlocked())
        val vm = ConnectViewModel(repo, discovery)
        vm.onEvent(ConnectEvent.UrlChanged("https://oc.example.com"))
        vm.onEvent(ConnectEvent.MethodChanged(AuthMethod.Password))
        vm.onEvent(ConnectEvent.SecretChanged("pw"))
        vm.onEvent(ConnectEvent.Submit)
        advanceUntilIdle()

        assertTrue(vm.state.value.accessOpen)
        assertNotNull(vm.state.value.submitError)
        assertNull(vm.state.value.secretError)
    }
}

private class FakeRuntime(
    var status: LocalRuntimeState,
    var started: LocalRuntimeState = LocalRuntimeState.Failed,
    var stopped: LocalRuntimeState = LocalRuntimeState.Stopped,
) : LocalRuntime {
    var starts = 0
    var stops = 0
    var statuses = 0
    override val supported: Boolean = true
    override suspend fun status(): LocalRuntimeState {
        statuses++
        return status
    }
    override suspend fun start(): LocalRuntimeState {
        starts++
        return started
    }
    override suspend fun stop(): LocalRuntimeState {
        stops++
        return stopped
    }
}

private class FakeRuntimeInstaller(var allowed: Boolean = true, var failure: Exception? = null) : RuntimeInstaller {
    var installs = 0
    var deletes = 0
    override fun canInstall(): Boolean = allowed
    override fun openInstallSettings() = Unit
    override fun download(): Flow<UpdateDownloadProgress> = flow {
        emit(UpdateDownloadProgress.Progress(1, 2))
        failure?.let { throw it }
        emit(UpdateDownloadProgress.Done)
    }
    override fun install() {
        installs++
    }
    override fun deleteDownloaded() {
        deletes++
    }
}

private class FakeSettings(initial: AppSettings) : SettingsRepository {
    override val settings = MutableStateFlow(initial)
    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        settings.value = transform(settings.value)
    }
}

private class FakeDiscovery : ServerDiscovery {
    var found: List<String> = emptyList()
    var error: Throwable? = null

    override fun discover(): Flow<String> = flow {
        error?.let { throw it }
        found.forEach { emit(it) }
    }
}

private class FakeServerRepository : ServerRepository {
    private val profile = ServerProfile("s1", "Desk", "http://localhost:4096", secret = "x", credential = CredentialKind.PairingToken, addedAt = 0)
    override val servers = MutableStateFlow(listOf(profile))
    override val activeServer: StateFlow<ServerProfile?> = MutableStateFlow(null)
    var probeResult: Result<ServerInfo> = Result.success(ServerInfo("2.0.27", emptyList()))
    var addResult: Result<ServerProfile> = Result.success(profile)
    val paired = mutableListOf<Pair<String, String>>()
    val activated = mutableListOf<String>()
    val addedPasswords = mutableListOf<String>()
    val probedPasswords = mutableListOf<String?>()

    /** Per-address probe results; a null value never answers (suspends past the timeout). */
    var probeByUrl: Map<String, Result<ServerInfo>?>? = null
    var qrTarget: ConnectTarget? = null
    val thisDeviceConnections = mutableListOf<Triple<Int, String, String?>>()
    var thisDeviceResult: Result<ServerProfile> = Result.success(profile.copy(id = ThisDevice.SERVER_ID))
    var forgotten = 0

    override suspend fun connectThisDevice(port: Int, password: String, name: String?, activate: Boolean): Result<ServerProfile> {
        if (thisDeviceResult.isSuccess) thisDeviceConnections += Triple(port, password, name)
        return thisDeviceResult
    }
    override suspend fun forgetThisDevice() {
        forgotten++
    }

    override suspend fun probe(baseUrl: String, password: String?): Result<ServerInfo> {
        probedPasswords += password
        val byUrl = probeByUrl ?: return probeResult
        return byUrl[baseUrl] ?: awaitCancellation()
    }
    override suspend fun pair(baseUrl: String, code: String, name: String?): Result<ServerProfile> {
        paired += baseUrl to code
        return Result.success(profile)
    }
    override suspend fun addWithPassword(baseUrl: String, password: String, name: String?): Result<ServerProfile> {
        addedPasswords += password
        return addResult
    }
    val sentHeaders = mutableListOf<Map<String, String>>()

    override suspend fun addWithPassword(baseUrl: String, password: String, name: String?, headers: Map<String, String>): Result<ServerProfile> {
        sentHeaders += headers
        return addWithPassword(baseUrl, password, name)
    }
    override suspend fun activate(serverId: String) {
        activated += serverId
    }
    override suspend fun rename(serverId: String, name: String) = Unit
    override suspend fun remove(serverId: String) = Unit

    /** The real parser is tested in core:network; this covers pairing links and bare hosts. */
    override fun parseConnectTarget(raw: String): ConnectTarget? {
        val text = raw.trim()
        if (text == "qr") return qrTarget
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null
        Regex("(https?://[^/]+)/auth/connect/(\\w+)").matchEntire(text)?.let {
            return ConnectTarget.Pairing(it.groupValues[1], it.groupValues[2])
        }
        return ConnectTarget.Url(if ("://" in text) text.trimEnd('/') else "http://${text.trimEnd('/')}")
    }
}
