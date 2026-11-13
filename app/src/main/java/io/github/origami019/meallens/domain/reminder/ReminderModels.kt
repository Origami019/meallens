package io.github.origami019.meallens.domain.reminder

import io.github.origami019.meallens.data.local.MealType

enum class ReminderType(
    val mealType: MealType,
    val label: String,
    val notificationText: String,
) {
    BREAKFAST(MealType.BREAKFAST, "早餐", "早餐时间到了，吃完记得记一笔。"),
    LUNCH(MealType.LUNCH, "午餐", "午餐时间到了，别让今天的记录断档。"),
    DINNER(MealType.DINNER, "晚餐", "晚餐时间到了，吃完顺手记下来。"),
}

data class ReminderTime(val hour: Int = 8, val minute: Int = 0) {
    init {
        require(hour in 0..23) { "hour must be 0..23" }
        require(minute in 0..59) { "minute must be 0..59" }
    }

    fun formatted(): String = "%02d:%02d".format(hour, minute)
}

data class ReminderEntry(val enabled: Boolean = false, val time: ReminderTime = ReminderTime())

data class ReminderSettings(
    val breakfast: ReminderEntry = ReminderEntry(time = ReminderTime(8, 0)),
    val lunch: ReminderEntry = ReminderEntry(time = ReminderTime(12, 0)),
    val dinner: ReminderEntry = ReminderEntry(time = ReminderTime(18, 30)),
) {
    fun entry(type: ReminderType): ReminderEntry = when (type) {
        ReminderType.BREAKFAST -> breakfast
        ReminderType.LUNCH -> lunch
        ReminderType.DINNER -> dinner
    }

    fun withEntry(type: ReminderType, entry: ReminderEntry): ReminderSettings = when (type) {
        ReminderType.BREAKFAST -> copy(breakfast = entry)
        ReminderType.LUNCH -> copy(lunch = entry)
        ReminderType.DINNER -> copy(dinner = entry)
    }
}
