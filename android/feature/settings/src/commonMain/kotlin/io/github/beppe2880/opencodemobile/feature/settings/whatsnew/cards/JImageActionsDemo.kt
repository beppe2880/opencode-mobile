package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay

@Composable
internal fun ImageActionsDemo(active: Boolean) {
    val c = OcTheme.colors
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    var stage by remember { mutableIntStateOf(0) }
    DemoLoop(active, finalFrame = { stage = 2; finger.hide() }) {
        stage = 0
        finger.hide()
        delay(700)
        val first = targets.center("first")
        finger.show(first + Offset(0f, 100f))
        finger.moveTo(first)
        finger.longPress(550)
        stage = 1
        delay(450)
        finger.moveTo(targets.center("second"))
        finger.tap()
        stage = 2
        delay(500)
        finger.moveTo(targets.center("share"))
        finger.tap()
        finger.hide()
        delay(1400)
    }
    Box(Modifier.fillMaxSize().then(targets.root()).background(c.bgDeep), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
            Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                repeat(2) { index ->
                    Box(Modifier.then(targets.target(if (index == 0) "first" else "second")).size(94.dp, 68.dp)) {
                        APicture(index, Modifier.fillMaxSize().clip(RoundedCornerShape(OcRadius.md)))
                        if (stage >= index + 1) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                null,
                                Modifier.align(Alignment.BottomEnd).background(c.bgBase, RoundedCornerShape(OcRadius.sm)),
                                tint = c.textAccent,
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = OcSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.lg, Alignment.CenterHorizontally),
            ) {
                if (stage > 0) Icon(Icons.Outlined.Share, null, Modifier.then(targets.target("share")), tint = c.iconBase)
            }
        }
        finger.Draw()
    }
}
