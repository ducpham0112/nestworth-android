package dev.ducpham.nestworth.filter

import org.json.JSONArray
import org.json.JSONObject

/**
 * Converts notification data (already flattened from Bundles into maps/lists/primitives) into JSON for the
 * backend's parser-analysis log. Strings are capped, nesting and size are bounded so one odd notification cannot
 * produce an oversized payload (backend limit: 64 KB for `raw`).
 */
object RawNotification {
    const val MAX_STRING = 4000
    const val MAX_ITEMS = 100
    private const val MAX_DEPTH = 5
    const val MAX_BYTES = 60_000

    fun toJson(value: Any?, depth: Int = 0): Any = when {
        value == null -> JSONObject.NULL
        depth > MAX_DEPTH -> "<nested>"
        value is Boolean || value is Int || value is Long || value is Short || value is Byte -> value
        value is Float -> if (value.isFinite()) value.toDouble() else value.toString()
        value is Double -> if (value.isFinite()) value else value.toString()
        value is CharSequence -> value.toString().take(MAX_STRING)
        value is Map<*, *> -> JSONObject().apply {
            value.entries.take(MAX_ITEMS).forEach { (k, v) -> put(k.toString().take(200), toJson(v, depth + 1)) }
        }
        value is Iterable<*> -> JSONArray().apply { value.take(MAX_ITEMS).forEach { put(toJson(it, depth + 1)) } }
        value is Array<*> -> toJson(value.toList(), depth)
        value is IntArray -> toJson(value.toList(), depth)
        value is LongArray -> toJson(value.toList(), depth)
        value is BooleanArray -> toJson(value.toList(), depth)
        else -> "<${value.javaClass.simpleName}>"
    }

    /** Drops the largest string fields until the JSON fits [MAX_BYTES]; keeps the structure readable. */
    fun bounded(obj: JSONObject): JSONObject {
        var json = obj
        while (json.toString().toByteArray().size > MAX_BYTES) {
            val extras = json.optJSONObject("extras") ?: return JSONObject().put("truncated", true)
            val biggest = extras.keys().asSequence().maxByOrNull { extras.opt(it).toString().length }
                ?: return JSONObject().put("truncated", true)
            extras.put(biggest, "<dropped: too large>")
            json.put("truncated", true)
        }
        return json
    }
}
