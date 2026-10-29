package io.github.origami019.meallens.ui.feature.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.origami019.meallens.R
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.ui.components.CalorieRing
import io.github.origami019.meallens.ui.components.MacroBar
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayRoute(
    onAddMeal: () -> Unit,
    onEditMeal: (String) -> Unit,
    onOpenOnboarding: () -> Unit,
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    TodayScreen(
        state = state,
        onAddMeal = onAddMeal,
        onEditMeal = onEditMeal,
        onDeleteMeal = viewModel::deleteEntry,
        onOpenOnboarding = onOpenOnboarding,
    )
}

@Composable
private fun TodayScreen(
    state: TodayUiState,
    onAddMeal: () -> Unit,
    onEditMeal: (String) -> Unit,
    onDeleteMeal: (String) -> Unit,
    onOpenOnboarding: () -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<MealEntryEntity?>(null) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentPadding = PaddingValues(top = 24.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "今天 · ${formatDate(state.date)}",
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            item {
                if (state.targetKcal != null) {
                    SummaryCard(state)
                } else {
                    TargetMissingCard(
                        state = state,
                        onOpenOnboarding = onOpenOnboarding,
                    )
                }
            }

            item {
                Button(
                    onClick = onAddMeal,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(
                        text = stringResource(R.string.today_add_manual),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            if (state.entries.isEmpty()) {
                item { EmptyCard() }
            } else {
                item {
                    Text(
                        text = stringResource(R.string.today_entry_count, state.entries.size),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                items(items = state.entries, key = { it.id }) { entry ->
                    MealEntryRow(
                        entry = entry,
                        onEdit = { onEditMeal(entry.id) },
                        onDelete = { pendingDelete = entry },
                    )
                }
            }
        }

        pendingDelete?.let { entry ->
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text(stringResource(R.string.delete_title)) },
                text = { Text(stringResource(R.string.delete_body, entry.title)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDeleteMeal(entry.id)
                            pendingDelete = null
                        },
                    ) {
                        Text(stringResource(R.string.action_delete))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDelete = null }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun SummaryCard(state: TodayUiState) {
    val targetKcal = state.targetKcal ?: return
    val targetProtein = state.targetProteinG ?: 0
    val targetFat = state.targetFatG ?: 0
    val targetCarb = state.targetCarbG ?: 0

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CalorieRing(
                consumedKcal = state.totalKcal,
                targetKcal = targetKcal,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.today_target_source),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MacroBar(
                    label = stringResource(R.string.today_protein),
                    valueG = state.totalProtein,
                    targetG = targetProtein,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                MacroBar(
                    label = stringResource(R.string.today_fat),
                    valueG = state.totalFat,
                    targetG = targetFat,
                    color = MaterialTheme.colorScheme.secondary,
                )
                MacroBar(
                    label = stringResource(R.string.today_carb),
                    valueG = state.totalCarb,
                    targetG = targetCarb,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun TargetMissingCard(
    state: TodayUiState,
    onOpenOnboarding: () -> Unit,
) {
    val title = when {
        state.isLoading -> stringResource(R.string.today_target_loading)
        !state.hasProfile -> stringResource(R.string.today_no_profile_title)
        else -> stringResource(R.string.today_target_unavailable_title)
    }
    val body = when {
        state.isLoading -> "请稍候"
        !state.hasProfile -> stringResource(R.string.today_no_profile_body)
        else -> stringResource(R.string.today_target_unavailable_body)
    }
    val action = if (state.hasProfile) {
        stringResource(R.string.today_check_onboarding)
    } else {
        stringResource(R.string.today_open_onboarding)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Outlined.Restaurant,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!state.isLoading) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onOpenOnboarding) {
                    Text(action)
                }
            }
        }
    }
}

@Composable
private fun EmptyCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Outlined.Restaurant,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.today_empty_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.today_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MealEntryRow(
    entry: MealEntryEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${mealLabel(entry.mealType)} · ${formatTime(entry.eatenAt)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "蛋白 ${entry.proteinG.toInt()}g · 脂肪 ${entry.fatG.toInt()}g · 碳水 ${entry.carbG.toInt()}g",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${entry.kcal} kcal",
                    style = MaterialTheme.typography.titleMedium,
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.cd_delete_meal),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun mealLabel(type: MealType): String = stringResource(
    when (type) {
        MealType.BREAKFAST -> R.string.meal_breakfast
        MealType.LUNCH -> R.string.meal_lunch
        MealType.DINNER -> R.string.meal_dinner
        MealType.SNACK -> R.string.meal_snack
    },
)

private fun formatDate(date: String): String =
    LocalDate.parse(date).format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA))

private fun formatTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm"))
