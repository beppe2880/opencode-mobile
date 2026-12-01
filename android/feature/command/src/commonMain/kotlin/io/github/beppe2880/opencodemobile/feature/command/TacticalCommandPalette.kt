package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.runtime.Composable
import com.selios.reend.components.overlay.ReEndCommandGroup
import com.selios.reend.components.overlay.ReEndCommandItem
import com.selios.reend.components.overlay.ReEndCommandPalette
import org.jetbrains.compose.resources.stringResource

/** Destinations offered by the global tactical command palette. */
enum class TacticalCommandAction {
    NewOperation,
    Sessions,
    CommandDeck,
    Harness,
    Approvals,
    Usage,
    Settings,
    DesignLab,
}

/** Global command palette: navigation and actions in one searchable overlay. */
@Composable
fun TacticalCommandPalette(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onAction: (TacticalCommandAction) -> Unit,
) {
    ReEndCommandPalette(
        open = open,
        onOpenChange = onOpenChange,
        placeholder = stringResource(CommandStrings.commandPalettePlaceholder),
        groups = listOf(
            ReEndCommandGroup(
                label = stringResource(CommandStrings.commandLinks),
                items = listOf(
                    ReEndCommandItem(
                        id = "new",
                        label = stringResource(CommandStrings.commandNewOperation),
                        onSelect = { onAction(TacticalCommandAction.NewOperation) },
                    ),
                    ReEndCommandItem(
                        id = "sessions",
                        label = stringResource(CommandStrings.commandOpsBoard),
                        onSelect = { onAction(TacticalCommandAction.Sessions) },
                    ),
                    ReEndCommandItem(
                        id = "deck",
                        label = stringResource(CommandStrings.commandDeckTitle),
                        onSelect = { onAction(TacticalCommandAction.CommandDeck) },
                    ),
                    ReEndCommandItem(
                        id = "harness",
                        label = stringResource(CommandStrings.commandHarness),
                        onSelect = { onAction(TacticalCommandAction.Harness) },
                    ),
                    ReEndCommandItem(
                        id = "approvals",
                        label = stringResource(CommandStrings.commandApprovals),
                        onSelect = { onAction(TacticalCommandAction.Approvals) },
                    ),
                    ReEndCommandItem(
                        id = "usage",
                        label = stringResource(CommandStrings.commandUsage),
                        onSelect = { onAction(TacticalCommandAction.Usage) },
                    ),
                    ReEndCommandItem(
                        id = "settings",
                        label = stringResource(CommandStrings.commandSettings),
                        onSelect = { onAction(TacticalCommandAction.Settings) },
                    ),
                    ReEndCommandItem(
                        id = "lab",
                        label = stringResource(CommandStrings.harnessOpenLab),
                        onSelect = { onAction(TacticalCommandAction.DesignLab) },
                    ),
                ),
            ),
        ),
    )
}
