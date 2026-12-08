package com.paperink.core.data.translate

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The rule for fetching a language model: both the person's agreement and Wi-Fi, never one alone.
 *
 * These are the cases the old code got backwards. Consent on mobile data must not download, and
 * being on Wi-Fi must not stand in for consent. A model already on the phone needs neither.
 */
class TranslationPlanTest {

    @Test
    fun `models already here translate with no network at all`() {
        assertEquals(
            TranslationPlan.TRANSLATE,
            planFor(modelsHere = true, allowDownload = false, onWifi = false, online = false),
        )
    }

    @Test
    fun `consent on mobile data waits for wi-fi`() {
        assertEquals(
            TranslationPlan.WAIT_FOR_WIFI,
            planFor(modelsHere = false, allowDownload = true, onWifi = false, online = true),
        )
    }

    @Test
    fun `wi-fi without consent still asks first`() {
        assertEquals(
            TranslationPlan.ASK_FIRST,
            planFor(modelsHere = false, allowDownload = false, onWifi = true, online = true),
        )
    }

    @Test
    fun `consent and wi-fi download the model`() {
        assertEquals(
            TranslationPlan.DOWNLOAD_THEN_TRANSLATE,
            planFor(modelsHere = false, allowDownload = true, onWifi = true, online = true),
        )
    }

    @Test
    fun `no connection is said plainly rather than blamed on wi-fi`() {
        assertEquals(
            TranslationPlan.NO_NETWORK,
            planFor(modelsHere = false, allowDownload = true, onWifi = false, online = false),
        )
        assertEquals(
            TranslationPlan.NO_NETWORK,
            planFor(modelsHere = false, allowDownload = false, onWifi = false, online = false),
        )
    }
}
