package io.github.beppe2880.opencodemobile.core.data.server

import io.github.beppe2880.opencodemobile.core.domain.CloudflareAccess
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerProfilesCodecTest {

    @Test
    fun `round trips profiles`() {
        val profiles = listOf(
            ServerProfile("1", "Desk", "http://desk:4096", secret = "pw", credential = CredentialKind.Password, addedAt = 1),
            ServerProfile("2", "Lap", "https://lap", secret = "tok", credential = CredentialKind.PairingToken, addedAt = 2),
            ServerProfile(
                "3", "Cloud", "https://oc.example.com", secret = "tok", credential = CredentialKind.PairingToken, addedAt = 3,
                headers = CloudflareAccess.headers("id.access", "client-secret"), chosenUrl = "https://oc.example.com",
            ),
        )
        assertEquals(profiles, ServerProfilesCodec.decode(ServerProfilesCodec.encode(profiles)))
    }

    @Test
    fun `corrupt or missing data yields no profiles`() {
        assertEquals(emptyList<ServerProfile>(), ServerProfilesCodec.decode(null))
        assertEquals(emptyList<ServerProfile>(), ServerProfilesCodec.decode("{not json"))
        assertEquals(emptyList<ServerProfile>(), ServerProfilesCodec.decode("""{"id":"1"}"""))
    }

    @Test
    fun `entries with an unknown credential kind are dropped`() {
        val raw = """[{"id":"1","name":"n","baseUrl":"http://h:4096","username":"opencode","secret":"s","credential":"Biometric","addedAt":1}]"""
        assertEquals(emptyList<ServerProfile>(), ServerProfilesCodec.decode(raw))
    }

    @Test
    fun `profiles saved before route switching decode without addresses`() {
        val raw = """[{"id":"1","name":"n","baseUrl":"http://h:4096","username":"opencode","secret":"s","credential":"Password","addedAt":1}]"""
        val profile = ServerProfilesCodec.decode(raw).single()
        assertEquals(emptyList<String>(), profile.addresses)
        assertEquals(emptyMap<String, String>(), profile.networkRoutes)
        assertEquals(emptyMap<String, String>(), profile.headers)
        assertNull(profile.chosenUrl)
    }
}
