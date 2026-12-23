package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ScheduleSlotEntity
import com.example.data.local.SubjectEntity
import com.example.ui.components.StartupLoadingOverlay
import com.example.ui.theme.JejakTheme
import com.example.util.ScheduleJsonCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `StartupLoadingOverlay displays Nugas emblem and brand copy`() {
    composeTestRule.setContent {
      JejakTheme(darkTheme = false) {
        StartupLoadingOverlay(exitProgress = 0f)
      }
    }
    composeTestRule.onNodeWithTag("startup_loading_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithContentDescription("Logo Nugas").assertIsDisplayed()
    composeTestRule.onNodeWithText("Nugas").assertIsDisplayed()
    composeTestRule.onNodeWithText("Menyiapkan ruang belajarmu...").assertIsDisplayed()
  }

  @Test
  fun `ScheduleJsonCodec round trip preserves lessons, breaks, and books`() {
    val subjects = listOf(
      SubjectEntity(id = 10L, name = "Matematika", colorHex = 0xFF0000L),
    )
    val slots = listOf(
      ScheduleSlotEntity(
        id = 1L,
        dayOfWeek = 1,
        subjectId = 10L,
        startMinutes = 7 * 60,
        endMinutes = 8 * 60 + 30,
        booksNote = "Buku Paket\nLKS",
      ),
      ScheduleSlotEntity(
        id = 2L,
        dayOfWeek = 1,
        isBreak = true,
        customTitle = "Istirahat",
        startMinutes = 8 * 60 + 30,
        endMinutes = 8 * 60 + 45,
      ),
      ScheduleSlotEntity(
        id = 3L,
        dayOfWeek = 6,
        customTitle = "Pramuka",
        startMinutes = 9 * 60,
        endMinutes = 10 * 60 + 30,
      ),
    )

    val json = ScheduleJsonCodec.exportToJson(slots, subjects)
    val parsed = ScheduleJsonCodec.parseFromJson(json)

    assertEquals(setOf(1, 6), parsed.daysPresent)
    assertEquals(3, parsed.slots.size)
    assertEquals("Matematika", parsed.slots[0].subjectName)
    assertEquals("Buku Paket\nLKS", parsed.slots[0].booksNote)
    assertTrue(parsed.slots[1].isBreak)
    assertEquals("Pramuka", parsed.slots[2].customTitle)
  }

  @Test
  fun `ScheduleJsonCodec parses day-keyed map and rejects empty JSON`() {
    val flexible = """
      {
        "Senin": [
          { "subject": "Fisika", "startTime": "07.15", "endTime": "08.45" }
        ],
        "Jumat": [
          { "isBreak": true, "startTime": "09:30", "endTime": "09:45" }
        ]
      }
    """.trimIndent()

    val result = ScheduleJsonCodec.parseFromJson(flexible)
    assertEquals(setOf(1, 5), result.daysPresent)
    assertEquals(2, result.slots.size)
    assertEquals(7 * 60 + 15, result.slots[0].startMinutes)
    assertTrue(result.slots[1].isBreak)

    val invalid = runCatching { ScheduleJsonCodec.parseFromJson("{}") }
    assertTrue(invalid.isFailure)
  }
}
