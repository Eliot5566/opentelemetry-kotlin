package io.opentelemetry.kotlin.behavior

import io.opentelemetry.kotlin.behavior.tracing.SpanExporterBehavior
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BatchProcessorDelegateTest {
    @Test
    fun batchSizeIsCappedAtQueueSize() {
        val delegate = BatchProcessorDelegate<SpanExporterBehavior>(
            maxQueueSize = 100,
            requestedQueueSize = 200,
        )
        assertEquals(100, delegate.maxExportBatchSize)
    }

    @Test
    fun defaultBatchSizeIsCappedAtQueueSize() {
        val delegate = BatchProcessorDelegate<SpanExporterBehavior>(
            maxQueueSize = 100,
        )
        assertEquals(100, delegate.maxExportBatchSize)
    }

    @Test
    fun queueSizeAbove512KeepsTheDefaultBatchSize() {
        val delegate = BatchProcessorDelegate<SpanExporterBehavior>(
            maxQueueSize = 4096,
        )
        assertEquals(512, delegate.maxExportBatchSize)
    }

    @Test
    fun requestedBatchSizeBelowALargeQueueIsKept() {
        val delegate = BatchProcessorDelegate<SpanExporterBehavior>(
            maxQueueSize = 4096,
            requestedQueueSize = 1000,
        )
        assertEquals(1000, delegate.maxExportBatchSize)
    }

    @Test
    fun requestedBatchSizeIsCappedAtTheDefaultQueueSize() {
        val delegate = BatchProcessorDelegate<SpanExporterBehavior>(
            requestedQueueSize = 3000,
        )
        assertEquals(2048, delegate.maxExportBatchSize)
    }

    @Test
    fun noSizesLeaveTheBatchSizeUnset() {
        assertNull(BatchProcessorDelegate<SpanExporterBehavior>().maxExportBatchSize)
    }
}
