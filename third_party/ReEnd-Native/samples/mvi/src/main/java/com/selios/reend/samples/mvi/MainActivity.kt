package com.selios.reend.samples.mvi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Intents de usuario (MVI). */
sealed interface CounterIntent {
    data object Increment : CounterIntent
    data object Decrement : CounterIntent
}

data class CounterState(val count: Int = 0)

class CounterViewModel : ViewModel() {
    private val _state = MutableStateFlow(CounterState())
    val state = _state.asStateFlow()

    fun dispatch(intent: CounterIntent) {
        when (intent) {
            CounterIntent.Increment -> _state.update { it.copy(count = it.count + 1) }
            CounterIntent.Decrement -> _state.update { it.copy(count = it.count - 1) }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ReEndTheme {
                val vm: CounterViewModel = viewModel()
                val state by vm.state.collectAsStateWithLifecycle()
                Column(
                    modifier = Modifier.fillMaxSize().padding(ReEndSpace.s4),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("ReEnd MVI", color = ReEndTheme.colors.textPrimary)
                    Text(
                        "COUNT ${state.count}",
                        color = ReEndTheme.colors.primary,
                        fontFamily = JetBrainsMono,
                        fontSize = 32.sp,
                    )
                    ReEndButton(onClick = { vm.dispatch(CounterIntent.Increment) }) { Text("INCREMENT") }
                    ReEndButton(onClick = { vm.dispatch(CounterIntent.Decrement) }, variant = ReEndButtonVariant.Secondary) { Text("DECREMENT") }
                }
            }
        }
    }
}
