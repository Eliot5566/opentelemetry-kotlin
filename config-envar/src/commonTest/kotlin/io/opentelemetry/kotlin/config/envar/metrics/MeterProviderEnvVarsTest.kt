package io.opentelemetry.kotlin.config.envar.metrics

import io.opentelemetry.kotlin.behavior.ConsoleExporterBehavior
import io.opentelemetry.kotlin.behavior.metrics.ExemplarFilterBehavior
import io.opentelemetry.kotlin.behavior.metrics.MeterProviderBehavior
import io.opentelemetry.kotlin.behavior.metrics.MetricReaderBehavior
import io.opentelemetry.kotlin.behavior.metrics.PeriodicMetricReaderBehavior
import io.opentelemetry.kotlin.behavior.metrics.PrometheusMetricExporterBehavior
import io.opentelemetry.kotlin.behavior.metrics.PullMetricExporterBehavior
import io.opentelemetry.kotlin.behavior.metrics.PullMetricReaderBehavior
import io.opentelemetry.kotlin.behavior.metrics.PushMetricExporterBehavior
import io.opentelemetry.kotlin.config.envar.reader.EnvVarReadWarning
import io.opentelemetry.kotlin.config.envar.reader.reportingEnvVarReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class MeterProviderEnvVarsTest {

    private val consoleReader = MetricReaderBehavior(
        periodic = PeriodicMetricReaderBehavior(
            exporter = PushMetricExporterBehavior(console = ConsoleExporterBehavior()),
        )
    )

    private val prometheusReader = MetricReaderBehavior(
        pull = PullMetricReaderBehavior(
            exporter = PullMetricExporterBehavior(prometheus = PrometheusMetricExporterBehavior()),
        )
    )

    @Test
    fun `should leave meter provider unset when environment configures nothing`() {
        assertNull(toBehavior(getEnvVar = { null }))
    }

    @Test
    fun `should map console and prometheus exporters to readers`() {
        val env = mapOf(MeterProviderEnvVars.METRICS_EXPORTER to "console, Prometheus")
        assertEquals(MeterProviderBehavior(readers = listOf(consoleReader, prometheusReader)), toBehavior(env::get))
    }

    @Test
    fun `should apply max export batch size to the periodic reader`() {
        val env = mapOf(
            MeterProviderEnvVars.METRICS_EXPORTER to "console",
            MeterProviderEnvVars.MAX_EXPORT_BATCH_SIZE to "256",
        )
        val periodic = toBehavior(env::get)?.readers?.single()?.periodic
        assertEquals(256, periodic?.maxExportBatchSize)
    }

    @Test
    fun `should configure no readers for none`() {
        val env = mapOf(MeterProviderEnvVars.METRICS_EXPORTER to "none")
        assertEquals(MeterProviderBehavior(readers = emptyList()), toBehavior(env::get))
    }

    @Test
    fun `should leave readers unset for known but unsupported exporters`() {
        listOf("otlp", "otlp/stdout", "logging").forEach { name ->
            val warnings = mutableListOf<EnvVarReadWarning>()
            val env = mapOf(MeterProviderEnvVars.METRICS_EXPORTER to name)
            assertEquals(MeterProviderBehavior(), toBehavior(env::get, warnings::add))
            assertEquals(emptyList(), warnings)
        }
    }

    @Test
    fun `should warn about unknown exporters and keep known ones`() {
        val warnings = mutableListOf<EnvVarReadWarning>()
        val env = mapOf(MeterProviderEnvVars.METRICS_EXPORTER to "console,not_an_exporter")
        assertEquals(MeterProviderBehavior(readers = listOf(consoleReader)), toBehavior(env::get, warnings::add))
        assertEquals(MeterProviderEnvVars.METRICS_EXPORTER, warnings.single().name)
    }

    @Test
    fun `should map exemplar filters`() {
        mapOf(
            "always_on" to ExemplarFilterBehavior.ALWAYS_ON,
            "always_off" to ExemplarFilterBehavior.ALWAYS_OFF,
            "TRACE_BASED" to ExemplarFilterBehavior.TRACE_BASED,
        ).forEach { (value, expected) ->
            val env = mapOf(MeterProviderEnvVars.EXEMPLAR_FILTER to value)
            assertEquals(MeterProviderBehavior(exemplarFilter = expected), toBehavior(env::get))
        }
    }

    @Test
    fun `should warn about an unknown exemplar filter`() {
        val warnings = mutableListOf<EnvVarReadWarning>()
        val env = mapOf(MeterProviderEnvVars.EXEMPLAR_FILTER to "sometimes")
        assertNull(toBehavior(env::get, warnings::add)?.exemplarFilter)
        assertEquals(MeterProviderEnvVars.EXEMPLAR_FILTER, warnings.single().name)
    }

    @Test
    fun `should warn about an invalid max export batch size`() {
        val warnings = mutableListOf<EnvVarReadWarning>()
        val env = mapOf(MeterProviderEnvVars.MAX_EXPORT_BATCH_SIZE to "0")
        toBehavior(env::get, warnings::add)
        assertEquals(MeterProviderEnvVars.MAX_EXPORT_BATCH_SIZE, warnings.single().name)
    }

    private fun toBehavior(
        getEnvVar: (String) -> String?,
        onWarning: (EnvVarReadWarning) -> Unit = {},
    ) = MeterProviderEnvVars(reportingEnvVarReader(getEnvVar, onWarning)).toBehavior()
}
