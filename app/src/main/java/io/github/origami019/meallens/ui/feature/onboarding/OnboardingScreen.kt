package io.github.origami019.meallens.ui.feature.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Chair
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Female
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Height
import androidx.compose.material.icons.outlined.Hiking
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.Male
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.NoFood
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SoupKitchen
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.TakeoutDining
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.origami019.meallens.data.local.ActivityLevel
import io.github.origami019.meallens.data.local.DiningMode
import io.github.origami019.meallens.data.local.Pace
import io.github.origami019.meallens.data.local.Sex
import io.github.origami019.meallens.domain.nutrition.NutritionResult
import io.github.origami019.meallens.domain.nutrition.NutritionWarning
import java.util.Locale
import kotlin.math.roundToInt

private val commonAllergens = listOf("花生", "坚果", "海鲜", "乳制品", "鸡蛋", "麸质", "香菜")
private val prepOptions = listOf(15, 30, 45, 60)

@Composable
fun OnboardingRoute(
    onBack: () -> Unit,
    onDone: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    state.result?.let { result ->
        OnboardingResultScreen(result = result, onDone = onDone)
        return
    }

    if (state.isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        return
    }

    OnboardingScreen(
        state = state,
        onBack = {
            if (state.step == 0) onBack() else viewModel.back()
        },
        onNext = viewModel::next,
        onSex = viewModel::onSexChange,
        onBirthYear = viewModel::onBirthYearChange,
        onHeight = viewModel::onHeightChange,
        onCurrentWeight = viewModel::onCurrentWeightChange,
        onWaist = viewModel::onWaistChange,
        onHip = viewModel::onHipChange,
        onChest = viewModel::onChestChange,
        onBodyFat = viewModel::onBodyFatChange,
        onTargetWeight = viewModel::onTargetWeightChange,
        onPace = viewModel::onPaceChange,
        onActivity = viewModel::onActivityChange,
        onAllergy = viewModel::toggleAllergy,
        onDislikes = viewModel::onDislikesChange,
        onDining = viewModel::onDiningModeChange,
        onPrep = viewModel::onMaxPrepChange,
        onSkill = viewModel::onCookingSkillChange,
    )
}

@Composable
private fun OnboardingScreen(
    state: OnboardingUiState,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSex: (Sex) -> Unit,
    onBirthYear: (String) -> Unit,
    onHeight: (String) -> Unit,
    onCurrentWeight: (String) -> Unit,
    onWaist: (String) -> Unit,
    onHip: (String) -> Unit,
    onChest: (String) -> Unit,
    onBodyFat: (String) -> Unit,
    onTargetWeight: (String) -> Unit,
    onPace: (Pace) -> Unit,
    onActivity: (ActivityLevel) -> Unit,
    onAllergy: (String) -> Unit,
    onDislikes: (String) -> Unit,
    onDining: (DiningMode) -> Unit,
    onPrep: (Int) -> Unit,
    onSkill: (String) -> Unit,
) {
    Scaffold(
        topBar = {
            OnboardingTopBar(
                step = state.step,
                isEditing = state.isEditing,
                onBack = onBack,
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                ) {
                    state.error?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Button(
                        onClick = onNext,
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Text(
                            if (state.step == 6) {
                                if (state.isSaving) "计算中…" else "完成并计算"
                            } else {
                                "继续"
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state.step) {
                0 -> StepIdentity(state, onSex, onBirthYear)
                1 -> StepBody(state, onHeight, onCurrentWeight)
                2 -> StepMeasurements(state, onWaist, onHip, onChest, onBodyFat)
                3 -> StepGoal(state, onTargetWeight, onPace)
                4 -> StepActivity(state, onActivity)
                5 -> StepFood(state, onAllergy, onDislikes)
                else -> StepDining(state, onDining, onPrep, onSkill)
            }
        }
    }
}

@Composable
private fun OnboardingTopBar(
    step: Int,
    isEditing: Boolean,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, top = 4.dp, end = 24.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                )
            }
            Text(
                text = if (isEditing) "编辑减脂档案" else "建立减脂档案",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "${step + 1} / 7",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        LinearProgressIndicator(
            progress = { (step + 1) / 7f },
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp)
                .height(4.dp),
        )
    }
}

