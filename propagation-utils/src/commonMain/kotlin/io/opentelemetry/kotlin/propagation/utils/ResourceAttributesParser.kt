package io.opentelemetry.kotlin.propagation.utils

/**
 * Parses a comma-separated list of resource attributes, the format of `OTEL_RESOURCE_ATTRIBUTES` and of
 * `resource.attributes_list` in a declarative config file.
 *
 * Each entry is split on its first `=`, so values may contain unencoded `=` characters. Empty
 * entries (e.g. from a trailing comma) are skipped. Keys and values may be percent-encoded, and
 * may also contain raw non-ASCII text, which is kept as is.
 *
 * Returns null when [value] does not conform to the format, in which case the spec requires the
 * entire value to be discarded. [onError] then receives the reason.
 *
 * https://opentelemetry.io/docs/specs/otel/resource/sdk/#specifying-resource-information-via-an-environment-variable
 */
fun parseResourceAttributes(value: String, onError: (String) -> Unit = {}): Map<String, String>? {
    val attributes = mutableMapOf<String, String>()
    for (rawEntry in value.split(ENTRY_DELIMITER)) {
        val entry = rawEntry.trim(SPACE, HORIZONTAL_TAB)
        if (entry.isEmpty()) {
            continue
        }
        val separatorIndex = entry.indexOf(KEY_VALUE_DELIMITER)
        if (separatorIndex <= 0) {
            onError("Invalid entry \"$entry\": missing or empty key before '='.")
            return null
        }

        val rawKey = entry.substring(0, separatorIndex).trim(SPACE, HORIZONTAL_TAB)
        val key = percentDecodeUtf8(rawKey)
        if (key.isNullOrEmpty()) {
            onError("Invalid entry: key \"$rawKey\" is empty or malformed after percent-decoding.")
            return null
        }
        val attributeValue = percentDecodeUtf8(entry.substring(separatorIndex + 1).trim(SPACE, HORIZONTAL_TAB))
        if (attributeValue == null) {
            onError("Invalid entry: value for key \"$key\" contains a malformed percent-encoded sequence.")
            return null
        }

        attributes[key] = attributeValue
    }
    return attributes
}

/**
 * Decodes `%HH` sequences in [value] as UTF-8 bytes. Characters that are not part of a `%HH`
 * sequence, including non-ASCII ones, are kept as they are. Returns null if [value] contains a
 * malformed sequence.
 */
internal fun percentDecodeUtf8(value: String): String? {
    if (!value.contains(PERCENT)) {
        return value
    }
    val bytes = mutableListOf<Byte>()
    var i = 0
    while (i < value.length) {
        if (value[i] == PERCENT) {
            if (i + 2 >= value.length) {
                return null
            }
            val hi = value[i + 1].hexDigitValue()
            val lo = value[i + 2].hexDigitValue()
            if (hi < 0 || lo < 0) {
                return null
            }
            bytes += ((hi shl HEX_SHIFT) or lo).toByte()
            i += PERCENT_SEQUENCE_LENGTH
        } else {
            // Copy the run up to the next '%' as UTF-8, so surrogate pairs stay together.
            val end = value.indexOf(PERCENT, i).takeIf { it >= 0 } ?: value.length
            value.substring(i, end).encodeToByteArray().forEach { bytes += it }
            i = end
        }
    }
    return bytes.toByteArray().decodeToString()
}

private const val ENTRY_DELIMITER = ','
private const val KEY_VALUE_DELIMITER = '='
private const val SPACE = ' '
private const val HORIZONTAL_TAB = '\t'
private const val PERCENT = '%'
private const val HEX_SHIFT = 4
private const val PERCENT_SEQUENCE_LENGTH = 3
