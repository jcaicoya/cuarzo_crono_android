package com.cuarzopolar.cuarzocrono.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.cuarzopolar.cuarzocrono.R
import com.cuarzopolar.cuarzocrono.model.ClockFormat
import com.cuarzopolar.cuarzocrono.model.Exercise
import com.cuarzopolar.cuarzocrono.model.Workout
import com.cuarzopolar.cuarzocrono.ui.LocalMetrics
import com.cuarzopolar.cuarzocrono.ui.Proportion
import com.cuarzopolar.cuarzocrono.ui.textSize
import com.cuarzopolar.cuarzocrono.ui.theme.Accent
import com.cuarzopolar.cuarzocrono.ui.theme.Destructive
import com.cuarzopolar.cuarzocrono.ui.theme.GroupedSection
import com.cuarzopolar.cuarzocrono.ui.theme.SecondaryText
import com.cuarzopolar.cuarzocrono.ui.theme.Separator
import com.cuarzopolar.cuarzocrono.ui.theme.TertiaryText

/** Shorthand for the size of a proportion on this screen. */
@Composable
fun size(proportion: Proportion): Dp = LocalMetrics.current(proportion)

// region Screen structure

/**
 * A screen: top bar, a scrolling list of sections and an optional bottom bar, kept clear of the
 * status bar, the camera cutout, the navigation bar and the keyboard (the app draws edge to edge).
 */
@Composable
fun AppScreen(
    topBar: @Composable () -> Unit,
    bottomBar: (@Composable () -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val insets = WindowInsets.safeDrawing
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
    ) {
        topBar()
        val bottomInset = if (bottomBar == null) insets.only(WindowInsetsSides.Bottom).asPaddingValues() else PaddingValues()
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = size(Proportion.Margin),
                end = size(Proportion.Margin),
                bottom = size(Proportion.Margin) + bottomInset.calculateBottomPadding(),
            ),
            content = content,
        )
        if (bottomBar != null) {
            Box(Modifier.windowInsetsPadding(insets.only(WindowInsetsSides.Bottom))) { bottomBar() }
        }
    }
}

/** Bar at the top of a screen: actions at the leading and trailing ends, no title (it is in the content). */
@Composable
fun TopBar(leading: @Composable RowScope.() -> Unit = {}, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(size(Proportion.ListRowHeight))
            .padding(horizontal = size(Proportion.SpacingMedium)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

/** Text action in a top bar ("Edit", "Save"…). */
@Composable
fun BarTextButton(text: String, tag: String, enabled: Boolean = true, bold: Boolean = false, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (enabled) Accent else TertiaryText,
        fontSize = textSize(Proportion.Body),
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(size(Proportion.CornerRadius)))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = size(Proportion.SpacingMedium), vertical = size(Proportion.SpacingSmall))
            .testTag(tag),
    )
}

/** Icon action in a top bar (back, close, settings…), at a proportional size. */
@Composable
fun BarIconButton(icon: ImageVector, description: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size(Proportion.ListRowHeight))
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Accent, modifier = Modifier.size(size(Proportion.TitleIcon)))
    }
}

/** Screen title drawn in the content; Home shows it centered, with Cuarzito. */
@Composable
fun ScreenTitle(text: String, showsLogo: Boolean = false, centered: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = size(Proportion.SpacingSmall), bottom = size(Proportion.TitleBottomSpacing)),
        horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showsLogo) {
            Image(
                painterResource(R.drawable.cuarzito),
                contentDescription = null,
                modifier = Modifier.size(size(Proportion.TitleLogo)),
            )
            Spacer(Modifier.size(size(Proportion.SpacingMedium)))
        }
        Text(
            text = text,
            color = Color.White,
            fontSize = textSize(Proportion.Title),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }.testTag("screen.title"),
        )
    }
}

// endregion

// region Sections and rows

/** Small gray text above a section. */
@Composable
fun SectionHeader(text: String) {
    Text(
        text = text,
        color = SecondaryText,
        fontSize = textSize(Proportion.Footnote),
        modifier = Modifier.padding(
            start = size(Proportion.Margin),
            top = size(Proportion.SpacingLarge),
            bottom = size(Proportion.SpacingSmall),
        ),
    )
}

/** Small text below a section (explanations, limits, errors). */
@Composable
fun SectionFooter(text: String, tag: String? = null, color: Color = SecondaryText) {
    Text(
        text = text,
        color = color,
        fontSize = textSize(Proportion.Footnote),
        modifier = Modifier
            .padding(horizontal = size(Proportion.Margin), vertical = size(Proportion.SpacingSmall))
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    )
}

/** Rounded block of rows, like an iOS grouped list section. Separate rows with [RowDivider]. */
@Composable
fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = size(Proportion.SpacingSmall))
            .clip(RoundedCornerShape(size(Proportion.CornerRadius)))
            .background(GroupedSection),
        content = content,
    )
}

