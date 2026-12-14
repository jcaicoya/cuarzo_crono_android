package com.cuarzopolar.cuarzocrono.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cuarzopolar.cuarzocrono.R
import com.cuarzopolar.cuarzocrono.model.ClockFormat
import com.cuarzopolar.cuarzocrono.model.NameSuggestions
import com.cuarzopolar.cuarzocrono.model.Workout
import com.cuarzopolar.cuarzocrono.model.WorkoutEditor
import com.cuarzopolar.cuarzocrono.model.WorkoutEditor.SaveProblem
import com.cuarzopolar.cuarzocrono.model.WorkoutEditor.Target
import com.cuarzopolar.cuarzocrono.model.WorkoutLibrary
import com.cuarzopolar.cuarzocrono.ui.Proportion
import com.cuarzopolar.cuarzocrono.ui.components.ActionRow
import com.cuarzopolar.cuarzocrono.ui.components.AdjustRow
import com.cuarzopolar.cuarzocrono.ui.components.AppScreen
import com.cuarzopolar.cuarzocrono.ui.components.BarIconButton
import com.cuarzopolar.cuarzocrono.ui.components.BarTextButton
import com.cuarzopolar.cuarzocrono.ui.components.Chevron
import com.cuarzopolar.cuarzocrono.ui.components.ConfirmDialog
import com.cuarzopolar.cuarzocrono.ui.components.ExerciseRow
import com.cuarzopolar.cuarzocrono.ui.components.GroupCard
import com.cuarzopolar.cuarzocrono.ui.components.ListRow
import com.cuarzopolar.cuarzocrono.ui.components.NameField
import com.cuarzopolar.cuarzocrono.ui.components.RowDivider
import com.cuarzopolar.cuarzocrono.ui.components.RowText
import com.cuarzopolar.cuarzocrono.ui.components.ScreenTitle
import com.cuarzopolar.cuarzocrono.ui.components.SectionFooter
import com.cuarzopolar.cuarzocrono.ui.components.SectionHeader
import com.cuarzopolar.cuarzocrono.ui.components.TopBar
import com.cuarzopolar.cuarzocrono.ui.components.ValueRow
import com.cuarzopolar.cuarzocrono.ui.components.exerciseTitle
import com.cuarzopolar.cuarzocrono.ui.components.size
import com.cuarzopolar.cuarzocrono.ui.components.workoutTitle
import com.cuarzopolar.cuarzocrono.ui.theme.Accent
import com.cuarzopolar.cuarzocrono.ui.theme.Destructive
import com.cuarzopolar.cuarzocrono.ui.theme.SecondaryText
import com.cuarzopolar.cuarzocrono.ui.theme.TertiaryText

/**
 * The editor, full screen: the workout screen plus its round and exercise screens, all on one
 * [WorkoutEditor], so nothing is stored until Save. [workoutId] null creates a new workout (added
 * to the library only when saved). [onClose] leaves the editor (after Save or Cancel).
 */
@Composable
fun EditorFlow(workoutId: String?, library: WorkoutLibrary, onClose: () -> Unit) {
    val editor = remember(workoutId) {
        if (workoutId == null) WorkoutEditor(Workout(), isNew = true)
        else WorkoutEditor(library.workout(workoutId) ?: library.basic)
    }
    val nav = rememberNavController()
    val openExercise = { target: Target, id: String -> nav.navigate("exercise/${encode(target)}/$id") }

    NavHost(nav, startDestination = "main") {
        composable("main") {
            EditorScreen(editor, library, onClose, onRound = { nav.navigate("round/$it") }, onExercise = openExercise)
        }
        composable("round/{n}", arguments = listOf(navArgument("n") { type = NavType.IntType })) { entry ->
            RoundScreen(editor, entry.arguments!!.getInt("n"), onBack = { nav.popBackStack() }, onExercise = openExercise)
        }
        composable("exercise/{target}/{id}") { entry ->
            ExerciseScreen(
                editor = editor,
                target = decode(entry.arguments!!.getString("target")!!),
                exerciseId = entry.arguments!!.getString("id")!!,
                knownNames = library.exerciseNames,
                onBack = { nav.popBackStack() },
            )
        }
    }
}

