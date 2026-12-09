package io.opentelemetry.kotlin.behavior

import io.opentelemetry.kotlin.ExperimentalApi

// The spec defaults of the batch processor env vars: OTEL_BSP_MAX_QUEUE_SIZE and
// OTEL_BSP_MAX_EXPORT_BATCH_SIZE (and their OTEL_BLRP_ counterparts).
private const val DEFAULT_MAX_QUEUE_SIZE = 2048
private const val DEFAULT_MAX_EXPORT_BATCH_SIZE = 512

@ExperimentalApi
data class BatchProcessorDelegate<T : Exporter>(
    override val scheduleDelay: Long? = null,
    override val exportTimeout: Long? = null,
    override val maxQueueSize: Int? = null,
    override val requestedQueueSize: Int? = null,
    override val exporter: T? = null,
) : BatchProcessor {
    // A batch never exceeds the queue: the requested size is capped at the queue size, or at its default
    // when no queue size is set. Without a requested size, a set queue size gives the default batch size,
    // capped at the queue size; with neither, the default is left to the processor.
    override val maxExportBatchSize: Int? = when {
        requestedQueueSize != null -> minOf(requestedQueueSize, maxQueueSize ?: DEFAULT_MAX_QUEUE_SIZE)
        maxQueueSize != null -> minOf(DEFAULT_MAX_EXPORT_BATCH_SIZE, maxQueueSize)
        else -> null
    }
}
