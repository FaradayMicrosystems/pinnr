package com.pinnr.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.pinnr.app.data.Category
import com.pinnr.app.data.Pin
import com.pinnr.app.data.PinRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Map view: every tag starts off, the drop-down ticks tags on and off, pin count follows. */
@RunWith(RobolectricTestRunner::class)
class PinsMapTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var repo: PinRepository

    @Before fun seed() { runBlocking {
        repo = PinRepository(ApplicationProvider.getApplicationContext())
        val fuel = repo.dao.insertCategory(Category(name = "Fuel", color = 0xFFE53935.toInt()))
        val food = repo.dao.insertCategory(Category(name = "Food", color = 0xFF43A047.toInt()))
        repo.dao.insertPin(Pin(categoryId = fuel, lat = -27.24, lng = 153.0, accuracyM = 5f, timestamp = 1))
        repo.dao.insertPin(Pin(categoryId = fuel, lat = -27.25, lng = 153.01, accuracyM = 5f, timestamp = 2))
        repo.dao.insertPin(Pin(categoryId = food, lat = -27.26, lng = 153.02, accuracyM = 5f, timestamp = 3))
    } }

    @Test fun tagsStartOffAndToggle() {
        var closed = false
        compose.setContent { PinsMapDialog(repo) { closed = true } }
        compose.waitForIdle()

        // Default: everything off.
        compose.onNodeWithText("Map · 0 pins").assertIsDisplayed()
        compose.onNodeWithText("All tags are off. Tap Tags to choose which to show.").assertIsDisplayed()

        // Tick Fuel: its 2 pins show.
        compose.onNodeWithText("Tags").performClick()
        compose.onNodeWithText("Fuel (2)").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Map · 2 pins").assertExists()

        // Tick Food too: 3 pins, button shows 2 tags on.
        compose.onNodeWithText("Food (1)").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Map · 3 pins").assertExists()
        compose.onNodeWithText("Tags (2)").assertExists()

        // Untick Fuel: only Food's pin left.
        compose.onNodeWithText("Fuel (2)").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Map · 1 pins").assertExists()

        // Hide all, then Show all.
        compose.onNodeWithText("Hide all").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Map · 0 pins").assertExists()
        compose.onNodeWithText("Show all").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Map · 3 pins").assertExists()

        // Round X closes it.
        compose.onNodeWithContentDescription("Close map").performClick()
        compose.waitForIdle()
        assertTrue(closed)
    }

    /** Tag Management ⋮ → "View pins on map" opens the map with only that tag switched on. */
    @Test fun tagMenuOpensMapForThatTag() {
        compose.setContent { TagManagementScreen(repo, onOpen = {}) }
        compose.waitForIdle()

        // The ⋮ on Fuel's tile (the only tag with 2 pins; the app also seeds its own starter tags).
        // The old duplicate "View pins" item is gone.
        compose.onAllNodes(hasContentDescription("Options") and hasAnyAncestor(hasText("2 pins")))[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("View pins").assertDoesNotExist()
        compose.onNodeWithText("View pins on map").performClick()
        compose.waitForIdle()

        // Only Fuel is on, and its 2 pins load.
        fun shows(t: String) = compose.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty()
        try {
            compose.waitUntil(10_000) { shows("Tags (1)") && shows("Map · 2 pins") }
        } catch (e: Throwable) {
            val tree = compose.onAllNodes(isRoot()).fetchSemanticsNodes().indices.joinToString("\n---\n") {
                compose.onAllNodes(isRoot())[it].printToString()
            }
            throw AssertionError("Map didn't open with one tag on. Screen:\n$tree", e)
        }

        compose.onNodeWithContentDescription("Close map").performClick()
        compose.waitForIdle()
        assertTrue(!shows("Tags (1)"))
    }
}
