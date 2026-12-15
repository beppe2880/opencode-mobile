package io.github.beppe2880.opencodemobile

import io.github.beppe2880.opencodemobile.core.domain.SessionEventObserver
import io.github.beppe2880.opencodemobile.fake.fakeDataModule
import io.github.beppe2880.opencodemobile.feature.chat.RecentChats
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertSame

class SharedModuleTest {
    @Test
    fun theEventStreamIsObservedByTheRecentChatsTheChatsUse() {
        val app = koinApplication { modules(fakeDataModule, sharedModule(AppInfo("test", "test", UpdateTarget(releaseHasDownload = false)))) }
        try {
            // What the data layer asks for when it builds the stream is the one instance the chats keep their previews in.
            assertSame<Any?>(app.koin.get<RecentChats>(), app.koin.getOrNull<SessionEventObserver>())
        } finally {
            app.close()
        }
    }
}
