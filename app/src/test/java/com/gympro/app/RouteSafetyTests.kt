package com.gympro.app

import com.gympro.app.presentation.navigation.Routes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteSafetyTests {
    @Test fun reminderTargetsAreAccepted() {
        listOf(
            Routes.HOME, Routes.CALENDAR, Routes.ADD_WATER, Routes.addFood("BREAKFAST"), Routes.addFood("LUNCH", 20000L),
            Routes.WEIGHT_TRACKER, Routes.ADD_MEASUREMENT, Routes.ADD_PHOTO, Routes.RECOVERY, Routes.SLEEP, Routes.planDetail(7L)
        ).forEach { assertTrue(it, Routes.isNotificationTarget(it)) }
    }

    @Test fun otherScreensAndOddInputAreRejected() {
        listOf(
            null, "", Routes.SETTINGS, Routes.photoViewer(1L), Routes.PROGRESS_REPORT, Routes.SESSION_DETAIL_PATTERN,
            "add_food/../settings", "home javascript:", "x".repeat(500), "calendar\nsettings"
        ).forEach { assertFalse(it.toString(), Routes.isNotificationTarget(it)) }
    }
}
