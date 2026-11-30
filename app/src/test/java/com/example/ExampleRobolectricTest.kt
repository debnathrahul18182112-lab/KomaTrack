package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("KomaTrack", appName)
  }

  @Test
  fun `parse sample csv and extract ids`() {
    val rows = com.example.data.service.CsvService.parseReadingListCsv(
      com.example.data.service.CsvService.SAMPLE_MANGA_CSV
    )
    assertEquals(6, rows.size)
    assertEquals("Solo Leveling", rows.first().title)
    assertEquals(105398, com.example.data.service.CsvService.extractAniListId(rows.first().urlAl))
    assertEquals(121496, com.example.data.service.CsvService.extractMalId(rows.first().urlMal))
    assertEquals(true, com.example.data.service.GithubUpdaterService.isNewerSemVer("1.2.0", "1.0.0"))
  }
}
