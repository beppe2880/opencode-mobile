package io.github.beppe2880.opencodemobile.core.data.cache

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.useWriterConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.beppe2880.opencodemobile.core.data.TestGraph
import io.github.beppe2880.opencodemobile.core.data.chat.RemoteChatRepository
import io.github.beppe2880.opencodemobile.core.data.state.testSession
import io.github.beppe2880.opencodemobile.core.domain.SavedListing
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import kotlin.random.Random

/**
 * Opening the cache database file left by earlier versions, or a damaged one: known versions
 * keep their data, anything else starts empty. Runs on the framework open helper the Android app
 * uses (which deletes corrupt files itself), on the Android driver, and on the bundled SQLite
 * driver iOS uses, where nothing but [CacheDatabaseHolder] deletes a corrupt file.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [35])
class CacheDatabaseUpgradeTest(private val sqlite: String) {

    private val server = MockWebServer()
    private val directory: File = Files.createTempDirectory("cache-db").toFile()
    private val file = File(directory, CacheDatabase.FILE_NAME)
    private val opened = mutableListOf<CacheDatabase>()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() {
        opened.forEach { it.close() }
        server.shutdown()
        directory.deleteRecursively()
    }

    private fun holder() = CacheDatabaseHolder(file.path) {
        Room.databaseBuilder<CacheDatabase>(RuntimeEnvironment.getApplication(), file.path)
            .apply {
                when (sqlite) {
                    ANDROID_DRIVER -> setDriver(AndroidSQLiteDriver())
                    BUNDLED_DRIVER -> setDriver(BundledSQLiteDriver())
                }
            }
    }

    private suspend fun open(): CacheDatabase = holder().get().also { opened += it }

    private fun userMessage(index: Int) = """{"id":"msg_$index","time":{"created":$index},"type":"user","text":"prompt $index"}"""

    private fun session(id: String = "ses_1", updated: Long = 1) =
        MockResponse().setHeader("Content-Type", "application/json").setBody(
            """{"data":{"id":"$id","projectID":"p","cost":0,""" +
                """"tokens":{"input":0,"output":0,"reasoning":0,"cache":{"read":0,"write":0}},""" +
                """"time":{"created":1,"updated":$updated},"location":{"directory":"/repo"}}}""",
        )

    private fun page(vararg newestFirst: Int) = MockResponse().setHeader("Content-Type", "application/json")
        .setBody("""{"data":[${newestFirst.joinToString(",") { userMessage(it) }}],"cursor":{}}""")

    /** A raw SQLite file with [statements] and the given `user_version`, as Room's open helper reads it. */
    private fun writeDatabase(version: Int, vararg statements: String) {
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            statements.forEach(db::execSQL)
            db.version = version
        }
    }

    /** The cache as version 4 left it: version 3 plus the media index, before the sync stamp column. */
    private fun writeVersion4() = writeDatabase(
        4,
        *V4_SCHEMA,
        *(1..3).map { "INSERT INTO message VALUES ('s1', 'ses_1', ${it - 1}, 'msg_$it', '${userMessage(it)}')" }.toTypedArray(),
        "INSERT INTO session_sync VALUES ('s1', 'ses_1', 10, 'older-cursor')",
        "INSERT INTO list_cache VALUES ('s1', 'projects', '[]', 12)",
    )

    /** The cache as 0.21/0.22 (schema version 3) left it, with sessions, a sync state and a list. */
    private fun writeVersion3(vararg extra: String) = writeDatabase(
        3,
        *V3_SCHEMA,
        *(1..3).map { "INSERT INTO message VALUES ('s1', 'ses_1', ${it - 1}, 'msg_$it', '${userMessage(it)}')" }.toTypedArray(),
        "INSERT INTO session_sync VALUES ('s1', 'ses_1', 10, 'older-cursor')",
        "INSERT INTO message VALUES ('s1', 'ses_2', 0, 'msg_9', '${userMessage(9)}')",
        "INSERT INTO session_sync VALUES ('s1', 'ses_2', 11, NULL)",
        "INSERT INTO list_cache VALUES ('s1', 'projects', '[]', 12)",
        *extra,
    )

    private suspend fun CacheDatabase.assertEmptyAndUsable() {
        assertEquals(CachedTranscript(), messages().read("s1", "ses_1"))
        assertNull(lists().read("s1", "projects"))
        media().upsert(listOf(MediaFileEntity("a-1", 1, 1)))
        assertEquals(listOf("a-1"), media().names())
    }

    @Test
    fun `version 4 is migrated keeping transcripts and adding the sync stamp`() = runBlocking {
        writeVersion4()
        val db = open()

        val transcript = db.messages().read("s1", "ses_1")
        assertEquals(listOf("msg_1", "msg_2", "msg_3"), transcript.entries.map { it.id })
        assertEquals("older-cursor", transcript.olderCursor)
        assertNull(transcript.updatedAt)

        val cache = RoomMessageCache({ db.messages() })
        cache.write("s1", "ses_1", "msg_3", listOf(CachedEntry("msg_4", userMessage(4))), null, max = 10, updatedAt = 77.0)
        assertEquals(77.0, cache.read("s1", "ses_1").updatedAt)
    }

    @Test
    fun `version 5 is migrated keeping transcripts and moving its session lists to the session tables`() = runBlocking {
        val sessions = listOf(testSession("ses_1", title = "Kept across the update"), testSession("ses_2"))
        val json = SessionListCodec.encodeSessions(sessions).replace("'", "''")
        writeDatabase(
            5,
            *V5_SCHEMA,
            "INSERT INTO message VALUES ('s1', 'ses_1', 0, 'msg_1', '${userMessage(1)}')",
            "INSERT INTO session_sync VALUES ('s1', 'ses_1', 10, 'older-cursor', 77.0)",
            "INSERT INTO list_cache VALUES ('s1', 'projects', '[]', 12)",
            "INSERT INTO list_cache VALUES ('s1', 'sessions:', '$json', 13)",
            "INSERT INTO list_cache VALUES ('s1', 'sessions:/repo', '$json', 14)",
        )

        val db = open()

        val transcript = db.messages().read("s1", "ses_1")
        assertEquals(listOf("msg_1"), transcript.entries.map { it.id })
        assertEquals(77.0, transcript.updatedAt)
        assertEquals("[]", db.lists().read("s1", "projects"))

        val store = RoomSessionStore({ db.sessions() })
        assertEquals(sessions, store.readList("s1", SessionStore.key(null)))
        assertEquals(sessions, store.readList("s1", SessionStore.key("/repo")))
        // Each session once, whatever lists hold it; the documents are gone.
        assertEquals(2, db.sessions().sessions("s1", SessionStore.key(null)).size)
        assertTrue(db.lists().sessionLists("s1").isEmpty())
        assertTrue(store.apply("s1", emptyList(), listOf("ses_1")))
        assertEquals(listOf("ses_2"), store.readList("s1", SessionStore.key("/repo"))?.map { it.id })
    }

    @Test
    fun `version 6 is migrated keeping transcripts and sessions and adding saved folders`() = runBlocking {
        writeDatabase(
            6,
            *V6_SCHEMA,
            "INSERT INTO message VALUES ('s1', 'ses_1', 0, 'msg_1', '${userMessage(1)}')",
            "INSERT INTO session_sync VALUES ('s1', 'ses_1', 10, NULL, 77.0)",
            "INSERT INTO list_cache VALUES ('s1', 'projects', '[]', 12)",
        )

        val db = open()

        assertEquals(listOf("msg_1"), db.messages().read("s1", "ses_1").entries.map { it.id })
        assertEquals("[]", db.lists().read("s1", "projects"))
        val folders = RoomFolderListingCache({ db.folders() }, clock = { 5 })
        val entries = listOf(WorkspaceEntry("src", true), WorkspaceEntry("README.md", false))
        folders.write("s1", "/repo", "", entries)
        assertEquals(SavedListing(entries, 5), RoomFolderListingCache({ db.folders() }).read("s1", "/repo", ""))
    }

    @Test
    fun `version 3 is migrated keeping transcripts, sync state and lists`() = runBlocking {
        writeVersion3()

        val db = open()

        val transcript = db.messages().read("s1", "ses_1")
        assertEquals(listOf("msg_1", "msg_2", "msg_3"), transcript.entries.map { it.id })
        assertEquals(userMessage(2), transcript.entries[1].json)
        assertEquals("older-cursor", transcript.olderCursor)
        assertEquals(listOf("msg_9"), db.messages().read("s1", "ses_2").entries.map { it.id })
        assertEquals("[]", db.lists().read("s1", "projects"))
        db.media().upsert(listOf(MediaFileEntity("a-1", 1, 1)))
        assertEquals(1L, db.media().totalBytes())
    }

    @Test
    fun `after the migration a chat opens from the cache and only fetches newer messages`() = runBlocking {
        writeVersion3()
        val db = open()
        val chat = RemoteChatRepository(TestGraph.activeOn(server).clients, RoomMessageCache({ db.messages() }), testMediaCache())
        server.enqueue(session())
        server.enqueue(page(4, 3, 2, 1))

        assertEquals(listOf("msg_1", "msg_2", "msg_3"), chat.cachedMessages("ses_1").map { it.id })
        val synced = chat.messages("ses_1").getOrThrow()

        assertEquals(listOf("msg_1", "msg_2", "msg_3", "msg_4"), synced.map { it.id })
        // One newest page, stopped at the cached messages; the older history is not fetched again.
        assertEquals(2, server.requestCount)
        assertEquals("older-cursor", db.messages().read("s1", "ses_1").olderCursor)
    }

    @Test
    fun `a version 3 file that already has the media table is migrated`() = runBlocking {
        writeVersion3("CREATE TABLE media_file (name TEXT NOT NULL, bytes INTEGER NOT NULL, usedAt INTEGER NOT NULL, PRIMARY KEY(name))")

        val db = open()

        assertEquals(listOf("msg_1", "msg_2", "msg_3"), db.messages().read("s1", "ses_1").entries.map { it.id })
        db.media().upsert(listOf(MediaFileEntity("a-1", 1, 1)))
        assertEquals(listOf("a-1"), db.media().names())
    }

    @Test
    fun `a media table the schema does not expect starts an empty cache`() = runBlocking {
        writeVersion3("CREATE TABLE media_file (name TEXT, size TEXT)")

        open().assertEmptyAndUsable()
    }

    @Test
    fun `a newer version left by a downgrade starts an empty cache`() = runBlocking {
        writeVersion3("CREATE TABLE something_new (id INTEGER PRIMARY KEY)")
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { it.version = 7 }

        open().assertEmptyAndUsable()
    }

    @Test
    fun `versions without a migration start an empty cache`() = runBlocking {
        for (version in 1..2) {
            directory.listFiles()!!.forEach { it.delete() }
            writeDatabase(version, "CREATE TABLE message (id TEXT PRIMARY KEY, json TEXT)", "INSERT INTO message VALUES ('a', '{}')")
            open().assertEmptyAndUsable()
            opened.removeLast().close()
        }
    }

    @Test
    fun `a corrupt file is replaced by an empty cache`() = runBlocking {
        file.writeBytes(Random(1).nextBytes(64 * 1024))

        open().assertEmptyAndUsable()
    }

    @Test
    fun `a corrupt file with a valid header is replaced by an empty cache`() = runBlocking {
        writeVersion3()
        // Keep the SQLite header and overwrite the schema page.
        val bytes = file.readBytes()
        Random(2).nextBytes(bytes, 100, bytes.size)
        file.writeBytes(bytes)

        open().assertEmptyAndUsable()
    }

    @Test
    fun `an empty file becomes an empty cache`() = runBlocking {
        file.writeBytes(ByteArray(0))

        open().assertEmptyAndUsable()
    }

    @Test
    fun `leftover journal files of a deleted database do not break it`() = runBlocking {
        file.writeBytes(Random(3).nextBytes(8 * 1024))
        File(directory, "${CacheDatabase.FILE_NAME}-wal").writeBytes(Random(4).nextBytes(8 * 1024))
        File(directory, "${CacheDatabase.FILE_NAME}-shm").writeBytes(Random(5).nextBytes(32 * 1024))

        open().assertEmptyAndUsable()
    }

    @Test
    fun `an unreadable session is dropped and refetched while the others stay cached`() = runBlocking {
        // Only the Android cursor window (2 MB) cannot read such a row back.
        assumeTrue(sqlite != BUNDLED_DRIVER)
        // A row larger than the 2 MB cursor window cannot be read back.
        writeVersion3("INSERT INTO message VALUES ('s1', 'ses_big', 0, 'msg_1', '{\"pad\":\"' || hex(randomblob(1500000)) || '\"}')")
        writeDatabase(3, "INSERT INTO session_sync VALUES ('s1', 'ses_big', 13, 'big-cursor')")
        val db = open()
        val cache = RoomMessageCache({ db.messages() })
        val chat = RemoteChatRepository(TestGraph.activeOn(server).clients, cache, testMediaCache())

        assertEquals(emptyList<String>(), chat.cachedMessages("ses_big").map { it.id })
        assertEquals(0, db.messages().count("s1", "ses_big"))
        assertNull(db.messages().sync("s1", "ses_big"))
        server.enqueue(session("ses_big"))
        server.enqueue(page(2, 1))
        assertEquals(listOf("msg_1", "msg_2"), chat.messages("ses_big").getOrThrow().map { it.id })
        assertEquals(listOf("msg_1", "msg_2"), cache.read("s1", "ses_big").entries.map { it.id })

        assertEquals(listOf("msg_1", "msg_2", "msg_3"), cache.read("s1", "ses_1").entries.map { it.id })
        assertEquals(listOf("msg_9"), cache.read("s1", "ses_2").entries.map { it.id })
    }

    @Test
    fun `cached messages that no longer decode are refetched`() = runBlocking {
        writeVersion3("UPDATE message SET json = '{\"id\":\"msg_2\",\"type\":\"from-the-future\"' WHERE messageId = 'msg_2'")
        val db = open()
        val chat = RemoteChatRepository(TestGraph.activeOn(server).clients, RoomMessageCache({ db.messages() }), testMediaCache())

        assertEquals(emptyList<String>(), chat.cachedMessages("ses_1"))
        server.enqueue(session())
        server.enqueue(page(4, 3))
        assertEquals(listOf("msg_3", "msg_4"), chat.messages("ses_1").getOrThrow().map { it.id })
        assertEquals(listOf("msg_3", "msg_4"), db.messages().read("s1", "ses_1").entries.map { it.id })
    }

    @Test
    fun `an unreadable list is dropped while the others stay cached`() = runBlocking {
        // Only the Android cursor window (2 MB) cannot read such a row back.
        assumeTrue(sqlite != BUNDLED_DRIVER)
        writeVersion3("INSERT INTO list_cache VALUES ('s1', 'sessions:', '[' || hex(randomblob(1500000)) || ']', 14)")
        val db = open()
        val lists = RoomListCache({ db.lists() })

        assertNull(lists.read("s1", ListCache.sessionsKey(null)))
        assertNull(db.lists().read("s1", ListCache.sessionsKey(null)))
        assertEquals("[]", lists.read("s1", ListCache.PROJECTS_KEY))
    }

    @Test
    fun `a database that fails every query never fails the caller`() = runBlocking {
        writeVersion3()
        val db = open()
        val cache = RoomMessageCache({ db.messages() })
        val lists = RoomListCache({ db.lists() })
        val media = FileMediaCache(kotlinx.io.files.Path(directory.path, "media"), RoomMediaIndex { db.media() })
        db.useWriterConnection { connection ->
            for (table in listOf("message", "session_sync", "list_cache", "media_file")) connection.usePrepared("DROP TABLE $table") { it.step() }
        }

        assertEquals(CachedTranscript(), cache.read("s1", "ses_1"))
        cache.write("s1", "ses_1", null, listOf(CachedEntry("msg_1", userMessage(1))), null, max = 10)
        cache.prepend("s1", "ses_1", listOf(CachedEntry("msg_0", userMessage(0))), null, max = 10)
        cache.clearServer("s1")
        assertNull(lists.read("s1", ListCache.PROJECTS_KEY))
        lists.write("s1", ListCache.PROJECTS_KEY, "[]")
        lists.removeSession("s1", "ses_1")
        media.settle()
        assertTrue(media.resolve(listOf("missing-1")).isEmpty())
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun modes() = listOf(OPEN_HELPER, ANDROID_DRIVER, BUNDLED_DRIVER).map { arrayOf<Any>(it) }

        private const val OPEN_HELPER = "open helper"
        private const val ANDROID_DRIVER = "android driver"
        private const val BUNDLED_DRIVER = "bundled driver"

        /** The schema Room generated for version 3 (origin/main before the media cache). */
        // Version 4: the version 3 tables plus `media_file`.
        private val V4_SCHEMA = arrayOf(
            "CREATE TABLE IF NOT EXISTS `message` (`serverId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `seq` INTEGER NOT NULL, " +
                "`messageId` TEXT NOT NULL, `json` TEXT NOT NULL, PRIMARY KEY(`serverId`, `sessionId`, `seq`))",
            "CREATE INDEX IF NOT EXISTS `index_message_serverId_sessionId_messageId` ON `message` (`serverId`, `sessionId`, `messageId`)",
            "CREATE TABLE IF NOT EXISTS `session_sync` (`serverId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `syncedAt` INTEGER NOT NULL, " +
                "`olderCursor` TEXT, PRIMARY KEY(`serverId`, `sessionId`))",
            "CREATE TABLE IF NOT EXISTS `list_cache` (`serverId` TEXT NOT NULL, `key` TEXT NOT NULL, `json` TEXT NOT NULL, " +
                "`savedAt` INTEGER NOT NULL, PRIMARY KEY(`serverId`, `key`))",
            "CREATE TABLE IF NOT EXISTS `media_file` (`name` TEXT NOT NULL, `bytes` INTEGER NOT NULL, `usedAt` INTEGER NOT NULL, PRIMARY KEY(`name`))",
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '4ff2f398a04598259ea63cf41b86c182')",
        )

        // Version 5: the version 4 tables with the sync stamp column.
        private val V5_SCHEMA = arrayOf(
            "CREATE TABLE IF NOT EXISTS `message` (`serverId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `seq` INTEGER NOT NULL, " +
                "`messageId` TEXT NOT NULL, `json` TEXT NOT NULL, PRIMARY KEY(`serverId`, `sessionId`, `seq`))",
            "CREATE INDEX IF NOT EXISTS `index_message_serverId_sessionId_messageId` ON `message` (`serverId`, `sessionId`, `messageId`)",
            "CREATE TABLE IF NOT EXISTS `session_sync` (`serverId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `syncedAt` INTEGER NOT NULL, " +
                "`olderCursor` TEXT, `updatedAt` REAL, PRIMARY KEY(`serverId`, `sessionId`))",
            "CREATE TABLE IF NOT EXISTS `list_cache` (`serverId` TEXT NOT NULL, `key` TEXT NOT NULL, `json` TEXT NOT NULL, " +
                "`savedAt` INTEGER NOT NULL, PRIMARY KEY(`serverId`, `key`))",
            "CREATE TABLE IF NOT EXISTS `media_file` (`name` TEXT NOT NULL, `bytes` INTEGER NOT NULL, `usedAt` INTEGER NOT NULL, PRIMARY KEY(`name`))",
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '8f06d6d7dd06b0ef8e6d35f048b43866')",
        )

        // Version 6: version 5 with the session tables.
        private val V6_SCHEMA = arrayOf(
            *V5_SCHEMA.dropLast(2).toTypedArray(),
            *CREATE_SESSION_TABLES.toTypedArray(),
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'aa5ba7d21c15a339649f10b570e53411')",
        )

        private val V3_SCHEMA = arrayOf(
            "CREATE TABLE IF NOT EXISTS `message` (`serverId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `seq` INTEGER NOT NULL, " +
                "`messageId` TEXT NOT NULL, `json` TEXT NOT NULL, PRIMARY KEY(`serverId`, `sessionId`, `seq`))",
            "CREATE INDEX IF NOT EXISTS `index_message_serverId_sessionId_messageId` ON `message` (`serverId`, `sessionId`, `messageId`)",
            "CREATE TABLE IF NOT EXISTS `session_sync` (`serverId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `syncedAt` INTEGER NOT NULL, " +
                "`olderCursor` TEXT, PRIMARY KEY(`serverId`, `sessionId`))",
            "CREATE TABLE IF NOT EXISTS `list_cache` (`serverId` TEXT NOT NULL, `key` TEXT NOT NULL, `json` TEXT NOT NULL, " +
                "`savedAt` INTEGER NOT NULL, PRIMARY KEY(`serverId`, `key`))",
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '5d3bc8cc4e5dda7e18e22a1651f74fce')",
        )
    }
}