@Composable
private fun StepIdentity(
    state: OnboardingUiState,
    onSex: (Sex) -> Unit,
    onBirthYear: (String) -> Unit,
) {
    StepHeader(
        icon = Icons.Outlined.Person,
        title = "先认识一下你",
        subtitle = "性别和年龄用于估算基础代谢，不会上传。",
    )
    Text("生理性别", style = MaterialTheme.typography.titleMedium)
    Text(
        text = "用于估算基础代谢，不代表性别认同。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SexOption(
            label = "女性",
            icon = Icons.Outlined.Female,
            selected = state.sex == Sex.FEMALE,
            onClick = { onSex(Sex.FEMALE) },
            modifier = Modifier.weight(1f),
        )
        SexOption(
            label = "男性",
            icon = Icons.Outlined.Male,
            selected = state.sex == Sex.MALE,
            onClick = { onSex(Sex.MALE) },
            modifier = Modifier.weight(1f),
        )
    }
    OutlinedTextField(
        value = state.birthYear,
        onValueChange = onBirthYear,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("出生年份") },
        placeholder = { Text("例如 1998") },
        isError = state.fieldErrors[OnboardingField.BIRTH_YEAR] != null,
        supportingText = state.fieldErrors[OnboardingField.BIRTH_YEAR]?.let { message ->
            { Text(message) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
    )
    val age = state.birthYear.toIntOrNull()?.let { java.time.LocalDate.now().year - it }
    if (age != null) {
        Text(
            text = "当前年龄：$age 岁",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StepBody(
    state: OnboardingUiState,
    onHeight: (String) -> Unit,
    onCurrentWeight: (String) -> Unit,
) {
    StepHeader(
        icon = Icons.Outlined.MonitorWeight,
        title = "你的身体数据",
        subtitle = "先用公制单位；后续可以在设置里调整。",
    )
    OutlinedTextField(
        value = state.heightCm,
        onValueChange = onHeight,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("身高（cm）") },
        placeholder = { Text("例如 175") },
        leadingIcon = {
            Icon(Icons.Outlined.Height, contentDescription = null)
        },
        isError = state.fieldErrors[OnboardingField.HEIGHT] != null,
        supportingText = state.fieldErrors[OnboardingField.HEIGHT]?.let { message ->
            { Text(message) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
    )
    OutlinedTextField(
        value = state.currentWeightKg,
        onValueChange = onCurrentWeight,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("当前体重（kg）") },
        placeholder = { Text("例如 70.0") },
        leadingIcon = {
            Icon(Icons.Outlined.MonitorWeight, contentDescription = null)
        },
        isError = state.fieldErrors[OnboardingField.WEIGHT] != null,
        supportingText = state.fieldErrors[OnboardingField.WEIGHT]?.let { message ->
            { Text(message) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
    )
    val height = state.heightCm.toDoubleOrNull()
    val weight = state.currentWeightKg.toDoubleOrNull()
    if (height != null && weight != null && height > 0) {
        val bmi = weight / ((height / 100) * (height / 100))
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "当前 BMI",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = String.format(Locale.US, "%.1f", bmi),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun StepMeasurements(
    state: OnboardingUiState,
    onWaist: (String) -> Unit,
    onHip: (String) -> Unit,
    onChest: (String) -> Unit,
    onBodyFat: (String) -> Unit,
) {
    StepHeader(
        icon = Icons.Outlined.Straighten,
        title = "补充围度（选填）",
        subtitle = "有体脂秤更好；没有可以跳过，不影响热量计算。",
    )
    Text(
        text = "四项都可以留空，直接继续即可。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
        value = state.waistCm,
        onValueChange = onWaist,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("腰围（cm，选填）") },
        placeholder = { Text("例如 80") },
        leadingIcon = {
            Icon(Icons.Outlined.Straighten, contentDescription = null)
        },
        isError = state.fieldErrors[OnboardingField.WAIST] != null,
        supportingText = state.fieldErrors[OnboardingField.WAIST]?.let { message ->
            { Text(message) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
    )
    OutlinedTextField(
        value = state.hipCm,
        onValueChange = onHip,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("臀围（cm，选填）") },
        placeholder = { Text("例如 95") },
        leadingIcon = {
            Icon(Icons.Outlined.Straighten, contentDescription = null)
        },
        isError = state.fieldErrors[OnboardingField.HIP] != null,
        supportingText = state.fieldErrors[OnboardingField.HIP]?.let { message ->
            { Text(message) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
    )
    OutlinedTextField(
        value = state.chestCm,
        onValueChange = onChest,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("胸围（cm，选填）") },
        placeholder = { Text("例如 90") },
        leadingIcon = {
            Icon(Icons.Outlined.Straighten, contentDescription = null)
        },
        isError = state.fieldErrors[OnboardingField.CHEST] != null,
        supportingText = state.fieldErrors[OnboardingField.CHEST]?.let { message ->
            { Text(message) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
    )
    OutlinedTextField(
        value = state.bodyFatPct,
        onValueChange = onBodyFat,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("体脂率（%，选填）") },
        placeholder = { Text("例如 20") },
        leadingIcon = {
            Icon(Icons.Outlined.MonitorWeight, contentDescription = null)
        },
        isError = state.fieldErrors[OnboardingField.BODY_FAT] != null,
        supportingText = state.fieldErrors[OnboardingField.BODY_FAT]?.let { message ->
            { Text(message) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
    )
    Text(
        text = "体脂率来自体脂秤时，会优先用 Katch-McArdle 估算 BMR；不填则用身高体重公式。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "怎么量更准",
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "腰围：肋骨下缘和髂骨上缘中点，呼气末量。\n" +
                    "臀围：臀部最宽处。\n" +
                    "胸围：胸部最丰满处。\n" +
                    "软尺贴皮肤但不勒肉，早上、同一位置量两次取平均。",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun StepGoal(
    state: OnboardingUiState,
    onTargetWeight: (String) -> Unit,
    onPace: (Pace) -> Unit,
) {
    StepHeader(
        icon = Icons.Outlined.Flag,
        title = "你想减到多少",
        subtitle = "目标 BMI 需要不低于 18.5；节奏越温和，越容易坚持。",
    )
    OutlinedTextField(
        value = state.targetWeightKg,
        onValueChange = onTargetWeight,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("目标体重（kg）") },
        placeholder = { Text("例如 65.0") },
        leadingIcon = {
            Icon(Icons.Outlined.Flag, contentDescription = null)
        },
        isError = state.fieldErrors[OnboardingField.TARGET_WEIGHT] != null,
        supportingText = state.fieldErrors[OnboardingField.TARGET_WEIGHT]?.let { message ->
            { Text(message) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
    )
    val height = state.heightCm.toDoubleOrNull()
    val target = state.targetWeightKg.toDoubleOrNull()
    if (height != null && target != null && height > 0) {
        val targetBmi = target / ((height / 100) * (height / 100))
        Text(
            text = "目标 BMI " + String.format(Locale.US, "%.1f", targetBmi),
            style = MaterialTheme.typography.bodyMedium,
            color = if (targetBmi < 18.5) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
    Text("减脂节奏", style = MaterialTheme.typography.titleMedium)
    PaceOption(
        title = "温和",
        subtitle = "每天约 300 kcal 缺口，适合第一次减脂",
        icon = Icons.Outlined.Eco,
        selected = state.pace == Pace.GENTLE,
        onClick = { onPace(Pace.GENTLE) },
    )
    PaceOption(
        title = "标准",
        subtitle = "每天约 500 kcal 缺口，平衡速度和坚持",
        icon = Icons.Outlined.Speed,
        selected = state.pace == Pace.STANDARD,
        onClick = { onPace(Pace.STANDARD) },
    )
    PaceOption(
        title = "积极",
        subtitle = "每天约 700 kcal 缺口，适合有经验的人",
        icon = Icons.Outlined.Bolt,
        selected = state.pace == Pace.FAST,
        onClick = { onPace(Pace.FAST) },
    )
}

@Composable
private fun StepActivity(
    state: OnboardingUiState,
    onActivity: (ActivityLevel) -> Unit,
) {
    StepHeader(
        icon = Icons.AutoMirrored.Outlined.DirectionsRun,
        title = "平时活动多少",
        subtitle = "选最接近你最近一个月的情况，不用按最好的一天算。",
    )
    ActivityOption(
        title = "久坐",
        subtitle = "办公/学习为主，几乎不运动",
        icon = Icons.Outlined.Chair,
        selected = state.activityLevel == ActivityLevel.SEDENTARY,
        onClick = { onActivity(ActivityLevel.SEDENTARY) },
    )
    ActivityOption(
        title = "轻度活动",
        subtitle = "每周 1–2 次轻运动或散步",
        icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
        selected = state.activityLevel == ActivityLevel.LIGHT,
        onClick = { onActivity(ActivityLevel.LIGHT) },
    )
    ActivityOption(
        title = "中等活动",
        subtitle = "每周 3–4 次运动",
        icon = Icons.AutoMirrored.Outlined.DirectionsRun,
        selected = state.activityLevel == ActivityLevel.MODERATE,
        onClick = { onActivity(ActivityLevel.MODERATE) },
    )
    ActivityOption(
        title = "高活动",
        subtitle = "每周 5–6 次运动或体力工作",
        icon = Icons.Outlined.FitnessCenter,
        selected = state.activityLevel == ActivityLevel.ACTIVE,
        onClick = { onActivity(ActivityLevel.ACTIVE) },
    )
    ActivityOption(
        title = "很高",
        subtitle = "每天高强度训练或重体力工作",
        icon = Icons.Outlined.Hiking,
        selected = state.activityLevel == ActivityLevel.VERY_ACTIVE,
        onClick = { onActivity(ActivityLevel.VERY_ACTIVE) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepFood(
    state: OnboardingUiState,
    onAllergy: (String) -> Unit,
    onDislikes: (String) -> Unit,
) {
    StepHeader(
        icon = Icons.Outlined.NoFood,
        title = "有什么不吃",
        subtitle = "这些只用于生成餐单时避开，不会作为医疗建议。",
    )
    Text("过敏 / 必须避开", style = MaterialTheme.typography.titleMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        commonAllergens.forEach { allergen ->
            FilterChip(
                selected = allergen in state.allergies,
                onClick = { onAllergy(allergen) },
                label = { Text(allergen) },
            )
        }
    }
    OutlinedTextField(
        value = state.dislikes,
        onValueChange = onDislikes,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("不爱吃 / 不想吃") },
        placeholder = { Text("例如：香菜、肥肉、苦瓜（用逗号分隔）") },
        minLines = 2,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepDining(
    state: OnboardingUiState,
    onDining: (DiningMode) -> Unit,
    onPrep: (Int) -> Unit,
    onSkill: (String) -> Unit,
) {
    StepHeader(
        icon = Icons.Outlined.Restaurant,
        title = "你平时怎么吃",
        subtitle = "外食和做饭会决定餐单形式；过敏和忌口仍然生效。",
    )
    SelectableOption(
        title = "外食",
        subtitle = "外卖 / 食堂，按点单和选菜建议来",
        icon = Icons.Outlined.TakeoutDining,
        selected = state.diningMode == DiningMode.OUTSIDE,
        onClick = { onDining(DiningMode.OUTSIDE) },
    )
    SelectableOption(
        title = "自己做",
        subtitle = "买菜 / 下厨，按菜谱和备餐时间来",
        icon = Icons.Outlined.SoupKitchen,
        selected = state.diningMode == DiningMode.HOME_COOK,
        onClick = { onDining(DiningMode.HOME_COOK) },
    )

    if (state.diningMode == DiningMode.HOME_COOK) {
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text("每餐最多准备多久", style = MaterialTheme.typography.titleMedium)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                prepOptions.take(2).forEach { minutes ->
                    FilterChip(
                        selected = state.maxPrepMin == minutes,
                        onClick = { onPrep(minutes) },
                        label = { Text("$minutes 分钟") },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                prepOptions.drop(2).forEach { minutes ->
                    FilterChip(
                        selected = state.maxPrepMin == minutes,
                        onClick = { onPrep(minutes) },
                        label = { Text("$minutes 分钟") },
                    )
                }
            }
        }
        Text("厨艺水平", style = MaterialTheme.typography.titleMedium)
        Text(
            text = "选最接近自己的；不会限制记录热量。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("BEGINNER" to "新手", "INTERMEDIATE" to "一般", "ADVANCED" to "熟练")
                .forEach { (value, label) ->
                    FilterChip(
                        selected = state.cookingSkill == value,
                        onClick = { onSkill(value) },
                        label = { Text(label) },
                    )
                }
        }
    } else {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "外食也能用：后续餐单会优先给点单组合、食堂选菜和份量建议。",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    SummaryCard(state)
}

@Composable
private fun SummaryCard(state: OnboardingUiState) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "档案摘要",
                style = MaterialTheme.typography.titleMedium,
            )
            HorizontalDivider()
            SummaryRow("生理性别", if (state.sex == Sex.FEMALE) "女性" else "男性")
            SummaryRow(
                "身高 / 体重",
                "${state.heightCm.ifBlank { "-" }} cm · ${state.currentWeightKg.ifBlank { "-" }} kg",
            )
            val measurements = buildList {
                if (state.waistCm.isNotBlank()) add("腰 ${state.waistCm}")
                if (state.hipCm.isNotBlank()) add("臀 ${state.hipCm}")
                if (state.chestCm.isNotBlank()) add("胸 ${state.chestCm}")
            }
            if (measurements.isNotEmpty()) {
                SummaryRow("围度（cm）", measurements.joinToString(" · "))
            }
            if (state.bodyFatPct.isNotBlank()) {
                SummaryRow("体脂率", "${state.bodyFatPct}%")
            }
            SummaryRow("目标体重", "${state.targetWeightKg.ifBlank { "-" }} kg")
            SummaryRow(
                "节奏",
                when (state.pace) {
                    Pace.GENTLE -> "温和"
                    Pace.STANDARD -> "标准"
                    Pace.FAST -> "积极"
                },
            )
            SummaryRow(
                "活动量",
                when (state.activityLevel) {
                    ActivityLevel.SEDENTARY -> "久坐"
                    ActivityLevel.LIGHT -> "轻度"
                    ActivityLevel.MODERATE -> "中等"
                    ActivityLevel.ACTIVE -> "高"
                    ActivityLevel.VERY_ACTIVE -> "很高"
                },
            )
            SummaryRow(
                "饮食方式",
                if (state.diningMode == DiningMode.OUTSIDE) "外食（外卖/食堂）" else "自己做",
            )
            if (state.diningMode == DiningMode.HOME_COOK) {
                SummaryRow("每餐准备", "${state.maxPrepMin} 分钟")
                SummaryRow(
                    "厨艺",
                    when (state.cookingSkill) {
                        "INTERMEDIATE" -> "一般"
                        "ADVANCED" -> "熟练"
                        else -> "新手"
                    },
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun OnboardingResultScreen(
    result: NutritionResult.Success,
    onDone: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "你的减脂目标",
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = "这是按你刚才的档案估算的起点，之后可以随时调整。",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "${result.targetKcal}",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text("kcal / 天", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "预计每周 ${String.format(Locale.US, "%.2f", result.rateKgPerWeek)} kg · 约 ${result.weeksToGoal} 周",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        if (NutritionWarning.TARGET_RAISED_TO_FLOOR in result.warnings) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                ),
            ) {
                Text(
                    text = "已按安全下限调整目标；实际速度会比所选节奏慢一些。",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryRow("BMR", "${result.bmr.roundToInt()} kcal")
                SummaryRow("TDEE", "${result.tdee.roundToInt()} kcal")
                SummaryRow(
                    "宏量",
                    "蛋白 ${result.proteinG}g · 脂肪 ${result.fatG}g · 碳水 ${result.carbG}g",
                )
                SummaryRow("纤维", "${result.fiberG} g")
                HorizontalDivider()
                Text(
                    text = "三餐热量",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf("早餐", "午餐", "晚餐").forEachIndexed { index, label ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                            Text(
                                "${result.mealKcal[index]} kcal",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }
        }
        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text("开始使用")
        }
        Text(
            text = "热量与营养为估算值，不构成医疗或营养建议。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StepHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(23.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.headlineMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SexOption(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            },
        ),
        border = if (selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(36.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = label, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun PaceOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    SelectableOption(
        title = title,
        subtitle = subtitle,
        icon = icon,
        selected = selected,
        onClick = onClick,
    )
}

@Composable
private fun ActivityOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    SelectableOption(
        title = title,
        subtitle = subtitle,
        icon = icon,
        selected = selected,
        onClick = onClick,
    )
}

@Composable
private fun SelectableOption(
    title: String,
    subtitle: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            },
        ),
        border = if (selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            RadioButton(selected = selected, onClick = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
