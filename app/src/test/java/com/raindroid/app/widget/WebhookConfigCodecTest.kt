package com.raindroid.app.widget

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies WebhookTileConfig serialization/deserialization and backward-compatible decoding
 * of rev_01 GridCanvasSpec JSON (which lacked stackedModules & activeStackIndex fields).
 */
class WebhookConfigCodecTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun webhookTileConfigRoundTripsCleanly() {
        val original = WebhookTileConfig(
            label = "Unraid Restart Plex",
            url = "https://home.example.local/api/webhook/restart_plex",
            httpMethod = "POST",
            authHeaderName = "Authorization",
            authHeaderValue = "Bearer secret-local-token",
            pingUrl = "https://home.example.local/health",
            lastStatusCode = 200,
            lastStatusLabel = "200 OK",
            lastCheckedEpochMs = 1_760_000_000_000L,
        )

        val encoded = TileConfigCodec.encodeWebhook(original)
        val decoded = TileConfigCodec.decodeWebhook(encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun backwardCompatibleDecodingOfRev01GridCanvasSpecJson() {
        val rev01Json = """
            {
              "columnsPhone": 4,
              "columnsDesktop": 6,
              "minRows": 3,
              "tiles": [
                {
                  "id": "legacy_clock",
                  "moduleType": "CLOCK",
                  "col": 0,
                  "row": 0,
                  "colSpan": 2,
                  "rowSpan": 1
                },
                {
                  "id": "legacy_media",
                  "moduleType": "MEDIA",
                  "col": 0,
                  "row": 1,
                  "colSpan": 4,
                  "rowSpan": 1
                }
              ]
            }
        """.trimIndent()

        val decoded = json.decodeFromString<GridCanvasSpec>(rev01Json)
        assertEquals(2, decoded.tiles.size)
        val clockTile = decoded.tiles[0]
        assertEquals(WidgetModuleType.CLOCK, clockTile.moduleType)
        assertTrue(clockTile.stackedModules.isEmpty())
        assertEquals(0, clockTile.activeStackIndex)
        assertEquals(WidgetModuleType.CLOCK, clockTile.effectiveModuleType())
    }
}
