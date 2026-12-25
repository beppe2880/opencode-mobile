package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Chats of the active server that show or hide the sources of their replies whatever the setting says. */
interface SourcesVisibilityRepository {
    /** By session: true shown, false hidden; a chat not here follows [AppSettings.replySources]. */
    val chats: StateFlow<Map<String, Boolean>>

    /** Null follows the setting again. */
    fun set(sessionId: String, visible: Boolean?)

    /** How often the choices after "Hide all" were left unused, on any server; see [SourcesOfferTime.Automatic]. */
    val ignoredOffers: StateFlow<Int>
    fun offerIgnored()
}

class InMemorySourcesVisibility : SourcesVisibilityRepository {
    override val chats = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override fun set(sessionId: String, visible: Boolean?) {
        chats.value = if (visible == null) chats.value - sessionId else chats.value + (sessionId to visible)
    }

    override val ignoredOffers = MutableStateFlow(0)
    override fun offerIgnored() {
        ignoredOffers.value++
    }
}
