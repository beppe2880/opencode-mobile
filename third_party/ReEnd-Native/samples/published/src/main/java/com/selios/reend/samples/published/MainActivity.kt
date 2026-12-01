package com.selios.reend.samples.published

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndCard
import com.selios.reend.components.core.ReEndCardBody
import com.selios.reend.components.core.ReEndCardTitle
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/**
 * Consumidor externo: no depende de los proyectos Gradle, sino de los AAR
 * publicados en Maven Local (`publishToMavenLocal`) y del BOM.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ReEndTheme {
                Column(
                    modifier = Modifier.fillMaxSize().padding(ReEndSpace.s6),
                    verticalArrangement = Arrangement.spacedBy(ReEndSpace.s4),
                ) {
                    Text("REEND FROM MAVEN LOCAL")
                    ReEndCard {
                        ReEndCardBody {
                            ReEndCardTitle("BOM + AAR")
                        }
                    }
                    ReEndButton(onClick = {}) {
                        Text("DEPLOY")
                    }
                }
            }
        }
    }
}
