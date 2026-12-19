package com.gympro.app.presentation.screens.progress

import androidx.annotation.StringRes
import com.gympro.app.R
import com.gympro.app.domain.model.BmiCategory
import com.gympro.app.domain.model.ChartRange
import com.gympro.app.domain.model.GoalType
import com.gympro.app.domain.model.MeasurementChartGroup
import com.gympro.app.domain.model.MeasurementField
import com.gympro.app.domain.model.ReportSection
import com.gympro.app.domain.model.TimelineCategory

@StringRes
fun MeasurementField.labelRes(): Int = when (this) {
    MeasurementField.CHEST -> R.string.meas_chest
    MeasurementField.WAIST -> R.string.meas_waist
    MeasurementField.HIPS -> R.string.meas_hips
    MeasurementField.LEFT_ARM -> R.string.meas_left_arm
    MeasurementField.RIGHT_ARM -> R.string.meas_right_arm
    MeasurementField.LEFT_THIGH -> R.string.meas_left_thigh
    MeasurementField.RIGHT_THIGH -> R.string.meas_right_thigh
    MeasurementField.LEFT_CALF -> R.string.meas_left_calf
    MeasurementField.RIGHT_CALF -> R.string.meas_right_calf
    MeasurementField.NECK -> R.string.meas_neck
    MeasurementField.SHOULDERS -> R.string.meas_shoulders
}

@StringRes
fun MeasurementChartGroup.labelRes(): Int = when (this) {
    MeasurementChartGroup.WAIST -> R.string.meas_waist
    MeasurementChartGroup.CHEST -> R.string.meas_chest
    MeasurementChartGroup.ARMS -> R.string.chart_group_arms
    MeasurementChartGroup.HIPS -> R.string.meas_hips
    MeasurementChartGroup.LEGS -> R.string.chart_group_legs
}

@StringRes
fun BmiCategory.labelRes(): Int = when (this) {
    BmiCategory.UNDERWEIGHT -> R.string.bmi_underweight
    BmiCategory.NORMAL -> R.string.bmi_normal
    BmiCategory.OVERWEIGHT -> R.string.bmi_overweight
    BmiCategory.OBESE -> R.string.bmi_obese
}

@StringRes
fun BmiCategory.explanationRes(): Int = when (this) {
    BmiCategory.UNDERWEIGHT -> R.string.bmi_expl_underweight
    BmiCategory.NORMAL -> R.string.bmi_expl_normal
    BmiCategory.OVERWEIGHT -> R.string.bmi_expl_overweight
    BmiCategory.OBESE -> R.string.bmi_expl_obese
}

@StringRes
fun GoalType.labelRes(): Int = when (this) {
    GoalType.TARGET_WEIGHT -> R.string.goal_type_weight
    GoalType.WAIST -> R.string.goal_type_waist
    GoalType.WORKOUT_CONSISTENCY -> R.string.goal_type_consistency
    GoalType.STRENGTH -> R.string.goal_type_strength
    GoalType.GENERAL -> R.string.goal_type_general
}

@StringRes
fun ChartRange.labelRes(): Int = when (this) {
    ChartRange.D7 -> R.string.range_7d
    ChartRange.D30 -> R.string.range_30d
    ChartRange.D90 -> R.string.range_90d
    ChartRange.D180 -> R.string.range_180d
    ChartRange.Y1 -> R.string.range_1y
    ChartRange.ALL -> R.string.range_all
}

@StringRes
fun TimelineCategory.labelRes(): Int = when (this) {
    TimelineCategory.WEIGHT -> R.string.timeline_cat_weight
    TimelineCategory.MEASUREMENT -> R.string.timeline_cat_measurements
    TimelineCategory.PHOTO -> R.string.timeline_cat_photos
    TimelineCategory.WORKOUT -> R.string.timeline_cat_workouts
    TimelineCategory.RECORD -> R.string.timeline_cat_records
    TimelineCategory.GOAL -> R.string.timeline_cat_goals
}

@StringRes
fun ReportSection.labelRes(): Int = when (this) {
    ReportSection.PROFILE -> R.string.report_sec_profile
    ReportSection.WEIGHT -> R.string.report_sec_weight
    ReportSection.MEASUREMENTS -> R.string.report_sec_measurements
    ReportSection.CHARTS -> R.string.report_sec_charts
    ReportSection.WORKOUTS -> R.string.report_sec_workouts
    ReportSection.NUTRITION -> R.string.report_sec_nutrition
    ReportSection.PHOTOS -> R.string.report_sec_photos
}
