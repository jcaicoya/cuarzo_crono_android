package com.cuarzopolar.cuarzocrono.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.cuarzopolar.cuarzocrono.R
import com.cuarzopolar.cuarzocrono.model.ClockFormat
import com.cuarzopolar.cuarzocrono.model.Workout
import com.cuarzopolar.cuarzocrono.model.WorkoutLibrary
import com.cuarzopolar.cuarzocrono.ui.components.ActionRow
import com.cuarzopolar.cuarzocrono.ui.components.AppScreen
import com.cuarzopolar.cuarzocrono.ui.components.BarIconButton
import com.cuarzopolar.cuarzocrono.ui.components.Chevron
import com.cuarzopolar.cuarzocrono.ui.components.ConfirmDialog
import com.cuarzopolar.cuarzocrono.ui.components.GroupCard
import com.cuarzopolar.cuarzocrono.ui.components.ListRow
import com.cuarzopolar.cuarzocrono.ui.components.RowDivider
import com.cuarzopolar.cuarzocrono.ui.components.RowText
import com.cuarzopolar.cuarzocrono.ui.components.ScreenTitle
import com.cuarzopolar.cuarzocrono.ui.components.SectionFooter
import com.cuarzopolar.cuarzocrono.ui.components.TopBar
import com.cuarzopolar.cuarzocrono.ui.components.workoutTitle
import com.cuarzopolar.cuarzocrono.ui.theme.SecondaryText

/**
 * Home: ⚙︎ at the top right, the centered title with Cuarzito, the workouts (Basic first) and
 * "New workout". A long press on a workout offers Duplicate and Delete (not for Basic).
 */
@Composable
fun HomeScreen(
    library: WorkoutLibrary,
    onOpen: (String) -> Unit,
    onCreate: () -> Unit,
    onSettings: () -> Unit,
) {
    val workouts by library.workoutsFlow.collectAsState()
    var pendingDelete by remember { mutableStateOf<Workout?>(null) }
    val basicName = stringResource(R.string.basic)
    val defaultName = stringResource(R.string.workout_default_name)
    val canCreate = workouts.size < WorkoutLibrary.MAX_WORKOUTS

    AppScreen(
        topBar = {
            TopBar(trailing = {
                BarIconButton(Icons.Filled.Settings, stringResource(R.string.settings), "home.settings", onSettings)
            })
        },
    ) {
        item { ScreenTitle(stringResource(R.string.app_name), showsLogo = true, centered = true) }
        item {
            GroupCard {
                workouts.forEachIndexed { index, workout ->
                    if (index > 0) RowDivider()
                    WorkoutRow(
                        workout = workout,
                        canDuplicate = canCreate,
                        onOpen = { onOpen(workout.id) },
                        onDuplicate = { library.duplicate(workout.id, basicName, defaultName) },
                        onDelete = { pendingDelete = workout },
                    )
                }
            }
        }
        item {
            GroupCard {
                ActionRow(
                    text = stringResource(R.string.new_workout),
                    tag = "workouts.add",
                    icon = Icons.Filled.AddCircle,
                    enabled = canCreate,
                    onClick = onCreate,
                )
            }
            if (!canCreate) {
                SectionFooter(stringResource(R.string.workouts_limit, WorkoutLibrary.MAX_WORKOUTS), tag = "workouts.limit")
            }
        }
    }

    pendingDelete?.let { workout ->
        ConfirmDialog(
            title = stringResource(R.string.delete_workout_question),
            confirmText = stringResource(R.string.delete),
            confirmTag = "workouts.confirmDelete",
            onConfirm = { library.delete(workout.id) },
            onDismiss = { pendingDelete = null },
        )
    }
}

/** Name, then "rounds · exercises · total" ("customized" instead of the exercise count). */
@Composable
private fun WorkoutRow(
    workout: Workout,
    canDuplicate: Boolean,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        ListRow(
            tag = if (workout.isBasic) "workouts.basic" else "workouts.row",
            onClick = onOpen,
            onLongClick = { if (canDuplicate || !workout.isBasic) menuOpen = true },
        ) {
            Column(Modifier.weight(1f)) {
                RowText(workoutTitle(workout), bold = true)
                Row {
                    val exercises = if (workout.customRounds.isEmpty()) {
                        pluralStringResource(R.plurals.exercises_count, workout.baseSequence.size, workout.baseSequence.size)
                    } else {
                        stringResource(R.string.customized)
                    }
                    val rounds = pluralStringResource(R.plurals.rounds_count, workout.rounds, workout.rounds)
                    val total = ClockFormat.duration(workout.plan().totalDuration)
                    Text(
                        "$rounds · $exercises · $total",
                        color = SecondaryText,
                        fontSize = textSize(Proportion.Subheadline),
                    )
                }
            }
            Chevron()
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (canDuplicate) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.duplicate)) },
                    onClick = { menuOpen = false; onDuplicate() },
                    modifier = Modifier.testTag("workouts.duplicate"),
                )
            }
            if (!workout.isBasic) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.delete)) },
                    onClick = { menuOpen = false; onDelete() },
                    modifier = Modifier.testTag("workouts.delete"),
                )
            }
        }
    }
}
