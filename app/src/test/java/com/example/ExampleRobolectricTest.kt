package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KomaTrackDatabase
import com.example.data.local.LibraryTabEntity
import com.example.data.service.AniListService
import com.example.data.service.CategorizerService
import com.example.data.service.CsvService
import com.example.data.service.GistSyncService
import com.example.data.service.GithubUpdaterService
import com.example.data.service.JikanService
import com.example.model.DEFAULT_TAB_ID
import com.example.model.DEFAULT_TAB_NAME
import com.example.model.FolderType
import com.example.model.MangaItem
import com.example.model.OriginCategory
import com.example.model.sanitizeTabFilename
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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
        val rows = CsvService.parseReadingListCsv(CsvService.SAMPLE_MANGA_CSV)
        assertEquals(6, rows.size)
        assertEquals("Solo Leveling", rows.first().title)
        assertEquals(105398, CsvService.extractAniListId(rows.first().urlAl))
        assertEquals(121496, CsvService.extractMalId(rows.first().urlMal))
        assertEquals(true, GithubUpdaterService.isNewerSemVer("1.2.0", "1.0.0"))
    }

    @Test
    fun `parse flexible csv aliases and json history exports`() {
        val flexibleCsv = """
            name,episode,status,mal_url,anilist_url,type
            Frieren,28,Watching,https://myanimelist.net/anime/52991,https://anilist.co/anime/154587,Anime
            Omniscient Reader,230,Reading,,,Manhwa
        """.trimIndent()
        val csvRows = CsvService.parseImportText(flexibleCsv)
        assertEquals(2, csvRows.size)
        assertEquals("Frieren", csvRows[0].title)
        assertEquals(28.0, csvRows[0].chapter, 0.001)
        assertEquals(FolderType.READING, csvRows[0].folder)
        assertEquals(OriginCategory.ANIME, csvRows[0].categoryHint)
        assertEquals(154587, CsvService.extractAniListId(csvRows[0].urlAl))
        assertEquals(52991, CsvService.extractMalId(csvRows[0].urlMal))

        val jsonExport = """
            {
              "history": [
                {
                  "name": "Solo Leveling",
                  "progress": 179,
                  "status": "Completed",
                  "category": "Manhwa",
                  "anilist_url": "https://anilist.co/manga/105398"
                },
                {
                  "title": "Dandadan",
                  "episode": 12,
                  "list": "Plan to Watch",
                  "type": "Anime"
                }
              ]
            }
        """.trimIndent()
        val jsonRows = CsvService.parseImportText(jsonExport)
        assertEquals(2, jsonRows.size)
        assertEquals("Solo Leveling", jsonRows[0].title)
        assertEquals(179.0, jsonRows[0].chapter, 0.001)
        assertEquals(FolderType.COMPLETED, jsonRows[0].folder)
        assertEquals(OriginCategory.MANHWA, jsonRows[0].categoryHint)
        assertEquals("Dandadan", jsonRows[1].title)
        assertEquals(12.0, jsonRows[1].chapter, 0.001)
        assertEquals(FolderType.PLAN_TO_READ, jsonRows[1].folder)
        assertEquals(OriginCategory.ANIME, jsonRows[1].categoryHint)
    }

    @Test
    fun `importing same title into separate tabs stays completely isolated`() {
        val client = OkHttpClient()
        val categorizer = CategorizerService(AniListService(client), JikanService(client))
        val rows = CsvService.parseImportText(CsvService.SAMPLE_MANGA_CSV)

        val tabAItems = categorizer.mergeCsvRowsWithLibrary(rows, emptyList(), DEFAULT_TAB_ID)
        val tabBItems = categorizer.mergeCsvRowsWithLibrary(rows, emptyList(), "tab_custom_1")

        assertEquals(6, tabAItems.size)
        assertEquals(6, tabBItems.size)
        assertTrue(tabAItems.all { it.tabId == DEFAULT_TAB_ID })
        assertTrue(tabBItems.all { it.tabId == "tab_custom_1" })
        assertNotEquals(tabAItems.first().id, tabBItems.first().id)
    }

    @Test
    fun `gist sync v2 payload and v1 backward compatibility`() {
        val sync = GistSyncService(OkHttpClient())
        val tabs = listOf(
            LibraryTabEntity.defaultMain(100L),
            LibraryTabEntity("tab_anime", "Anime Watchlist", "Seasonal anime", 200L, 1)
        )
        val items = listOf(
            MangaItem(id = "al_105398", tabId = DEFAULT_TAB_ID, title = "Solo Leveling", chapter = 179.0),
            MangaItem(id = "tab_anime__al_154587", tabId = "tab_anime", title = "Frieren", chapter = 28.0, category = OriginCategory.ANIME)
        )

        val v2Json = sync.serializeLibraryPayload(tabs, items, updatedAt = 999L)
        val parsedV2 = sync.parseLibraryPayload(v2Json)
        assertEquals(2, parsedV2.tabs.size)
        assertEquals(2, parsedV2.items.size)
        assertEquals("tab_anime", parsedV2.items[1].tabId)

        // Legacy v1 payload without tabs or tabId
        val legacyV1Json = """
            {
              "app": "KomaTrack",
              "version": 1,
              "updatedAt": 500,
              "items": [
                {
                  "id": "al_30013",
                  "title": "One Piece",
                  "chapter": 1132,
                  "folder": "Reading",
                  "category": "Manga"
                }
              ]
            }
        """.trimIndent()
        val parsedV1 = sync.parseLibraryPayload(legacyV1Json)
        assertEquals(0, parsedV1.tabs.size)
        assertEquals(1, parsedV1.items.size)
        assertEquals(DEFAULT_TAB_ID, parsedV1.items.first().tabId)

        val mergedTabs = sync.mergeCloudAndLocalTabs(emptyList(), parsedV1.tabs, parsedV1.items)
        assertTrue(mergedTabs.any { it.id == DEFAULT_TAB_ID })
    }

    @Test
    fun `room migration 1 to 2 preserves existing rows and creates default main tab`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "komatrack-migration-test.db"
        context.deleteDatabase(dbName)

        // Create v1 database directly via SQLite
        val v1Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `library_items` (
                                `id` TEXT NOT NULL,
                                `title` TEXT NOT NULL,
                                `chapter` REAL NOT NULL,
                                `totalChapters` INTEGER,
                                `folder` TEXT NOT NULL,
                                `category` TEXT NOT NULL,
                                `isManualCategory` INTEGER NOT NULL,
                                `urlMal` TEXT NOT NULL,
                                `urlAl` TEXT NOT NULL,
                                `urlMu` TEXT NOT NULL,
                                `anilistId` INTEGER,
                                `malId` INTEGER,
                                `coverUrl` TEXT NOT NULL,
                                `coverColor` TEXT,
                                `genresCsv` TEXT NOT NULL,
                                `publishingStatus` TEXT,
                                `countryOfOrigin` TEXT,
                                `syncSource` TEXT NOT NULL,
                                `updatedAt` INTEGER NOT NULL,
                                PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `library_items` (
                                `id`, `title`, `chapter`, `totalChapters`, `folder`, `category`,
                                `isManualCategory`, `urlMal`, `urlAl`, `urlMu`, `anilistId`, `malId`,
                                `coverUrl`, `coverColor`, `genresCsv`, `publishingStatus`,
                                `countryOfOrigin`, `syncSource`, `updatedAt`
                            ) VALUES (
                                'al_30013', 'One Piece', 1132.0, NULL, 'Reading', 'Manga',
                                0, '', '', '', 30013, 13,
                                '', NULL, 'Action|Adventure', 'RELEASING',
                                'JP', 'anilist', 123456789
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        v1Helper.writableDatabase.close()

        // Open with Room v2 + MIGRATION_1_2
        val migratedDb = Room.databaseBuilder(context, KomaTrackDatabase::class.java, dbName)
            .addMigrations(KomaTrackDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        val tabs = migratedDb.libraryTabDao().getAllTabsOnce()
        val items = migratedDb.mangaDao().getByTabOnce(DEFAULT_TAB_ID)

        assertEquals(1, tabs.size)
        assertEquals(DEFAULT_TAB_ID, tabs.first().id)
        assertEquals(DEFAULT_TAB_NAME, tabs.first().name)
        assertEquals(1, items.size)
        assertEquals("One Piece", items.first().title)
        assertEquals(DEFAULT_TAB_ID, items.first().tabId)

        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `sanitize tab filename formats clean slug`() {
        assertEquals("anime-watchlist", sanitizeTabFilename("  Anime Watchlist!! "))
        assertEquals("main-library", sanitizeTabFilename("Main Library"))
        assertEquals("library", sanitizeTabFilename("   "))
    }

    @Test
    fun `updater selects KomaTrack-latest apk and parses remote json`() {
        val assetsWithLatest = org.json.JSONArray(
            """
            [
              {"name": "remote.json", "browser_download_url": "https://example.com/remote.json"},
              {"name": "KomaTrack-v1.2.3.apk", "browser_download_url": "https://example.com/KomaTrack-v1.2.3.apk"},
              {"name": "KomaTrack-latest.apk", "browser_download_url": "https://example.com/KomaTrack-latest.apk"}
            ]
            """.trimIndent()
        )
        assertEquals(
            "https://example.com/KomaTrack-latest.apk",
            GithubUpdaterService.selectApkDownloadUrl(assetsWithLatest)
        )

        val assetsVersionedOnly = org.json.JSONArray(
            """
            [
              {"name": "KomaTrack-v1.2.3.apk", "browser_download_url": "https://example.com/KomaTrack-v1.2.3.apk"}
            ]
            """.trimIndent()
        )
        assertEquals(
            "https://example.com/KomaTrack-v1.2.3.apk",
            GithubUpdaterService.selectApkDownloadUrl(assetsVersionedOnly)
        )

        val manifest = GithubUpdaterService.parseRemoteManifest(
            """
            {
              "versionName": "1.2.4",
              "versionCode": 7,
              "apkUrl": "https://github.com/debnathrahul18182112-lab/KomaTrack/releases/latest/download/KomaTrack-latest.apk",
              "releaseNotes": "Direct link support"
            }
            """.trimIndent()
        )
        assertEquals("1.2.4", manifest?.versionName)
        assertEquals(7, manifest?.versionCode)
        assertEquals(GithubUpdaterService.DIRECT_LATEST_APK_URL, manifest?.apkUrl)
        assertEquals("Direct link support", manifest?.releaseNotes)
    }

    @Test
    fun `eclipse remote config parses maintenance banner flags and enabled labs`() {
        val appNode = org.json.JSONObject(
            """
            {
              "maintenanceMode": true,
              "maintenanceMessage": "Scheduled sync upgrade",
              "banner": {
                "enabled": true,
                "id": "b1",
                "title": "New Feature",
                "message": "Try Labs in Settings",
                "type": "SUCCESS",
                "actionLabel": "Learn More",
                "actionUrl": "https://example.com/labs",
                "dismissible": true
              },
              "featureFlags": {
                "labs_beta": true,
                "legacy_sync": false
              },
              "remoteVars": {
                "support_url": "https://example.com/support"
              },
              "dynamicModules": [
                {
                  "id": "mod_web",
                  "title": "Web Tool",
                  "description": "External web utility",
                  "enabled": true,
                  "mode": "url",
                  "url": "https://example.com/tool"
                },
                {
                  "id": "mod_disabled",
                  "title": "Hidden Tool",
                  "enabled": false,
                  "url": "https://example.com/hidden"
                },
                {
                  "id": "mod_inline",
                  "title": "Inline Tool",
                  "enabled": true,
                  "inline_html": "<h1>Hello</h1>"
                }
              ]
            }
            """.trimIndent()
        )

        val parsed = com.example.remote.EclipseRemoteManager.parseAppNode(appNode, 123456L)
        assertTrue(parsed.maintenanceMode)
        assertEquals("Scheduled sync upgrade", parsed.maintenanceMessage)
        assertTrue(parsed.banner.enabled)
        assertEquals("success", parsed.banner.type)
        assertTrue(parsed.isFeatureEnabled("labs_beta", false))
        assertEquals(false, parsed.isFeatureEnabled("legacy_sync", true))
        assertEquals("https://example.com/support", parsed.getRemoteVar("support_url"))
        assertEquals(2, parsed.enabledLabs.size)
        assertEquals("inline_html", parsed.enabledLabs[1].mode)
    }
}
