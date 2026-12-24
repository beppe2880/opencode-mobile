package io.github.beppe2880.opencodemobile.feature.settings.whatsnew

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BetaFeatureCardsTest {
    private val beta = setOf("this-device", "runtime-engines", "github-clone")
    private val gitHub = AppInfo("0.27.0", "2.0.27", UpdateTarget.Android, thisDevice = true, betaAvailable = true)

    private fun ids(app: AppInfo, on: Boolean) = featureCardsFor(app.offered(AppSettings(betaFeatures = on))).map { it.id }.toSet()

    @Test
    fun cardsOfBetaFeaturesAppearOnlyOnceTheyAreOn() {
        assertTrue(ids(gitHub, on = false).none { it in beta })
        assertEquals(beta, ids(gitHub, on = true) - ids(gitHub, on = false))
    }

    @Test
    fun buildsThatOfferNoBetaOrHaveNoThisDeviceNeverShowThem() {
        assertTrue(ids(gitHub.copy(betaAvailable = false), on = true).none { it in beta })
        assertTrue(ids(gitHub.copy(thisDevice = false), on = true).none { it in beta })
    }
}
