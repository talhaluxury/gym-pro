package com.gympro.app

import com.gympro.app.data.local.entity.UserProfileEntity
import com.gympro.app.data.repository.toDomain
import com.gympro.app.data.repository.toEntity
import com.gympro.app.domain.model.UserProfile
import com.gympro.app.presentation.navigation.Routes
import com.gympro.app.utils.LanguageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutesTest {
    @Test fun routesAreUnique() = assertEquals(Routes.all.size, Routes.all.toSet().size)
    @Test fun bottomTabsAreFiveKnownRoutes() {
        assertEquals(5, Routes.bottomTabs.size)
        assertTrue(Routes.all.containsAll(Routes.bottomTabs))
    }
    // The route list grows with every agent, so a fixed count is brittle; check that key screens of each module are listed.
    @Test fun allDestinationsAreListed() {
        val required = listOf(
            Routes.HOME, Routes.WORKOUT, Routes.DIET, Routes.PROGRESS, Routes.PROFILE, Routes.SETTINGS, Routes.CALENDAR,
            Routes.EXERCISE_LIBRARY, Routes.ACTIVE_WORKOUT, Routes.HISTORY, Routes.ADD_FOOD, Routes.ADD_WATER,
            Routes.NUTRITION_HISTORY, Routes.WEIGHT_TRACKER, Routes.PROGRESS_PHOTOS, Routes.VIDEO_LIBRARY,
            Routes.VIDEO_DOWNLOADS, Routes.SLEEP, Routes.RECOVERY, Routes.REMINDERS, Routes.BACKUP
        )
        assertTrue(Routes.all.containsAll(required))
    }
}

class LanguageTest {
    @Test fun unknownLanguageFallsBackToEnglish() = assertEquals("en", LanguageManager.normalize("fr"))
    @Test fun urduIsSupported() = assertEquals("ur", LanguageManager.normalize("ur"))
}

class MapperTest {
    @Test fun profileRoundTrip() {
        val p = UserProfile(id = 3, name = "Test", heightCm = 175f, experienceLevel = "ADVANCED")
        assertEquals(p, p.toEntity().toDomain())
    }
    @Test fun entityDefaults() = assertEquals("BEGINNER", UserProfileEntity(name = "x").experienceLevel)
}
