package com.raindroid.app.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandPaletteEngineTest {

    private val sampleIndex = PaletteIndexData(
        apps = listOf(
            "com.spotify.music" to "Spotify",
            "com.google.android.keep" to "Google Keep",
            "com.android.chrome" to "Chrome",
        ),
        folders = listOf("f1" to "Media Deck", "f2" to "Work Tools"),
        notes = listOf(Triple("n1", "Grocery List", "Milk, Eggs, Bread")),
        shortcuts = listOf(Triple("s1", "RainDroid Repo", "https://github.com/Tortugas12/RainDroid")),
    )

    @Test
    fun evaluatesInlineArithmeticExpressions() {
        val r1 = CommandPaletteEngine.evaluateMathOrUnit("=128*4")
        assertNotNull(r1)
        assertEquals("512", r1?.formattedAnswer)

        val r2 = CommandPaletteEngine.evaluateMathOrUnit("(10 + 5) * 2 - 4 / 2")
        assertNotNull(r2)
        assertEquals("28", r2?.formattedAnswer)
    }

    @Test
    fun evaluatesUnitConversions() {
        val temp = CommandPaletteEngine.evaluateMathOrUnit("=32f to c")
        assertEquals("0 °C", temp?.formattedAnswer)

        val dist = CommandPaletteEngine.evaluateMathOrUnit("10km to mi")
        assertTrue(dist?.formattedAnswer?.startsWith("6.2137") == true)
    }

    @Test
    fun parsesNoteAndTodoQuickCaptureCommands() {
        val note = CommandPaletteEngine.parseQuickCapture("note: Call dentist at 3pm")
        assertNotNull(note)
        assertEquals("Call dentist at 3pm", note?.noteTitle)
        assertTrue(note?.checklistItems?.isEmpty() == true)

        val todo = CommandPaletteEngine.parseQuickCapture("todo: milk, eggs, coffee")
        assertNotNull(todo)
        assertEquals(listOf("milk", "eggs", "coffee"), todo?.checklistItems)
    }

    @Test
    fun fuzzySearchRanksFoldersAppsNotesAndShortcuts() {
        val results = CommandPaletteEngine.query("spot", sampleIndex)
        assertTrue(results.first() is CommandResultItem.LaunchApp)
        assertEquals("Spotify", results.first().title)

        val folderResults = CommandPaletteEngine.query("media", sampleIndex)
        assertTrue(folderResults.any { it is CommandResultItem.OpenFolder && it.folderId == "f1" })

        val noteResults = CommandPaletteEngine.query("grocery", sampleIndex)
        assertTrue(noteResults.any { it is CommandResultItem.OpenNote && it.noteId == "n1" })
    }
}
