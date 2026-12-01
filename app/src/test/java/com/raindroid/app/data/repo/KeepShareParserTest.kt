package com.raindroid.app.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepShareParserTest {

    @Test
    fun parsesMarkdownAndKeepCheckboxesIntoStructuredChecklist() {
        val shared = listOf(
            "Weekend Prep",
            "[ ] Pick up groceries",
            "[x] Charge laptop",
            "\u2610 Water plants",
            "\u2611 Backup RainDroid",
            "Notes for Sunday morning",
        ).joinToString("\n")

        val parsed = KeepShareParser.parse(sharedSubject = null, sharedText = shared)
        assertEquals("Weekend Prep", parsed.title)
        assertEquals("Notes for Sunday morning", parsed.body)
        assertEquals(4, parsed.checklist.size)
        assertEquals("Pick up groceries", parsed.checklist[0].text)
        assertFalse(parsed.checklist[0].checked)
        assertEquals("Charge laptop", parsed.checklist[1].text)
        assertTrue(parsed.checklist[1].checked)
        assertEquals("Water plants", parsed.checklist[2].text)
        assertFalse(parsed.checklist[2].checked)
        assertEquals("Backup RainDroid", parsed.checklist[3].text)
        assertTrue(parsed.checklist[3].checked)
    }

    @Test
    fun respectsExplicitSharedSubjectWhenPresent() {
        val parsed = KeepShareParser.parse(
            sharedSubject = "Release Tasks",
            sharedText = "- [ ] Run lintDebug\n- [x] Verify APK",
        )
        assertEquals("Release Tasks", parsed.title)
        assertEquals(2, parsed.checklist.size)
    }
}
