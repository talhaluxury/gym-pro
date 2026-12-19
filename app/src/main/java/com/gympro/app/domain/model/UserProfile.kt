package com.gympro.app.domain.model

data class UserProfile(
    val id: Long = 0,
    val name: String,
    val gender: String? = null,
    val birthYear: Int? = null,
    val heightCm: Float? = null,
    val weightKg: Float? = null,
    val experienceLevel: String = "BEGINNER"
)