private fun encode(target: Target) = when (target) {
    Target.Base -> "base"
    is Target.Round -> "round-${target.number}"
}

private fun decode(text: String): Target =
    if (text == "base") Target.Base else Target.Round(text.removePrefix("round-").toInt())

/** Index of the "Customize exercises" row in the editor list (after the name and the simple level). */
private const val ADVANCED_ITEM_INDEX = 2

/**
 * The workout screen of the editor. Simple level always shown (name, rounds, number of
 * exercises, default times, total); "Customize exercises" unfolds the exercises and the rounds.
 */
@Composable
private fun EditorScreen(
    editor: WorkoutEditor,
    library: WorkoutLibrary,
    onClose: () -> Unit,
    onRound: (Int) -> Unit,
    onExercise: (Target, String) -> Unit,
) {
    // Read here, not only inside the list items: the whole screen (Save, footers, the exercise) follows every edit.
    val workout = editor.workoutFlow.collectAsState().value
    var showsAdvanced by rememberSaveable { mutableStateOf(editor.original.hasCustomization) }
    var expandedByUser by remember { mutableStateOf(false) }
    var confirmingDiscard by remember { mutableStateOf(false) }
    var pendingRounds by remember { mutableStateOf<Int?>(null) }
    var pendingStationRemoval by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val defaultName = stringResource(R.string.workout_default_name)
    val problem = editor.saveProblem(library)

    val cancel = { if (editor.hasChanges) confirmingDiscard = true else onClose() }
    BackHandler(onBack = cancel)

    // Unfolding scrolls to it: on large screens what unfolds is below the visible area.
    LaunchedEffect(showsAdvanced, expandedByUser) {
        if (showsAdvanced && expandedByUser) listState.animateScrollToItem(ADVANCED_ITEM_INDEX)
    }

    AppScreen(
        listState = listState,
        topBar = {
            TopBar(
                leading = { BarIconButton(Icons.Filled.Close, stringResource(R.string.cancel), "editor.cancel", cancel) },
                trailing = {
                    BarTextButton(stringResource(R.string.save), "editor.save", enabled = editor.canSave && problem == null, bold = true) {
                        val saved = editor.workoutToSave(library, defaultName)
                        if (editor.isNew) library.add(saved) else library.update(saved)
                        onClose()
                    }
                },
            )
        },
    ) {
        // Name (not for Basic, whose title is fixed and shown instead).
        item {
            if (workout.isBasic) {
                ScreenTitle(workoutTitle(workout))
            } else {
                SectionHeader(stringResource(R.string.name))
                GroupCard {
                    NameField(workout.name, stringResource(R.string.workout_name), "editor.name") { editor.setName(it) }
                }
                when {
                    problem == SaveProblem.NameTaken ->
                        SectionFooter(stringResource(R.string.name_taken), tag = "editor.nameTaken", color = Destructive)
                    problem == SaveProblem.LibraryFull ->
                        SectionFooter(stringResource(R.string.library_full, WorkoutLibrary.MAX_WORKOUTS), color = Destructive)
                    workout.name.isBlank() -> SectionFooter(stringResource(R.string.name_left_empty))
                }
            }
        }

        // Simple level.
        item {
            GroupCard(Modifier) {
                AdjustRow(
                    stringResource(R.string.rounds), "${workout.rounds}", "editor.rounds",
                    canDecrease = editor.canRemoveRound, canIncrease = editor.canAddRound,
                    onDecrease = {
                        val count = workout.rounds - 1
                        if (editor.customRoundsLost(count).isEmpty()) editor.setRounds(count) else pendingRounds = count
                    },
                    onIncrease = { editor.setRounds(workout.rounds + 1) },
                )
                RowDivider()
                AdjustRow(
                    stringResource(R.string.exercises), "${workout.baseSequence.size}", "editor.stations",
                    canDecrease = editor.canRemoveStation, canIncrease = editor.canAddStation,
                    onDecrease = {
                        val named = editor.lastStationIfNamed
                        if (named == null) editor.removeLastStation() else pendingStationRemoval = named.name.trim()
                    },
                    onIncrease = { editor.addStation() },
                )
                RowDivider()
                AdjustRow(
                    stringResource(R.string.exercise_time), ClockFormat.duration(workout.defaultTraining), "editor.training",
                    canDecrease = workout.defaultTraining > Workout.SECONDS_RANGE.first,
                    canIncrease = workout.defaultTraining < Workout.SECONDS_RANGE.last,
                    onDecrease = { editor.stepDefaultTraining(up = false) },
                    onIncrease = { editor.stepDefaultTraining(up = true) },
                )
                RowDivider()
                AdjustRow(
                    stringResource(R.string.rest_time), ClockFormat.duration(workout.defaultRest), "editor.rest",
                    canDecrease = workout.defaultRest > Workout.SECONDS_RANGE.first,
                    canIncrease = workout.defaultRest < Workout.SECONDS_RANGE.last,
                    onDecrease = { editor.stepDefaultRest(up = false) },
                    onIncrease = { editor.stepDefaultRest(up = true) },
                )
                RowDivider()
                ValueRow(stringResource(R.string.total_time), ClockFormat.duration(workout.plan().totalDuration), "editor.total")
            }
            if (workout.customRounds.isNotEmpty()) SectionFooter(stringResource(R.string.customized_rounds_note))
            if (!editor.canAddRound) {
                SectionFooter(stringResource(R.string.rounds_limit, Workout.ROUNDS_RANGE.last), tag = "editor.roundsLimit")
            }
            if (!editor.canAddStation) {
                SectionFooter(stringResource(R.string.exercises_limit, Workout.MAX_EXERCISES_PER_ROUND), tag = "editor.exercisesLimit")
            }
        }

        // Advanced level, folded unless the workout already uses it.
        item {
            val state = stringResource(if (showsAdvanced) R.string.expanded else R.string.collapsed)
            GroupCard {
                ListRow(tag = "editor.advanced", onClick = { showsAdvanced = !showsAdvanced; expandedByUser = true }) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, tint = Accent,
                         modifier = Modifier.size(size(Proportion.Title3)))
                    RowText(stringResource(R.string.customize_exercises), Modifier.weight(1f).semantics { stateDescription = state },
                            color = Accent)
                    Icon(
                        if (showsAdvanced) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null, tint = TertiaryText, modifier = Modifier.size(size(Proportion.Title3)),
                    )
                }
            }
            SectionFooter(stringResource(R.string.customize_exercises_footer))
        }

        if (showsAdvanced) {
            item {
                ExerciseListSection(editor, workout, Target.Base, onExercise)
                SectionFooter(stringResource(R.string.repeated_in_every_round))
            }
            item {
                SectionHeader(stringResource(R.string.rounds))
                GroupCard {
                    for (round in 1..workout.rounds) {
                        if (round > 1) RowDivider()
                        ListRow(tag = "editor.round.$round", onClick = { onRound(round) }) {
                            RowText(stringResource(R.string.round_n, round), Modifier.weight(1f))
                            RowText(
                                stringResource(if (workout.isCustom(round)) R.string.custom else R.string.same_as_base),
                                color = SecondaryText,
                            )
                            Chevron()
                        }
                    }
                }
            }
        }
    }

    if (confirmingDiscard) {
        ConfirmDialog(
            title = stringResource(R.string.discard_changes_question),
            confirmText = stringResource(R.string.discard_changes),
            confirmTag = "editor.confirmDiscard",
            onConfirm = onClose,
            onDismiss = { confirmingDiscard = false },
        )
    }
    pendingRounds?.let { count ->
        ConfirmDialog(
            title = stringResource(R.string.custom_rounds_discarded),
            confirmText = stringResource(R.string.discard),
            confirmTag = "editor.confirmRounds",
            onConfirm = { editor.setRounds(count) },
            onDismiss = { pendingRounds = null },
        )
    }
    pendingStationRemoval?.let { name ->
        ConfirmDialog(
            title = stringResource(R.string.remove_named_question, name),
            confirmText = stringResource(R.string.remove),
            confirmTag = "editor.confirmRemoveStation",
            onConfirm = { editor.removeLastStation() },
            onDismiss = { pendingStationRemoval = null },
        )
    }
}

