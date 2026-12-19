package com.gympro.app.domain.model

/** Stored as [name] strings (see UserProfileEntity.gender / experienceLevel and DataStore). */
enum class Gender {
    MALE, FEMALE;

    companion object {
        fun from(value: String?): Gender? = values().firstOrNull { it.name == value }
    }
}

enum class FitnessGoal {
    MUSCLE_GAIN, FAT_LOSS, BODY_TRANSFORMATION, STRENGTH, GENERAL_FITNESS;

    companion object {
        fun from(value: String?): FitnessGoal? = values().firstOrNull { it.name == value }
    }
}

enum class ExperienceLevel {
    BEGINNER, INTERMEDIATE, ADVANCED;

    companion object {
        fun from(value: String?): ExperienceLevel? = values().firstOrNull { it.name == value }
    }
}
