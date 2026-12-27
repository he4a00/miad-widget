package app.miad.countdown.data

import android.util.Base64
import org.json.JSONObject

/**
 * Compact shareable theme preset codec: encodes/decodes Miad's visual style
 * (theme, accent, layout, finish, progress bar, radius, opacity, art visibility)
 * into a copyable `MIAD-STYLE:<base64>` string.
 */
object ThemePresetCodec {
    private const val PREFIX = "MIAD-STYLE:"

    fun encode(config: MiadConfig): String {
        val json = JSONObject().apply {
            put("v", 1)
            put("t", config.theme.id)
            if (config.customAccentArgb != null) put("a", config.customAccentArgb)
            put("l", config.layoutStyle.name)
            put("f", config.surfaceFinish.name)
            put("p", config.progressStyle.name)
            put("r", config.cornerRadiusDp.toDouble())
            put("o", config.glassOpacity.toDouble())
            put("v2", config.artVisibility.toDouble())
            put("b", config.heroBold)
            put("d", config.daylightAdaptive)
        }.toString()
        val b64 = Base64.encodeToString(json.toByteArray(Charsets.UTF_8), Base64.NO_WRAP or Base64.URL_SAFE)
        return "$PREFIX$b64"
    }

    fun decode(rawInput: String, baseConfig: MiadConfig): MiadConfig? {
        return try {
            val trimmed = rawInput.trim()
            val payload = if (trimmed.startsWith(PREFIX, ignoreCase = true)) {
                trimmed.substring(PREFIX.length).trim()
            } else {
                return null
            }
            val decodedBytes = Base64.decode(payload, Base64.URL_SAFE or Base64.DEFAULT)
            val o = JSONObject(String(decodedBytes, Charsets.UTF_8))
            baseConfig.copy(
                theme = WidgetTheme.fromId(o.optString("t")),
                customAccentArgb = if (o.has("a") && !o.isNull("a")) o.getInt("a") else null,
                layoutStyle = WidgetLayoutStyle.entries.firstOrNull { it.name == o.optString("l") } ?: baseConfig.layoutStyle,
                surfaceFinish = SurfaceFinish.entries.firstOrNull { it.name == o.optString("f") } ?: baseConfig.surfaceFinish,
                progressStyle = ProgressStyle.entries.firstOrNull { it.name == o.optString("p") } ?: baseConfig.progressStyle,
                cornerRadiusDp = o.optDouble("r", baseConfig.cornerRadiusDp.toDouble()).toFloat().coerceIn(8f, 36f),
                glassOpacity = o.optDouble("o", baseConfig.glassOpacity.toDouble()).toFloat().coerceIn(0.45f, 1.0f),
                artVisibility = o.optDouble("v2", baseConfig.artVisibility.toDouble()).toFloat().coerceIn(0f, 1.0f),
                heroBold = o.optBoolean("b", baseConfig.heroBold),
                daylightAdaptive = o.optBoolean("d", baseConfig.daylightAdaptive)
            )
        } catch (_: Exception) {
            null
        }
    }
}
