package io.github.origami019.meallens.ui.feature.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.origami019.meallens.data.local.MealPlanEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.PlanSource
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.json.JSONArray

@Composable
fun PlanRoute(
    onOpenProfile: () -> Unit,
    viewModel: PlanViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbar) {
        val message = state.snackbar ?: return@LaunchedEffect
        val action = if (state.undoPlanId != null) "撤销" else null
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = action,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoAdopt()
        viewModel.consumeSnackbar()
    }

    LaunchedEffect(Unit) {
        viewModel.refreshIfOffline()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PlanScreen(
            state = state,
            onPreviousDay = { viewModel.shiftDate(-1) },
            onNextDay = { viewModel.shiftDate(1) },
            onToday = viewModel::goToday,
            onSelectMeal = viewModel::selectMeal,
            onRefresh = viewModel::requestRefresh,
            onSwap = viewModel::swap,
            onPrevious = viewModel::showPrevious,
            onNext = viewModel::showNext,
            onDetail = viewModel::showDetail,
            onAdopt = viewModel::requestAdopt,
            onUndo = { planId, entryId ->
                if (state.undoPlanId == planId && state.undoEntryId == entryId) {
                    viewModel.undoAdopt()
                } else {
                    viewModel.undoAdopt(planId, entryId)
                }
            },
            onRetry = { viewModel.load() },
            onOpenProfile = onOpenProfile,
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp, start = 16.dp, end = 16.dp),
        )
    }

    state.detail?.let { plan ->
        MealDetailSheet(plan = plan, onDismiss = viewModel::dismissDetail)
    }

    state.pendingAdopt?.let { plan ->
        val replacing = state.adoptedFor(plan.mealType)?.takeIf { it.id != plan.id }
        AlertDialog(
            onDismissRequest = viewModel::dismissAdopt,
            title = { Text(if (replacing != null) "替换已记录方案？" else "记录这一餐？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (replacing != null) {
                        Text("这会把「${replacing.title}」替换为「${plan.title}」，今日的旧记录会被删除。")
                    } else {
                        Text("会写入今日的${mealLabel(plan.mealType)}记录。")
                    }
                    Text(
                        "${plan.title} · ${plan.kcal} kcal",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (replacing != null) "替换后可以点提示里的撤销恢复旧记录。" else "保存后如果反悔，可以点提示里的撤销。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(onClick = viewModel::confirmAdopt) {
                    Text(if (replacing != null) "替换记录" else "记录到今日")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissAdopt) { Text("取消") }
            },
        )
    }

    if (state.showRegenerateConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::dismissRegenerate,
            title = { Text("重新生成三餐？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("会再调用一次 AI（如果已配置 Key），可能产生费用。")
                    Text("未记录的三餐会被覆盖；已经记录的那一餐会保留。")
                    Text(
                        "当前来源：${if (state.source == PlanSource.OFFLINE) "本地示例" else "AI 生成"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(onClick = viewModel::confirmRegenerate) {
                    Text("确认重新生成")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissRegenerate) { Text("取消") }
            },
        )
    }
}

