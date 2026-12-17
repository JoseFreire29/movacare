package com.huaweirehab.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.huaweirehab.exercise.hand.HandLevel
import com.huaweirehab.exercise.hand.HandSessionResult
import com.huaweirehab.session.CloudSync
import com.huaweirehab.session.SessionRepository
import com.huaweirehab.session.SessionSummary
import com.huaweirehab.ui.exercises.ExercisesScreen
import com.huaweirehab.ui.hand.HandExerciseScreen
import com.huaweirehab.ui.history.HistoryScreen
import com.huaweirehab.ui.home.HomeScreen
import com.huaweirehab.ui.results.SessionResultsScreen
import com.huaweirehab.ui.theme.RehabTheme
import kotlinx.coroutines.launch

const val HAND_EXERCISE_NAME = "Oposición secuencial del pulgar"

enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Rounded.Home),
    EXERCISES("Ejercicios", Icons.Rounded.FitnessCenter),
    PROGRESS("Progreso", Icons.Rounded.Insights),
}

data class SessionConfig(val level: HandLevel, val targetReps: Int)

// Flujo a pantalla completa (sin menú lateral): ejercicio en vivo -> dashboard.
private sealed interface FullScreen {
    data class Live(val config: SessionConfig) : FullScreen
    data class Results(val result: HandSessionResult, val previous: SessionSummary?) : FullScreen
}

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val repository = remember { SessionRepository(context.applicationContext) }
    var history by remember { mutableStateOf(repository.load()) }

    // Sincronización con Huawei Cloud: al abrir la app y al terminar cada sesión.
    val cloud = remember { CloudSync(context.applicationContext, repository) }
    var cloudStatus by remember { mutableStateOf(cloud.status()) }
    val scope = rememberCoroutineScope()
    val syncNow = {
        if (cloud.configured && !cloudStatus.syncing) {
            cloudStatus = cloudStatus.copy(syncing = true)
            scope.launch {
                cloudStatus = cloud.syncPending()
                history = repository.load()
            }
        }
    }
    LaunchedEffect(Unit) { syncNow() }

    var tab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var level by rememberSaveable { mutableStateOf(HandLevel.FACIL) }
    var targetReps by rememberSaveable { mutableStateOf(10) }
    var fullScreen by remember { mutableStateOf<FullScreen?>(null) }

    val config = SessionConfig(level, targetReps)
    val startSession = { c: SessionConfig ->
        level = c.level
        targetReps = c.targetReps
        fullScreen = FullScreen.Live(c)
    }

    when (val fs = fullScreen) {
        is FullScreen.Live -> {
            BackHandler { fullScreen = null }
            HandExerciseScreen(
                config = fs.config,
                onClose = { fullScreen = null },
                onFinished = { result ->
                    val previous = history.firstOrNull { it.exercise == HAND_EXERCISE_NAME }
                    if (result.durationMs > 0) {
                        repository.add(SessionSummary.from(result, HAND_EXERCISE_NAME))
                        history = repository.load()
                        syncNow()
                    }
                    fullScreen = FullScreen.Results(result, previous)
                },
            )
        }

        is FullScreen.Results -> {
            BackHandler { fullScreen = null; tab = MainTab.HOME }
            SessionResultsScreen(
                result = fs.result,
                previous = fs.previous,
                onRepeat = { startSession(SessionConfig(fs.result.level, fs.result.targetReps)) },
                onDone = { fullScreen = null; tab = MainTab.HOME },
            )
        }

        null -> {
            if (tab != MainTab.HOME) BackHandler { tab = MainTab.HOME }
            MainShell(tab = tab, onTab = { tab = it }) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "tab",
                ) { current ->
                    when (current) {
                        MainTab.HOME -> HomeScreen(
                            history = history,
                            config = config,
                            onStart = { startSession(config) },
                            onConfigure = { tab = MainTab.EXERCISES },
                            onSeeProgress = { tab = MainTab.PROGRESS },
                            cloud = cloudStatus,
                            onSyncNow = { syncNow() },
                            onPatientName = { name ->
                                cloud.patientName = name
                                cloudStatus = cloud.status()
                                syncNow()
                            },
                        )

                        MainTab.EXERCISES -> ExercisesScreen(
                            level = level,
                            targetReps = targetReps,
                            onLevel = { level = it },
                            onTargetReps = { targetReps = it },
                            onStart = { startSession(config) },
                        )

                        MainTab.PROGRESS -> HistoryScreen(
                            history = history,
                            onClear = {
                                repository.clear()
                                history = emptyList()
                                cloudStatus = cloud.status()
                            },
                            onStart = { tab = MainTab.EXERCISES },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainShell(
    tab: MainTab,
    onTab: (MainTab) -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
    ) {
        NavigationRail(
            modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp),
            containerColor = MaterialTheme.colorScheme.background,
            header = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
                ) {
                    AppLogo()
                }
            },
        ) {
            Spacer(Modifier.weight(1f))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MainTab.entries.forEach { item ->
                    NavigationRailItem(
                        selected = item == tab,
                        onClick = { onTab(item) },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                            indicatorColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(56.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 8.dp, end = 8.dp, bottom = 8.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            content()
        }
    }
}

@Composable
fun AppLogo(size: Int = 48) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size / 3.5f).dp))
            .background(RehabTheme.colors.brandGradient),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.PanTool, contentDescription = "HuaweiRehab", tint = Color.White, modifier = Modifier.size((size * 0.5f).dp))
    }
}
