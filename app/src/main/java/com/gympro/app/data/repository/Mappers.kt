package com.gympro.app.data.repository

import com.gympro.app.data.local.entity.UserProfileEntity
import com.gympro.app.domain.model.UserProfile

fun UserProfileEntity.toDomain() = UserProfile(
    id = id, name = name, gender = gender, birthYear = birthYear,
    heightCm = heightCm, weightKg = weightKg, experienceLevel = experienceLevel
)

fun UserProfile.toEntity() = UserProfileEntity(
    id = id, name = name, gender = gender, birthYear = birthYear,
    heightCm = heightCm, weightKg = weightKg, experienceLevel = experienceLevel
)
