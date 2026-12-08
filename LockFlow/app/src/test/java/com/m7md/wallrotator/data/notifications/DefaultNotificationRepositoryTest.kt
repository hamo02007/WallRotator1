package com.m7md.wallrotator.data.notifications

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultNotificationRepositoryTest {

    @Test
    fun hasNotificationsEmitsOnlyOnStateChanges() = runTest {
        val repository = DefaultNotificationRepository()
        repository.hasNotifications.test {
            assertFalse(awaitItem())
            repository.onListenerConnected(initialCount = 2)
            assertTrue(awaitItem())
            repository.publishCount(5)
            repository.publishCount(1)
            expectNoEvents()
            repository.publishCount(0)
            assertFalse(awaitItem())
        }
    }

    @Test
    fun disconnectResetsCount() {
        val repository = DefaultNotificationRepository()
        repository.onListenerConnected(initialCount = 3)
        repository.onListenerDisconnected()
        assertFalse(repository.listenerConnected.value)
        assertEquals(0, repository.count.value)
    }
}
