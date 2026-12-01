package com.selios.reend.samples.minimal

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ReEndTheme {
                Column(
                    modifier = Modifier.fillMaxSize().padding(ReEndSpace.s4),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("ReEnd Minimal", color = ReEndTheme.colors.textPrimary)
                    ReEndButton(onClick = {}) { Text("DEPLOY") }
                    ReEndButton(onClick = {}, variant = ReEndButtonVariant.Secondary) { Text("CANCEL") }
                }
            }
        }
    }
}
