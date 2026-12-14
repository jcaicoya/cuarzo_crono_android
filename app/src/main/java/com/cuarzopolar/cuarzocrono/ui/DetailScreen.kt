package com.cuarzopolar.cuarzocrono.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.cuarzopolar.cuarzocrono.R
import com.cuarzopolar.cuarzocrono.model.ClockFormat
import com.cuarzopolar.cuarzocrono.model.WorkoutLibrary
import com.cuarzopolar.cuarzocrono.ui.components.AppScreen
import com.cuarzopolar.cuarzocrono.ui.components.BarIconButton
import com.cuarzopolar.cuarzocrono.ui.components.BarTextButton
import com.cuarzopolar.cuarzocrono.ui.components.ExerciseRow
import com.cuarzopolar.cuarzocrono.ui.components.GroupCard
import com.cuarzopolar.cuarzocrono.ui.components.RowDivider
import com.cuarzopolar.cuarzocrono.ui.components.ScreenTitle
import com.cuarzopolar.cuarzocrono.ui.components.SectionFooter
import com.cuarzopolar.cuarzocrono.ui.components.SectionHeader
import com.cuarzopolar.cuarzocrono.ui.components.TopBar
import com.cuarzopolar.cuarzocrono.ui.components.ValueRow
import com.cuarzopolar.cuarzocrono.ui.components.size
import com.cuarzopolar.cuarzocrono.ui.components.workoutTitle
import com.cuarzopolar.cuarzocrono.ui.theme.Accent

/**
 * Workout detail: what the workout is (rounds, exercises, times, total and, when customized, its
 * exercises) and Start. Changes are made only in the editor (Edit): the detail always shows the
 * stored workout.
 */
@Composable
fun DetailScreen(
    workoutId: String,
    library: WorkoutLibrary,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onStart: (String) -> Unit,
) {
    val workouts by library.workoutsFlow.collectAsState()
    val workout = workouts.firstOrNull { it.id == workoutId } ?: workouts.first()
    val plan = workout.plan()

    AppScreen(
        topBar = {
            TopBar(
                leading = {
                    BarIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), "detail.back", onBack)
                },
                trailing = { BarTextButton(stringResource(R.string.edit), "detail.edit") { onEdit(workout.id) } },
            )
        },
        bottomBar = { StartBar(enabled = !plan.isEmpty) { onStart(workout.id) } },
    ) {
        item { ScreenTitle(workoutTitle(workout)) }
        item {
            GroupCard {
                ValueRow(stringResource(R.string.rounds), "${workout.rounds}", "detail.rounds")
                RowDivider()
                ValueRow(stringResource(R.string.exercises), "${workout.baseSequence.size}", "detail.stations")
                RowDivider()
                ValueRow(stringResource(R.string.exercise_time), ClockFormat.duration(workout.defaultTraining), "detail.training")
                RowDivider()
                ValueRow(stringResource(R.string.rest_time), ClockFormat.duration(workout.defaultRest), "detail.rest")
                RowDivider()
                ValueRow(stringResource(R.string.total_time), ClockFormat.duration(plan.totalDuration), "detail.total")
            }
            if (workout.customRounds.isNotEmpty()) SectionFooter(stringResource(R.string.customized_rounds_note))
        }
        // Only worth listing when the exercises say more than "unnamed, default times".
        if (workout.hasCustomization) {
            item {
                SectionHeader(stringResource(R.string.exercises))
                GroupCard {
                    workout.baseSequence.forEachIndexed { index, exercise ->
                        if (index > 0) RowDivider()
                        ExerciseRow(index + 1, exercise, workout)
                    }
                }
            }
        }
    }
}

@Composable
private fun StartBar(enabled: Boolean, onStart: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(size(Proportion.Margin))) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = size(Proportion.PrimaryButtonHeight))
                .clip(RoundedCornerShape(size(Proportion.CornerRadius)))
                .background(if (enabled) Accent else Accent.copy(alpha = 0.3f))
                .clickable(enabled = enabled, role = Role.Button, onClick = onStart)
                .testTag("detail.start"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White,
                 modifier = Modifier.size(size(Proportion.Title2)))
            Text(stringResource(R.string.start), color = Color.White, fontSize = textSize(Proportion.Body),
                 fontWeight = FontWeight.SemiBold)
        }
    }
}
