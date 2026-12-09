package io.opentelemetry.kotlin.config.envar.metrics

import io.opentelemetry.kotlin.ExperimentalApi
import io.opentelemetry.kotlin.behavior.ConsoleExporterBehavior
import io.opentelemetry.kotlin.behavior.metrics.ExemplarFilterBehavior
import io.opentelemetry.kotlin.behavior.metrics.MeterProviderBehavior
import io.opentelemetry.kotlin.behavior.metrics.MetricReaderBehavior
import io.opentelemetry.kotlin.behavior.metrics.PeriodicMetricReaderBehavior
import io.opentelemetry.kotlin.behavior.metrics.PrometheusMetricExporterBehavior
import io.opentelemetry.kotlin.behavior.metrics.PullMetricExporterBehavior
import io.opentelemetry.kotlin.behavior.metrics.PullMetricReaderBehavior
import io.opentelemetry.kotlin.behavior.metrics.PushMetricExporterBehavior
import io.opentelemetry.kotlin.config.envar.reader.EnvVarReadResult
import io.opentelemetry.kotlin.config.envar.reader.EnvVarReadResult.Invalid
import io.opentelemetry.kotlin.config.envar.reader.EnvVarReadResult.Value
import io.opentelemetry.kotlin.config.envar.reader.EnvVarReadWarning
import io.opentelemetry.kotlin.config.envar.reader.ReportingEnvVarReader

/**
 * Maps `OTEL_METRICS_EXPORTER`, `OTEL_METRICS_EXEMPLAR_FILTER` and `OTEL_METRIC_EXPORT_MAX_BATCH_SIZE` onto
 * meter provider behavior, or null when none of them is set.
 *
 * `console` adds a periodic reader with a console exporter, and `prometheus` adds a pull reader
 * with a Prometheus exporter. `none` configures no readers. `otlp`, `otlp/stdout` and `logging`
 * are known but not supported yet, so they are left unset. Unknown names are ignored and reported
 * as warnings.
 *
 * https://opentelemetry.io/docs/specs/otel/configuration/sdk-environment-variables/#exporter-selection
 * https://opentelemetry.io/docs/specs/otel/configuration/sdk-environment-variables/#exemplar
 * https://opentelemetry.io/docs/specs/otel/configuration/sdk-environment-variables/#periodic-exporting-metricreader
 */
@OptIn(ExperimentalApi::class)
class MeterProviderEnvVars(
    private val reader: ReportingEnvVarReader,
) {

    fun toBehavior(): MeterProviderBehavior? {
        val maxExportBatchSize = reader.readNonNegativeInt(MAX_EXPORT_BATCH_SIZE, acceptZero = false)
        val exporters = reader.readStringAndTransform(METRICS_EXPORTER, ::parseExporters)
        val exemplarFilter = reader.readStringAndTransform(EXEMPLAR_FILTER, ::parseExemplarFilter)
        if (exporters == null && exemplarFilter == null && maxExportBatchSize == null) {
            return null
        }
        return MeterProviderBehavior(
            readers = exporters?.let { readers(it, maxExportBatchSize) },
            exemplarFilter = exemplarFilter,
        )
    }

    private fun readers(exporters: Set<String>, maxExportBatchSize: Int?): List<MetricReaderBehavior>? {
        val readers = buildList {
            if (CONSOLE in exporters) {
                add(
                    MetricReaderBehavior(
                        periodic = PeriodicMetricReaderBehavior(
                            maxExportBatchSize = maxExportBatchSize,
                            exporter = PushMetricExporterBehavior(console = ConsoleExporterBehavior()),
                        )
                    )
                )
            }
            if (PROMETHEUS in exporters) {
                add(
                    MetricReaderBehavior(
                        pull = PullMetricReaderBehavior(
                            exporter = PullMetricExporterBehavior(prometheus = PrometheusMetricExporterBehavior()),
                        )
                    )
                )
            }
        }
        // `none` alone means no readers. Exporters that are known but unsupported leave the readers unset.
        return readers.takeIf { it.isNotEmpty() || exporters == setOf(NONE) }
    }

    private fun parseExporters(value: String): EnvVarReadResult<Set<String>?> {
        val names = value.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val known = names.filter { it in KNOWN_EXPORTERS }.toSet()
        val unknown = names.filterNot { it in KNOWN_EXPORTERS }
        val warning = unknown.takeIf { it.isNotEmpty() }?.let {
            EnvVarReadWarning(METRICS_EXPORTER, "Unknown value ${it.joinToString { name -> "'$name'" }}; ignoring")
        }
        return when {
            known.isEmpty() && warning != null -> Invalid(warning)
            else -> Value(known, warning)
        }
    }

    private fun parseExemplarFilter(value: String): EnvVarReadResult<ExemplarFilterBehavior?> =
        when (value.trim().lowercase()) {
            "always_on" -> Value(ExemplarFilterBehavior.ALWAYS_ON)
            "always_off" -> Value(ExemplarFilterBehavior.ALWAYS_OFF)
            "trace_based" -> Value(ExemplarFilterBehavior.TRACE_BASED)
            else -> Invalid(EnvVarReadWarning(EXEMPLAR_FILTER, "Unknown value '$value'; ignoring"))
        }

    internal companion object {
        const val METRICS_EXPORTER = "OTEL_METRICS_EXPORTER"
        const val EXEMPLAR_FILTER = "OTEL_METRICS_EXEMPLAR_FILTER"
        const val MAX_EXPORT_BATCH_SIZE = "OTEL_METRIC_EXPORT_MAX_BATCH_SIZE"

        private const val CONSOLE = "console"
        private const val PROMETHEUS = "prometheus"
        private const val NONE = "none"
        private val KNOWN_EXPORTERS = setOf(CONSOLE, PROMETHEUS, NONE, "otlp", "otlp/stdout", "logging")
    }
}
