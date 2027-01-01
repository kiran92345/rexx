package com.rexx.agent.ui

import com.rexx.agent.core.model.AppLanguage
import com.rexx.agent.core.model.CommandSource
import com.rexx.agent.core.model.HistoryItem
import com.rexx.agent.ui.screens.HistoryFilter
import com.rexx.agent.ui.screens.filterHistoryItems
import com.rexx.agent.ui.screens.formatHistoryTimestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryScreenHelpersTest {

    @Test
    fun formatsRelativeTimestampsAndFallback() {
        val now = 1_700_000_000_000L
        assertEquals("Legacy label", formatHistoryTimestamp(epochMs = 0L, nowMs = now, fallback = "Legacy label"))
        assertEquals("Just now", formatHistoryTimestamp(epochMs = now - 15_000L, nowMs = now))
        assertEquals("5m ago", formatHistoryTimestamp(epochMs = now - 5 * 60_000L, nowMs = now))
        assertEquals("3h ago", formatHistoryTimestamp(epochMs = now - 3 * 3_600_000L, nowMs = now))
        val older = formatHistoryTimestamp(epochMs = now - 2 * 86_400_000L, nowMs = now)
        assertTrue(older.contains(","))
    }

    @Test
    fun filtersHistoryBySourceFailureAndQuery() {
        val items = listOf(
            HistoryItem("1", "Open YouTube", "Opening YouTube.", AppLanguage.ENGLISH, CommandSource.RULE_ENGINE, "Just now", true, timestampEpochMs = 1L),
            HistoryItem("2", "Mystery ask", "Couldn't match.", AppLanguage.ENGLISH, CommandSource.GEMINI_PROXY, "Just now", false, timestampEpochMs = 2L),
            HistoryItem("3", "Good morning", "Finished routine.", AppLanguage.ENGLISH, CommandSource.ROUTINE, "Just now", true, timestampEpochMs = 3L)
        )
        assertEquals(3, filterHistoryItems(items, "", HistoryFilter.ALL).size)
        assertEquals(listOf("1"), filterHistoryItems(items, "", HistoryFilter.LOCAL).map { it.id })
        assertEquals(listOf("2"), filterHistoryItems(items, "", HistoryFilter.AI).map { it.id })
        assertEquals(listOf("3"), filterHistoryItems(items, "", HistoryFilter.ROUTINE).map { it.id })
        assertEquals(listOf("2"), filterHistoryItems(items, "", HistoryFilter.FAILED).map { it.id })
        assertEquals(listOf("1"), filterHistoryItems(items, "youtube", HistoryFilter.ALL).map { it.id })
        assertEquals(listOf("3"), filterHistoryItems(items, "routine", HistoryFilter.ALL).map { it.id })
    }
}
