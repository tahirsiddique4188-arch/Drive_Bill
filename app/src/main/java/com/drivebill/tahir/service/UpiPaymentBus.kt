package com.drivebill.tahir.service

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class UpiIncomingEvent(
    val amount: Double,
    val sourceApp: String,
    val rawText: String,
    val timestamp: Long = System.currentTimeMillis()
)

object UpiPaymentBus {
    private val _events = MutableSharedFlow<UpiIncomingEvent>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    fun emit(event: UpiIncomingEvent) {
        _events.tryEmit(event)
    }
}
