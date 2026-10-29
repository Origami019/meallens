package io.github.origami019.meallens.data.local

enum class Sex { FEMALE, MALE }

enum class ActivityLevel { SEDENTARY, LIGHT, MODERATE, ACTIVE, VERY_ACTIVE }

enum class Pace { GENTLE, STANDARD, FAST }

enum class MealType { BREAKFAST, LUNCH, DINNER, SNACK }

enum class DiningMode { OUTSIDE, HOME_COOK }

enum class EntrySource { PHOTO, MANUAL, PLAN, BARCODE }

enum class EntryStatus { DRAFT, ANALYZING, NEEDS_REVIEW, CONFIRMED, FAILED }

enum class PlanSource { AI, OFFLINE }

enum class AiProvider { QWEN, DEEPSEEK }

enum class AiRole { VISION, PLAN, REVIEW, TEST }