/** Editable list of exercises (base sequence or a customized round): tap to edit, add at the end. */
@Composable
private fun ExerciseListSection(editor: WorkoutEditor, workout: Workout, target: Target, onExercise: (Target, String) -> Unit) {
    SectionHeader(stringResource(R.string.exercises))
    GroupCard {
        editor.exercises(target).forEachIndexed { index, exercise ->
            if (index > 0) RowDivider()
            ExerciseRow(index + 1, exercise, workout, tag = "exercise.row.${index + 1}") { onExercise(target, exercise.id) }
        }
        if (editor.exercises(target).isNotEmpty()) RowDivider()
        ActionRow(
            text = stringResource(R.string.add_exercise),
            tag = "editor.addExercise",
            icon = Icons.Filled.Add,
            enabled = editor.canAddExercise(target),
        ) {
            editor.addExercise(target)?.let { onExercise(target, it) }
        }
    }
    if (editor.isFull(target)) {
        SectionFooter(stringResource(R.string.exercises_limit, Workout.MAX_EXERCISES_PER_ROUND))
    }
}

/** One round: shows the base sequence until customized; then its own editable list. */
@Composable
private fun RoundScreen(editor: WorkoutEditor, round: Int, onBack: () -> Unit, onExercise: (Target, String) -> Unit) {
    // Read here, not only inside the list items: the whole screen (Save, footers, the exercise) follows every edit.
    val workout = editor.workoutFlow.collectAsState().value
    var confirmingReset by remember { mutableStateOf(false) }
    val target = Target.Round(round)

    AppScreen(
        topBar = {
            TopBar(leading = {
                BarIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), "round.back", onBack)
            })
        },
    ) {
        item { ScreenTitle(stringResource(R.string.round_n, round)) }
        if (workout.isCustom(round)) {
            item { ExerciseListSection(editor, workout, target, onExercise) }
            item {
                GroupCard {
                    ActionRow(stringResource(R.string.reset_to_base), "round.reset", destructive = true) { confirmingReset = true }
                }
            }
        } else {
            item {
                SectionHeader(stringResource(R.string.exercises))
                GroupCard {
                    workout.baseSequence.forEachIndexed { index, exercise ->
                        if (index > 0) RowDivider()
                        ExerciseRow(index + 1, exercise, workout)
                    }
                }
                SectionFooter(stringResource(R.string.round_uses_base))
            }
            item {
                GroupCard {
                    ActionRow(stringResource(R.string.customize_round), "round.customize") { editor.customize(round) }
                }
                SectionFooter(stringResource(R.string.customize_round_footer))
            }
        }
    }

    if (confirmingReset) {
        ConfirmDialog(
            title = stringResource(R.string.reset_round_question),
            confirmText = stringResource(R.string.reset_to_base),
            confirmTag = "round.confirmReset",
            onConfirm = { editor.resetToBase(round) },
            onDismiss = { confirmingReset = false },
        )
    }
}

