package io.github.beppe2880.opencodemobile.core.ui.platform

import platform.UIKit.UIContentSizeCategoryAccessibilityExtraExtraExtraLarge
import platform.UIKit.UIContentSizeCategoryAccessibilityExtraExtraLarge
import platform.UIKit.UIContentSizeCategoryAccessibilityExtraLarge
import platform.UIKit.UIContentSizeCategoryAccessibilityLarge
import platform.UIKit.UIContentSizeCategoryAccessibilityMedium
import platform.UIKit.UIContentSizeCategoryExtraExtraExtraLarge
import platform.UIKit.UIContentSizeCategoryExtraExtraLarge
import platform.UIKit.UIContentSizeCategoryExtraLarge
import platform.UIKit.UIContentSizeCategoryExtraSmall
import platform.UIKit.UIContentSizeCategoryLarge
import platform.UIKit.UIContentSizeCategoryMedium
import platform.UIKit.UIContentSizeCategorySmall
import platform.UIKit.UIContentSizeCategoryUnspecified
import kotlin.test.Test
import kotlin.test.assertEquals

class SystemTextSizeTest {
    @Test
    fun everyLargerSizeGrowsTheText() {
        val scales = listOf(
            UIContentSizeCategoryExtraSmall,
            UIContentSizeCategorySmall,
            UIContentSizeCategoryMedium,
            UIContentSizeCategoryLarge,
            UIContentSizeCategoryExtraLarge,
            UIContentSizeCategoryExtraExtraLarge,
            UIContentSizeCategoryExtraExtraExtraLarge,
            UIContentSizeCategoryAccessibilityMedium,
            UIContentSizeCategoryAccessibilityLarge,
            UIContentSizeCategoryAccessibilityExtraLarge,
            UIContentSizeCategoryAccessibilityExtraExtraLarge,
            UIContentSizeCategoryAccessibilityExtraExtraExtraLarge,
        ).map(::fontScaleOf)
        assertEquals(scales.distinct().sorted(), scales)
    }

    @Test
    fun defaultAndUnknownSizesKeepTheText() {
        assertEquals(1f, fontScaleOf(UIContentSizeCategoryLarge))
        assertEquals(1f, fontScaleOf(UIContentSizeCategoryUnspecified))
        assertEquals(1f, fontScaleOf(null))
    }
}
