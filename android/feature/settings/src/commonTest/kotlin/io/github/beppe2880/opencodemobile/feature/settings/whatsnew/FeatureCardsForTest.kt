package io.github.beppe2880.opencodemobile.feature.settings.whatsnew

import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeatureCardsForTest {
    private fun ids(target: UpdateTarget) = featureCardsFor(AppInfo("0.27.0", "2.0.27", target)).map { it.id }

    @Test
    fun iosTextSizeIsAnnouncedOnlyOnIos() {
        assertTrue("ios-text-size" in ids(UpdateTarget.Ios))
        assertFalse("ios-text-size" in ids(UpdateTarget.Android))
    }
}