/** Name (with suggestions from other workouts), own times, move up / down and delete. */
@Composable
private fun ExerciseScreen(
    editor: WorkoutEditor,
    target: Target,
    exerciseId: String,
    knownNames: List<String>,
    onBack: () -> Unit,
) {
    // Read here, not only inside the list items: the whole screen (Save, footers, the exercise) follows every edit.
    val workout = editor.workoutFlow.collectAsState().value
    var confirmingDelete by remember { mutableStateOf(false) }
    var focusOnce by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    val exercise = editor.exercises(target).firstOrNull { it.id == exerciseId }

    AppScreen(
        topBar = {
            TopBar(leading = {
                BarIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), "exercise.back", onBack)
            })
        },
    ) {
        if (exercise == null) {
            item { SectionFooter(stringResource(R.string.exercise_not_found)) }
            return@AppScreen
        }
        val update = { change: (com.cuarzopolar.cuarzocrono.model.Exercise) -> com.cuarzopolar.cuarzocrono.model.Exercise ->
            editor.exercise(exerciseId, target)?.let { editor.updateExercise(change(it), target) }
        }

        item {
            SectionHeader(stringResource(R.string.name))
            GroupCard {
                Column(Modifier.focusRequester(focus)) {
                    NameField(exercise.name, stringResource(R.string.exercise_name), "exercise.name") { value ->
                        update { it.copy(name = value) }
                    }
                }
                NameSuggestions.suggest(exercise.name, knownNames).forEach { suggestion ->
                    RowDivider()
                    ActionRow(suggestion, "exercise.suggestion") { update { it.copy(name = suggestion) } }
                }
            }
        }

        item {
            OwnTimeSection(
                title = stringResource(R.string.own_exercise_time),
                adjustTitle = stringResource(R.string.exercise),
                seconds = exercise.training,
                default = workout.defaultTraining,
                tag = "exercise.training",
                footer = stringResource(R.string.own_exercise_footer, ClockFormat.duration(workout.defaultTraining)),
                onChange = { value -> update { it.copy(training = value) } },
            )
        }
        item {
            OwnTimeSection(
                title = stringResource(R.string.own_rest_time),
                adjustTitle = stringResource(R.string.rest),
                seconds = exercise.rest,
                default = workout.defaultRest,
                tag = "exercise.rest",
                footer = stringResource(R.string.own_rest_footer, ClockFormat.duration(workout.defaultRest)),
                onChange = { value -> update { it.copy(rest = value) } },
            )
        }

        item {
            GroupCard {
                ActionRow(stringResource(R.string.move_up), "exercise.moveUp", icon = Icons.Filled.KeyboardArrowUp,
                          enabled = editor.canMove(exerciseId, target, -1)) { editor.move(exerciseId, target, -1) }
                RowDivider()
                ActionRow(stringResource(R.string.move_down), "exercise.moveDown", icon = Icons.Filled.KeyboardArrowDown,
                          enabled = editor.canMove(exerciseId, target, +1)) { editor.move(exerciseId, target, +1) }
            }
        }
        item {
            GroupCard {
                ActionRow(stringResource(R.string.delete_exercise), "exercise.delete", destructive = true) { confirmingDelete = true }
            }
        }
    }

    // A new (unnamed) exercise opens with the keyboard on its name.
    LaunchedEffect(Unit) {
        if (focusOnce == 0 && exercise != null && exercise.name.isEmpty()) runCatching { focus.requestFocus() }
        focusOnce = 1
    }

    if (confirmingDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_exercise_question),
            confirmText = stringResource(R.string.delete),
            confirmTag = "exercise.confirmDelete",
            onConfirm = {
                onBack()
                editor.removeExercise(exerciseId, target)
            },
            onDismiss = { confirmingDelete = false },
        )
    }
}

/** Switch for an own time and, when on, its − / + (multiples of 5 s, as the defaults). */
@Composable
private fun OwnTimeSection(
    title: String,
    adjustTitle: String,
    seconds: Int?,
    default: Int,
    tag: String,
    footer: String,
    onChange: (Int?) -> Unit,
) {
    GroupCard {
        ListRow {
            RowText(title, Modifier.weight(1f))
            Switch(
                checked = seconds != null,
                onCheckedChange = { on -> onChange(if (on) default else null) },
                colors = SwitchDefaults.colors(checkedTrackColor = Accent),
                modifier = Modifier.testTag("$tag.toggle"),
            )
        }
        if (seconds != null) {
            RowDivider()
            AdjustRow(
                adjustTitle, ClockFormat.duration(seconds), tag,
                canDecrease = seconds > Workout.SECONDS_RANGE.first,
                canIncrease = seconds < Workout.SECONDS_RANGE.last,
                onDecrease = { onChange(WorkoutEditor.stepped(seconds, up = false)) },
                onIncrease = { onChange(WorkoutEditor.stepped(seconds, up = true)) },
            )
        }
    }
    SectionFooter(footer)
}
