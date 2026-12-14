package com.cuarzopolar.cuarzocrono

import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.view.WindowManager
import android.widget.EditText
import android.widget.NumberPicker
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.cuarzopolar.cuarzocrono.ui.theme.CuarzoCronoTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CuarzoCronoTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNav()
                }
            }
        }
    }
}

private object Routes {
    const val SETUP = "setup"
    const val WORKOUT = "workout"
}

private data class WorkoutConfig(
    val rounds: Int = 3,
    val stations: Int = 6,
    val training: Int = 30,
    val rest: Int = 18
)

@Composable
private fun AppNav() {
    val navController = rememberNavController()

    // “Foto” persistente durante la vida de la app (no al reiniciar)
    var lastUsedConfig by remember { mutableStateOf(WorkoutConfig()) }

    NavHost(
        navController = navController,
        startDestination = Routes.SETUP
    ) {
        composable(Routes.SETUP) {
            SetupScreen(
                initialConfig = lastUsedConfig,
                onStart = { snapshot ->
                    lastUsedConfig = snapshot
                    navController.navigate(
                        "${Routes.WORKOUT}?rounds=${snapshot.rounds}&stations=${snapshot.stations}&training=${snapshot.training}&rest=${snapshot.rest}"
                    )
                }
            )
        }

        composable(
            route = "${Routes.WORKOUT}?rounds={rounds}&stations={stations}&training={training}&rest={rest}",
            arguments = listOf(
                navArgument("rounds") { type = NavType.IntType },
                navArgument("stations") { type = NavType.IntType },
                navArgument("training") { type = NavType.IntType },
                navArgument("rest") { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val rounds = backStackEntry.arguments?.getInt("rounds") ?: 3
            val stations = backStackEntry.arguments?.getInt("stations") ?: 6
            val training = backStackEntry.arguments?.getInt("training") ?: 30
            val rest = backStackEntry.arguments?.getInt("rest") ?: 18

            WorkoutScreen(
                totalRounds = rounds,
                totalStations = stations,
                trainingSeconds = training,
                restSeconds = rest,
                onStop = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun SetupScreen(
    initialConfig: WorkoutConfig,
    onStart: (WorkoutConfig) -> Unit
) {
    var draft by remember { mutableStateOf(initialConfig) }

    // Al volver al Setup, reinicia el borrador con la última “foto”
    LaunchedEffect(initialConfig) {
        draft = initialConfig
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "Station Trainer",
            fontSize = 30.sp,
            fontWeight = FontWeight.Black
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PickerCardHorizontal(
                modifier = Modifier.weight(1f),
                label = "Rounds",
                value = draft.rounds,
                range = 1..20,
                onValueChange = { draft = draft.copy(rounds = it) }
            )
            PickerCardHorizontal(
                modifier = Modifier.weight(1f),
                label = "Stations",
                value = draft.stations,
                range = 1..30,
                onValueChange = { draft = draft.copy(stations = it) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PickerCardHorizontal(
                modifier = Modifier.weight(1f),
                label = "Rest",
                value = draft.rest,
                range = 1..600,
                onValueChange = { draft = draft.copy(rest = it) }
            )
            PickerCardHorizontal(
                modifier = Modifier.weight(1f),
                label = "Training",
                value = draft.training,
                range = 1..600,
                onValueChange = { draft = draft.copy(training = it) }
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = { onStart(draft) },
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
        ) {
            Text("Start", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PickerCardHorizontal(
    modifier: Modifier = Modifier,
    label: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit
) {
    Card(
        modifier = modifier.height(200.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(130.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            NumberPickerWheel(
                value = value,
                range = range,
                onValueChange = onValueChange,
                textSizeSp = 26f,
                modifier = Modifier
                    .height(175.dp)
                    .width(160.dp)
            )

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun NumberPickerWheel(
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    textSizeSp: Float,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            NumberPicker(context).apply {
                minValue = range.first
                maxValue = range.last
                wrapSelectorWheel = false
                descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
                this.value = value

                setNumberPickerTextSize(this, textSizeSp)

                setOnValueChangedListener { _, _, newVal -> onValueChange(newVal) }
            }
        },
        update = { picker ->
            if (picker.minValue != range.first) picker.minValue = range.first
            if (picker.maxValue != range.last) picker.maxValue = range.last
            if (picker.value != value) picker.value = value
            setNumberPickerTextSize(picker, textSizeSp)
        }
    )
}

private fun setNumberPickerTextSize(picker: NumberPicker, textSizeSp: Float) {
    for (i in 0 until picker.childCount) {
        val child = picker.getChildAt(i)
        if (child is EditText) {
            child.textSize = textSizeSp
            child.isFocusable = false
            child.isFocusableInTouchMode = false
        }
    }
}

private enum class Phase { TRAINING, REST, FINISHED }

@Composable
private fun WorkoutScreen(
    totalRounds: Int,
    totalStations: Int,
    trainingSeconds: Int,
    restSeconds: Int,
    onStop: () -> Unit
) {
    // Obtener Activity de forma robusta
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    // Mantener pantalla encendida
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Sonido con ToneGenerator
    val toneGen = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 100) }
    DisposableEffect(Unit) {
        onDispose { toneGen.release() }
    }

    fun beepShort() {
        toneGen.stopTone()
        toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
    }

    fun beepLong() {
        toneGen.stopTone()
        toneGen.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1000)
    }

    // ✅ NUEVO: empezamos en REST
    var phase by remember { mutableStateOf(Phase.REST) }
    var isRunning by remember { mutableStateOf(true) }

    var currentRound by remember { mutableStateOf(1) }
    var currentStation by remember { mutableStateOf(1) }

    // ✅ NUEVO: el contador inicial es restSeconds
    var remainingSeconds by remember { mutableStateOf(restSeconds) }

    // Timer + pitidos
    LaunchedEffect(isRunning) {
        while (isRunning && phase != Phase.FINISHED) {
            delay(1000)

            remainingSeconds -= 1

            if (remainingSeconds == 3 || remainingSeconds == 2 || remainingSeconds == 1) {
                beepShort()
            }
            if (remainingSeconds == 0) {
                beepLong()
            }

            if (remainingSeconds <= 0) {
                when (phase) {
                    Phase.REST -> {
                        // Rest terminado -> empieza entrenamiento (misma estación/round)
                        phase = Phase.TRAINING
                        remainingSeconds = trainingSeconds
                    }

                    Phase.TRAINING -> {
                        // Entrenamiento terminado -> si era el último, finalizamos; si no, avanzamos y descansamos
                        val isLastStation = currentStation == totalStations
                        val isLastRound = currentRound == totalRounds

                        if (isLastStation && isLastRound) {
                            phase = Phase.FINISHED
                            isRunning = false
                        } else {
                            // Avanzar estación/round
                            if (currentStation < totalStations) {
                                currentStation += 1
                            } else {
                                currentRound += 1
                                currentStation = 1
                            }

                            phase = Phase.REST
                            remainingSeconds = restSeconds
                        }
                    }

                    Phase.FINISHED -> Unit
                }
            }
        }
    }

    // Colores fuertes
    val redTraining = Color(0xFFE53935)
    val greenRest = Color(0xFF43A047)
    val yellowWarn = Color(0xFFFFEB3B)
    val darkText = Color(0xFF111111)
    val lightText = Color(0xFFFFFFFF)

    // ✅ Amarillo SOLO durante descanso
    // val isWarn = phase != Phase.FINISHED && remainingSeconds in 1..3
    val isWarn =
        phase == Phase.REST &&
                remainingSeconds in 1..3

    val bgColor = when {
        phase == Phase.FINISHED -> Color(0xFF101010)
        isWarn -> yellowWarn
        phase == Phase.TRAINING -> redTraining
        else -> greenRest
    }

    val fgColor = when {
        phase == Phase.FINISHED -> lightText
        isWarn -> darkText
        else -> lightText
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Round $currentRound/$totalRounds",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = fgColor
            )
            Text(
                "Station $currentStation/$totalStations",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = fgColor
            )
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val stateText = when (phase) {
                Phase.TRAINING -> "TRAINING"
                Phase.REST -> "REST"
                Phase.FINISHED -> "FINISHED"
            }

            Text(
                text = stateText,
                fontSize = 56.sp,
                fontWeight = FontWeight.Black,
                color = fgColor
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = when (phase) {
                    Phase.FINISHED -> "🎉"
                    else -> remainingSeconds.toString()
                },
                fontSize = 260.sp,
                fontWeight = FontWeight.Black,
                color = fgColor,
                lineHeight = 260.sp
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val pauseEnabled = phase != Phase.FINISHED
            Button(
                onClick = { isRunning = !isRunning },
                enabled = pauseEnabled,
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF000000).copy(alpha = 0.25f),
                    contentColor = fgColor
                )
            ) {
                Text(if (isRunning) "Pause" else "Resume", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onStop,
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = fgColor)
            ) {
                Text("Stop", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (phase == Phase.FINISHED) {
        AlertDialog(
            onDismissRequest = { /* no */ },
            confirmButton = { Button(onClick = onStop) { Text("Back to setup") } },
            title = { Text("Entrenamiento completado") },
            text = { Text("Has terminado $totalRounds rounds × $totalStations estaciones.") }
        )
    }
}

/**
 * Busca una Activity recorriendo ContextWrappers.
 */
private fun Context.findActivity(): ComponentActivity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is ComponentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
