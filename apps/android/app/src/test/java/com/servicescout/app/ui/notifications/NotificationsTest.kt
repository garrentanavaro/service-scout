package com.servicescout.app.ui.notifications

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.servicescout.app.data.remote.AppNotification
import com.servicescout.app.data.remote.AuthApi
import com.servicescout.app.data.remote.AuthResponse
import com.servicescout.app.data.remote.LoginRequest
import com.servicescout.app.data.remote.NotificationApi
import com.servicescout.app.data.remote.UserDto
import com.servicescout.app.data.repository.AuthRepository
import com.servicescout.app.data.repository.NOTIFICATIONS_SEEN_AT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsTest {
    private val dataStore = InMemoryDataStore()
    private val api = FakeNotificationApi()
    private val repository = NotificationRepository(api, dataStore)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun update(type: String, at: String) =
        AppNotification("n-$at", type, "TECHNICIAN", at, "b1", "r1", "AC", "Budi Santoso")

    @Test
    fun theDotShowsUntilTheListIsOpened() = runTest {
        assertFalse("nothing to see yet", repository.hasUnseen())

        api.items = listOf(update("ACCEPTED", "2026-10-23T03:00:00.000Z"))
        assertTrue(repository.hasUnseen())

        repository.markSeen("2026-10-23T03:00:00.000Z")
        assertFalse(repository.hasUnseen())

        api.items = listOf(update("ON_THE_WAY", "2026-10-23T05:00:00.000Z")) + api.items
        assertTrue(repository.hasUnseen())
    }

    @Test
    fun openingTheListKeepsTheNewMarksForThisVisitOnly() = runTest {
        api.items = listOf(update("ON_THE_WAY", "2026-10-23T05:00:00.000Z"), update("ACCEPTED", "2026-10-23T03:00:00.000Z"))

        val first = NotificationsViewModel(repository).apply { load() }
        val firstVisit = first.state.first { !it.isLoading }
        assertEquals(2, firstVisit.items.size)
        assertNull("everything is new on the first visit", firstVisit.seenBefore)
        assertFalse(repository.hasUnseen())

        // Next visit: the same updates are no longer new
        val second = NotificationsViewModel(repository).apply { load() }
        assertEquals("2026-10-23T05:00:00.000Z", second.state.first { !it.isLoading }.seenBefore)
    }

    @Test
    fun loggingInStartsFresh() = runTest {
        // Rina opened her notifications on this phone...
        dataStore.edit { it[NOTIFICATIONS_SEEN_AT] = "2026-10-23T05:00:00.000Z" }
        // ...then Budi logs in: none of his updates may count as already seen
        AuthRepository(fakeAuthApi(), dataStore).login(LoginRequest("budi@demo.servicescout.id", "demo1234"))
        assertNull(repository.seenAt())
    }

    /** The app's DataStore without a file (the file-based one can't replace its file on a Windows JVM). */
    private class InMemoryDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        private val lock = Mutex()
        override val data = state
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
            lock.withLock { transform(state.value).also { state.value = it } }
    }

    private class FakeNotificationApi : NotificationApi {
        var items: List<AppNotification> = emptyList()
        override suspend fun list() = items
    }

    /** AuthApi whose login always succeeds; the other calls aren't used here. */
    private fun fakeAuthApi(): AuthApi = Proxy.newProxyInstance(AuthApi::class.java.classLoader, arrayOf(AuthApi::class.java)) { _, method, _ ->
        check(method.name == "login") { "unexpected ${method.name}" }
        AuthResponse("token", UserDto("u2", "budi@demo.servicescout.id", "Budi Santoso", "TECHNICIAN"))
    } as AuthApi
}
