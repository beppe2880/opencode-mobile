package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.data.ReEndStat
import com.selios.reend.components.field.ReEndEyebrow
import com.selios.reend.components.field.ReEndFilterChip
import com.selios.reend.components.field.ReEndRecordRow
import com.selios.reend.components.field.ReEndTagNo
import com.selios.reend.components.field.ReEndTriStrip
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndFieldMotion
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_field_bloom_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_field_bloom_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_field_bloom_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of group N: the field-bloom interface iteration. */
internal val tipsCardsN: List<FeatureCard> = listOf(
    FeatureCard(
        id = "field-bloom",
        version = "2.2.0",
        icon = Icons.Outlined.Architecture,
        title = Res.string.tips_n_field_bloom_title,
        body = Res.string.tips_n_field_bloom_body,
        demoDescription = Res.string.tips_n_field_bloom_demo,
        author = "beppe2880",
        pullRequest = null,
        demo = { FieldBloomDemo() },
    ),
)

/**
 * Live demo: a miniature reading page on the field-bloom grammar — tri-strip, eyebrow
 * pair, filter chip, count-up stat board and record rows stepping in with the 38 ms
 * stagger. Frozen on the final frame under reduce-motion.
 */
@Composable
private fun FieldBloomDemo() {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    var stepped by remember { mutableStateOf(if (reduceMotion) 2 else 0) }
    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            kotlinx.coroutines.delay(300)
            stepped = 1
            kotlinx.coroutines.delay(120)
            stepped = 2
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ReEndTriStrip()
        Column {
            ReEndEyebrow("Sessions", slash = true)
            Text(
                text = "Sessions",
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = saira(700),
                    fontSize = 22.sp,
                    color = colors.textPrimary,
                ),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReEndFilterChip(label = "All", count = 3, selected = true)
            ReEndFilterChip(label = "Unread", count = 1, selected = false)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ReEndStat(
                modifier = Modifier.weight(1f),
                value = "12",
                label = "Sessions",
                animateValue = true,
            )
            ReEndStat(
                modifier = Modifier.weight(1f),
                value = "1",
                label = "Needs you",
                alert = true,
                animateValue = true,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface1)
                .padding(horizontal = 4.dp),
        ) {
            RecordStep(index = 0, stepped = stepped, number = "No.12", title = "Streaming transcript", trailing = "09:41")
            RecordStep(index = 1, stepped = stepped, number = "No.11", title = "Reviewed the diff", trailing = "09:02")
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ReEndTagNo("No.10", current = true)
            Spacer(Modifier.fillMaxWidth().padding(start = 8.dp))
            ReEndEyebrow("Current", slash = false)
        }
    }
}

@Composable
private fun RecordStep(index: Int, stepped: Int, number: String, title: String, trailing: String) {
    val reduceMotion = ReEndTheme.reduceMotion
    val visible = reduceMotion || stepped > index
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else ReEndFieldMotion.COME, easing = ReEndEasing.snap),
        label = "fieldBloomRow$index",
    )
    val rise by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (visible) 0.dp else 10.dp,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else ReEndFieldMotion.COME, easing = ReEndEasing.snap),
        label = "fieldBloomRise$index",
    )
    Box(modifier = Modifier.graphicsLayer { this.alpha = alpha; translationY = rise.toPx() }) {
        ReEndRecordRow(
            title = title,
            number = number,
            fields = listOf("2026.12.02"),
            trailing = trailing,
        )
    }
}