@Composable
internal fun PlanScreen(
    state: PlanUiState,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onToday: () -> Unit,
    onSelectMeal: (MealType?) -> Unit,
    onRefresh: () -> Unit,
    onSwap: (MealType) -> Unit,
    onPrevious: (MealType) -> Unit,
    onNext: (MealType) -> Unit,
    onDetail: (MealPlanEntity) -> Unit,
    onAdopt: (MealPlanEntity) -> Unit,
    onUndo: (Long, String) -> Unit,
    onRetry: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            DateHeader(
                date = state.date,
                onPreviousDay = onPreviousDay,
                onNextDay = onNextDay,
                onToday = onToday,
                onRefresh = onRefresh,
                isRefreshing = state.isGenerating,
            )
        }
        item {
            PlanSummary(state = state, onOpenProfile = onOpenProfile)
        }
        item {
            MealFilter(selected = state.selectedMeal, onSelect = onSelectMeal)
        }

        when {
            state.isLoading -> item { LoadingCard() }
            state.error != null -> item {
                ErrorCard(
                    message = state.error,
                    onRetry = onRetry,
                    onOpenProfile = onOpenProfile,
                )
            }
            state.plans.isEmpty() -> item {
                EmptyCard(onRefresh = onRefresh)
            }
            else -> items(state.visibleMeals, key = { it.name }) { mealType ->
                val option = state.visibleOption(mealType)
                if (option == null) {
                    MissingMealCard(mealType)
                } else {
                    MealCard(
                        mealType = mealType,
                        plan = option,
                        optionCount = state.optionsFor(mealType).size,
                        canShowPrevious = state.canShowPrevious(mealType),
                        canShowNext = state.canShowNext(mealType),
                        adopted = state.adoptedFor(mealType),
                        onSwap = { onSwap(mealType) },
                        onPrevious = { onPrevious(mealType) },
                        onNext = { onNext(mealType) },
                        onDetail = { onDetail(option) },
                        onAdopt = { onAdopt(option) },
                        onUndo = onUndo,
                    )
                }
            }
        }

        item {
            Text(
                "餐单是估算值；如果份量、用油或食材不同，实际热量会变化。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 96.dp),
            )
        }
    }
}

@Composable
private fun DateHeader(
    date: String,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onToday: () -> Unit,
    onRefresh: () -> Unit,
    isRefreshing: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "三餐",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPreviousDay) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "前一天")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dateTitle(date),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = weekdayLabel(date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onNextDay) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "后一天")
            }
            IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                Icon(Icons.Outlined.Refresh, contentDescription = "重新生成")
            }
        }
        if (date != LocalDate.now().toString()) {
            TextButton(onClick = onToday) { Text("回到今天") }
        }
    }
}

@Composable
private fun PlanSummary(
    state: PlanUiState,
    onOpenProfile: () -> Unit,
) {
    val sourceLabel = when (state.source) {
        PlanSource.AI -> "AI 生成"
        PlanSource.OFFLINE -> "本地示例"
        null -> "待生成"
    }
    val sourceColor = if (state.source == PlanSource.OFFLINE) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Restaurant,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text("今日餐单", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                AssistChip(onClick = onOpenProfile, label = { Text(sourceLabel) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                SummaryValue(
                    label = "目标",
                    value = state.target?.let { "${it.kcalTarget} kcal" } ?: "--",
                )
                SummaryValue(
                    label = "蛋白",
                    value = state.target?.let { "${it.proteinG} g" } ?: "--",
                )
                SummaryValue(
                    label = "方案",
                    value = "${state.plans.size} 个",
                )
            }
            if (state.isGenerating) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        "正在重新生成…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.source == PlanSource.OFFLINE) {
                Text(
                    "当前是离线示例。若已配置 Key，点右上角刷新重试；未配置则到「我的 → AI 模型」配置后，下次打开三餐会自动重新规划。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (state.source == PlanSource.AI) {
                Text(
                    "根据你的档案、目标和过敏信息生成；每餐可以换一个方案。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SummaryValue(label: String, value: String) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MealFilter(selected: MealType?, onSelect: (MealType?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text("全部") },
        )
        listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER).forEach { type ->
            FilterChip(
                selected = selected == type,
                onClick = { onSelect(type) },
                label = { Text(mealLabel(type)) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealCard(
    mealType: MealType,
    plan: MealPlanEntity,
    optionCount: Int,
    canShowPrevious: Boolean,
    canShowNext: Boolean,
    adopted: MealPlanEntity?,
    onSwap: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDetail: () -> Unit,
    onAdopt: () -> Unit,
    onUndo: (Long, String) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val currentAdopted = adopted?.id == plan.id
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    mealLabel(mealType),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (currentAdopted) {
                    AssistChip(
                        onClick = {},
                        label = { Text("已记录") },
                        leadingIcon = {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                    )
                }
            }

            Text(plan.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "${plan.kcal} kcal",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text("蛋白 ${plan.proteinG.oneDecimal()}g", style = MaterialTheme.typography.bodyMedium)
                Text("脂肪 ${plan.fatG.oneDecimal()}g", style = MaterialTheme.typography.bodyMedium)
                Text("碳水 ${plan.carbG.oneDecimal()}g", style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                "出餐约 ${plan.prepMin} 分钟 · ${plan.why}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (plan.proteinG < 20.0) {
                Text(
                    "蛋白质偏低，可以加一个鸡蛋或一杯牛奶。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (optionCount > 1) {
                    OutlinedButton(onClick = onSwap) { Text("换一换") }
                }
                OutlinedButton(
                    onClick = onPrevious,
                    enabled = canShowPrevious,
                ) {
                    Text("看上一个")
                }
                OutlinedButton(
                    onClick = onNext,
                    enabled = canShowNext,
                ) {
                    Text("看下一个")
                }
                TextButton(onClick = onDetail) { Text("看食材") }
                if (currentAdopted && adopted?.adoptedEntryId != null) {
                    TextButton(onClick = {
                        adopted.adoptedEntryId?.let { entryId -> onUndo(adopted.id, entryId) }
                    }) {
                        Text("撤销")
                    }
                } else {
                    Button(onClick = onAdopt) { Text("就吃这个") }
                }
            }
        }
    }
}

@Composable
private fun MissingMealCard(mealType: MealType) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Text(
            "${mealLabel(mealType)}暂时没有方案，点右上角重新生成。",
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun LoadingCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp))
        Spacer(Modifier.size(10.dp))
        Text("正在准备三餐…")
    }
}

@Composable
private fun ErrorCard(
    message: String,
    onRetry: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRetry) { Text("重试") }
                if (message.contains("档案")) {
                    Button(onClick = onOpenProfile) { Text("填写减脂档案") }
                }
            }
        }
    }
}