@Composable
fun RowDivider() {
    Box(
        Modifier
            .padding(start = size(Proportion.Margin))
            .fillMaxWidth()
            .height(Dp.Hairline)
            .background(Separator),
    )
}

/** One row of a section: at least the proportional row height, optional tap and long press. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListRow(
    tag: String? = null,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val clickable = if (onClick != null || onLongClick != null) {
        Modifier.combinedClickable(enabled = enabled, onClick = onClick ?: {}, onLongClick = onLongClick, role = Role.Button)
    } else {
        Modifier
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = size(Proportion.ListRowHeight))
            .then(clickable)
            .padding(horizontal = size(Proportion.Margin), vertical = size(Proportion.SpacingMedium))
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(size(Proportion.SpacingLarge)),
        content = content,
    )
}

/** Row text at the body size. */
@Composable
fun RowText(text: String, modifier: Modifier = Modifier, color: Color = Color.White, bold: Boolean = false) {
    Text(
        text = text,
        color = color,
        fontSize = textSize(Proportion.Body),
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** Row that acts as a button: accent (or destructive) text, optional leading icon. */
@Composable
fun ActionRow(text: String, tag: String, icon: ImageVector? = null, enabled: Boolean = true,
              destructive: Boolean = false, onClick: () -> Unit) {
    val color = when {
        !enabled -> TertiaryText
        destructive -> Destructive
        else -> Accent
    }
    ListRow(tag = tag, enabled = enabled, onClick = onClick) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(size(Proportion.Title3)))
        RowText(text, color = color)
    }
}

/** Title and value, the value at the trailing end. */
@Composable
fun ValueRow(title: String, value: String, tag: String) {
    ListRow {
        RowText(title, Modifier.weight(1f))
        RowText(value, Modifier.testTag("$tag.value"), bold = true)
    }
}

@Composable
fun Chevron() {
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = TertiaryText,
        modifier = Modifier.size(size(Proportion.Title3)),
    )
}

/** Title, then − value +. */
@Composable
fun AdjustRow(
    title: String,
    value: String,
    tag: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    ListRow {
        RowText(title, Modifier.weight(1f))
        StepButton("−", stringResource(R.string.decrease), "$tag.decrease", canDecrease, onDecrease)
        Text(
            text = value,
            color = Color.White,
            fontSize = textSize(Proportion.Title2),
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = size(Proportion.StepValueWidth)).testTag("$tag.value"),
        )
        StepButton("+", stringResource(R.string.increase), "$tag.increase", canIncrease, onIncrease)
    }
}

@Composable
private fun StepButton(symbol: String, description: String, tag: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size(Proportion.StepButton))
            .clip(CircleShape)
            .background(Accent.copy(alpha = if (enabled) 0.18f else 0.06f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = if (enabled) Accent else TertiaryText, fontSize = textSize(Proportion.Title3),
             fontWeight = FontWeight.SemiBold)
    }
}

/** Single-line text field inside a row, with a placeholder. */
@Composable
fun NameField(value: String, placeholder: String, tag: String, onValueChange: (String) -> Unit) {
    ListRow {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = textSize(Proportion.Body)),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.weight(1f).testTag(tag),
            decorationBox = { field ->
                Box {
                    if (value.isEmpty()) RowText(placeholder, color = TertiaryText)
                    field()
                }
            },
        )
    }
}

/** "1. Squats ····· 45 s". Own times in white, defaults in gray. */
@Composable
fun ExerciseRow(number: Int, exercise: Exercise, workout: Workout, tag: String? = null, onClick: (() -> Unit)? = null) {
    ListRow(tag = tag, onClick = onClick) {
        RowText("$number.", color = SecondaryText)
        RowText(exerciseTitle(exercise.name), Modifier.weight(1f))
        exercise.rest?.let {
            Text("⏳ ${ClockFormat.duration(it)}", color = SecondaryText, fontSize = textSize(Proportion.Caption))
        }
        RowText(
            ClockFormat.duration(exercise.training ?: workout.defaultTraining),
            color = if (exercise.training == null) SecondaryText else Color.White,
        )
        if (onClick != null) Chevron()
    }
}

// endregion

/** Confirmation as a centered alert (never a popup anchored to a view), with Cancel. */
@Composable
fun ConfirmDialog(
    title: String,
    confirmText: String,
    confirmTag: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }, modifier = Modifier.testTag(confirmTag)) {
                Text(confirmText, color = if (destructive) Destructive else Accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = Accent) }
        },
    )
}

/** Workout name ("Basic" for the built-in one), or a placeholder when blank. */
@Composable
fun workoutTitle(workout: Workout): String = when {
    workout.isBasic -> stringResource(R.string.basic)
    workout.name.isBlank() -> stringResource(R.string.untitled_workout)
    else -> workout.name.trim()
}

/** Exercise name, or a placeholder when blank. */
@Composable
fun exerciseTitle(name: String): String = name.trim().ifEmpty { stringResource(R.string.unnamed_exercise) }
