package io.github.origami019.meallens.domain.plan

import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.UserProfileEntity

/** 离线示例计划来源；测试可替换为内存实现。 */
fun interface StarterPlanSource {
    fun forDate(
        date: String,
        target: DailyTargetEntity,
        profile: UserProfileEntity?,
    ): PlanDay?
}