@Composable
private fun EmptyCard(onRefresh: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Outlined.Restaurant, contentDescription = null, modifier = Modifier.size(36.dp))
            Text("还没有生成今天的餐单")
            Button(onClick = onRefresh) { Text("生成三餐") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MealDetailSheet(plan: MealPlanEntity, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(plan.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "${plan.kcal} kcal · 出餐约 ${plan.prepMin} 分钟 · ${plan.proteinG.oneDecimal()}g 蛋白",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()
            Text("食材", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            val ingredients = remember(plan.id) { parseIngredients(plan.ingredientsJson) }
            if (ingredients.isEmpty()) {
                Text("按方案份量准备即可。", style = MaterialTheme.typography.bodyMedium)
            } else {
                ingredients.forEach { (name, grams) ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(name, modifier = Modifier.weight(1f))
                        Text("${grams}g", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text(
                "按上面的克数准备即可；营养数据会随品牌、用油和份量变化。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("知道了") }
        }
    }
}

private fun parseIngredients(json: String): List<Pair<String, Int>> = runCatching {
    val array = JSONArray(json)
    List(array.length()) { index ->
        val item = array.optJSONObject(index)
        val name = item?.optString("name").orEmpty()
        val grams = item?.optInt("grams", 0) ?: 0
        if (name.isBlank() || grams <= 0) null else name to grams
    }.filterNotNull()
}.getOrElse { emptyList() }

private fun mealLabel(type: MealType): String = when (type) {
    MealType.BREAKFAST -> "早餐"
    MealType.LUNCH -> "午餐"
    MealType.DINNER -> "晚餐"
    MealType.SNACK -> "加餐"
}

private fun dateTitle(date: String): String = runCatching {
    val parsed = LocalDate.parse(date)
    val prefix = if (parsed == LocalDate.now()) "今天 · " else ""
    prefix + parsed.format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))
}.getOrElse { date }

private fun weekdayLabel(date: String): String = runCatching {
    LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEEE", Locale.CHINA))
}.getOrElse { "" }

private fun Double.oneDecimal(): String = String.format(Locale.CHINA, "%.1f", this)
