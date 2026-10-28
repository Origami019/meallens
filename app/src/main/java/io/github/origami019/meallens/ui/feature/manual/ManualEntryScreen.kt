package io.github.origami019.meallens.ui.feature.manual

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.origami019.meallens.R
import io.github.origami019.meallens.data.local.MealType

@Composable
fun ManualEntryRoute(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: ManualEntryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    if (state.isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
            Text(
                text = stringResource(
                    if (state.isEditing) R.string.manual_edit_title else R.string.manual_title,
                ),
                style = MaterialTheme.typography.headlineMedium,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.manual_meal_type),
            style = MaterialTheme.typography.titleMedium,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MealType.entries.forEach { type ->
                FilterChip(
                    selected = state.mealType == type,
                    onClick = { viewModel.onMealTypeChange(type) },
                    label = { Text(mealTypeLabel(type)) },
                )
            }
        }

        if (!state.isEditing && state.recentMeals.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.manual_recent),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.recentMeals.forEach { recent ->
                    AssistChip(
                        onClick = { viewModel.applyRecent(recent) },
                        label = {
                            Text("${recent.title} · ${recent.kcal} kcal")
                        },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = state.title,
            onValueChange = viewModel::onTitleChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.manual_food_name)) },
            placeholder = { Text(stringResource(R.string.manual_food_name_hint)) },
            singleLine = true,
            enabled = !state.isSaving,
        )

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = state.kcalText,
            onValueChange = viewModel::onKcalChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.manual_kcal)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            enabled = !state.isSaving,
        )

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.manual_optional),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MacroField(
                value = state.proteinText,
                onValueChange = viewModel::onProteinChange,
                label = stringResource(R.string.manual_protein),
                modifier = Modifier.weight(1f),
                enabled = !state.isSaving,
            )
            MacroField(
                value = state.fatText,
                onValueChange = viewModel::onFatChange,
                label = stringResource(R.string.manual_fat),
                modifier = Modifier.weight(1f),
                enabled = !state.isSaving,
            )
            MacroField(
                value = state.carbText,
                onValueChange = viewModel::onCarbChange,
                label = stringResource(R.string.manual_carb),
                modifier = Modifier.weight(1f),
                enabled = !state.isSaving,
            )
        }

        state.error?.let { error ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(
                    when (error) {
                        ManualEntryError.REQUIRED -> R.string.manual_required
                        ManualEntryError.NUMBER -> R.string.manual_number_error
                        ManualEntryError.NOT_FOUND -> R.string.manual_not_found
                        ManualEntryError.SAVE_FAILED -> R.string.manual_save_failed
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = { viewModel.save(onSaved) },
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.height(18.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = stringResource(R.string.manual_saving),
                    modifier = Modifier.padding(start = 8.dp),
                )
            } else {
                Text(stringResource(R.string.manual_save))
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun MacroField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        enabled = enabled,
    )
}

@Composable
private fun mealTypeLabel(type: MealType): String = stringResource(
    when (type) {
        MealType.BREAKFAST -> R.string.meal_breakfast
        MealType.LUNCH -> R.string.meal_lunch
        MealType.DINNER -> R.string.meal_dinner
        MealType.SNACK -> R.string.meal_snack
    },
)
