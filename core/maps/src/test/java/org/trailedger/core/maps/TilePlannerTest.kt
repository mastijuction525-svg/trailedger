package org.trailedger.core.maps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.trailedger.core.model.MapLayerKind
import org.trailedger.core.model.MapProviderDefinition

class TilePlannerTest {
    private val provider = MapProviderDefinition(
        id = "test",
        name = "Test",
        layerKind = MapLayerKind.STREET,
        styleUrl = "https://example.invalid/style.json",
        attribution = "test",
        licenseName = "test",
        licenseUrl = "https://example.invalid"
    )

    @Test
    fun plan_coversRingsAndRespectsTileBudget() {
        val plans = TilePlanner.plan(48.8566, 2.3522, 90f, 50, provider)
        assertTrue(plans.isNotEmpty())
        assertTrue(plans.all { it.chunk.totalTiles <= provider.maxTilesPerDownload })
        assertTrue(plans.all { it.chunk.priorityRing in 0..3 })
        assertTrue(plans.first().score <= plans.last().score)
    }

    @Test
    fun headingPriorsPushAheadChunksHigher() {
        val north = TilePlanner.plan(0.0, 0.0, 0f, 15, provider)
        val south = TilePlanner.plan(0.0, 0.0, 180f, 15, provider)
        val northAhead = north.first { it.chunk.priorityRing == 1 }
        val southAhead = south.first { it.chunk.priorityRing == 1 }
        assertEquals(northAhead.chunk.x, southAhead.chunk.x)
        assertTrue(northAhead.score != southAhead.score)
    }

    @Test
    fun defaultProviderDoesNotAllowAutomaticPrefetch() {
        assertTrue(DefaultProviders.openFreeMap.isNotEmpty())
        assertTrue(DefaultProviders.openFreeMap.all { !it.allowsBackgroundPrefetch })
        assertTrue(DefaultProviders.openFreeMap.all { it.allowsOfflineDownload })
    }
}
