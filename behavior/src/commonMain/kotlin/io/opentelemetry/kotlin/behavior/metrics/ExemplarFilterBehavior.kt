package io.opentelemetry.kotlin.behavior.metrics

/**
 * The exemplar filter a meter provider uses.
 *
 * https://opentelemetry.io/docs/specs/otel/metrics/sdk/#exemplarfilter
 */
enum class ExemplarFilterBehavior {
    /** Every measurement may become an exemplar. */
    ALWAYS_ON,

    /** No measurement becomes an exemplar. */
    ALWAYS_OFF,

    /** Measurements recorded in a sampled span context may become exemplars. */
    TRACE_BASED,
}
