package com.m7md.wallrotator.data.notifications

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface NotificationRepository {
    val count: StateFlow<Int>
    val listenerConnected: StateFlow<Boolean>

    /** Emits only on 0 → >0 or >0 → 0. */
    val hasNotifications: Flow<Boolean>

    fun onListenerConnected(initialCount: Int)
    fun publishCount(count: Int)
    fun onListenerDisconnected()
}
