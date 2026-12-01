package com.raindroid.app.data.repo

import com.raindroid.app.data.db.ChecklistItem
import com.raindroid.app.data.db.PinnedNoteDao
import com.raindroid.app.data.db.PinnedNoteEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

data class ParsedSharedNote(
    val title: String,
    val body: String,
    val checklist: List<ChecklistItem>,
)

/**
 * Parses ACTION_SEND text/plain payloads (including Google Keep checklists) into structured notes.
 * Uses Unicode code points (\u2610 / \u2611) instead of literal characters to keep source emoji-free.
 */
object KeepShareParser {
    private val uncheckedPrefixes = listOf("[ ] ", "[] ", "- [ ] ", "* [ ] ", "\u2610 ")
    private val checkedPrefixes = listOf("[x] ", "[X] ", "- [x] ", "- [X] ", "* [x] ", "\u2611 ")

    fun parse(sharedSubject: String?, sharedText: String): ParsedSharedNote {
        val lines = sharedText.replace("\r\n", "\n").split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) {
            return ParsedSharedNote(
                title = sharedSubject?.trim()?.takeIf { it.isNotBlank() } ?: "Quick Note",
                body = "",
                checklist = emptyList(),
            )
        }

        val checklist = mutableListOf<ChecklistItem>()
        val bodyLines = mutableListOf<String>()

        lines.forEachIndexed { idx, line ->
            val checkedMatch = checkedPrefixes.firstOrNull { line.startsWith(it) }
            val uncheckedMatch = uncheckedPrefixes.firstOrNull { line.startsWith(it) }
            when {
                checkedMatch != null -> {
                    val itemText = line.removePrefix(checkedMatch).trim()
                    if (itemText.isNotEmpty()) {
                        checklist += ChecklistItem(id = "chk_$idx", text = itemText, checked = true)
                    }
                }
                uncheckedMatch != null -> {
                    val itemText = line.removePrefix(uncheckedMatch).trim()
                    if (itemText.isNotEmpty()) {
                        checklist += ChecklistItem(id = "chk_$idx", text = itemText, checked = false)
                    }
                }
                else -> bodyLines += line
            }
        }

        val resolvedTitle: String
        val resolvedBody: String
        if (!sharedSubject.isNullOrBlank()) {
            resolvedTitle = sharedSubject.trim()
            resolvedBody = bodyLines.joinToString("\n")
        } else if (bodyLines.isNotEmpty()) {
            resolvedTitle = bodyLines.first().take(80)
            resolvedBody = bodyLines.drop(1).joinToString("\n")
        } else {
            resolvedTitle = "Shared Checklist"
            resolvedBody = ""
        }

        return ParsedSharedNote(
            title = resolvedTitle,
            body = resolvedBody,
            checklist = checklist,
        )
    }
}

class NotesRepository(
    private val pinnedNoteDao: PinnedNoteDao,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val notesFlow: Flow<List<PinnedNoteEntity>> = pinnedNoteDao.observeAll()

    suspend fun getAll(): List<PinnedNoteEntity> = pinnedNoteDao.getAll()

    suspend fun getById(id: String): PinnedNoteEntity? = pinnedNoteDao.getById(id)

    fun decodeChecklist(checklistJson: String): List<ChecklistItem> =
        runCatching { json.decodeFromString<List<ChecklistItem>>(checklistJson) }.getOrDefault(emptyList())

    fun encodeChecklist(items: List<ChecklistItem>): String = json.encodeToString(items)

    suspend fun upsertNote(
        id: String? = null,
        title: String,
        body: String = "",
        checklist: List<ChecklistItem> = emptyList(),
        isPinned: Boolean = true,
        sourcePackage: String? = null,
    ): PinnedNoteEntity {
        val entity = PinnedNoteEntity(
            id = id ?: "note_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifBlank { "Untitled Note" },
            body = body.trim(),
            checklistJson = encodeChecklist(checklist),
            isPinned = isPinned,
            sourcePackage = sourcePackage,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        pinnedNoteDao.upsert(entity)
        return entity
    }

    suspend fun pinSharedText(
        subject: String?,
        text: String,
        sourcePackage: String? = null,
    ): PinnedNoteEntity {
        val parsed = KeepShareParser.parse(subject, text)
        return upsertNote(
            title = parsed.title,
            body = parsed.body,
            checklist = parsed.checklist,
            isPinned = true,
            sourcePackage = sourcePackage,
        )
    }

    suspend fun toggleChecklistItem(noteId: String, itemId: String): PinnedNoteEntity? {
        val existing = pinnedNoteDao.getById(noteId) ?: return null
        val updatedItems = decodeChecklist(existing.checklistJson).map { item ->
            if (item.id == itemId) item.copy(checked = !item.checked) else item
        }
        val updated = existing.copy(
            checklistJson = encodeChecklist(updatedItems),
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        pinnedNoteDao.upsert(updated)
        return updated
    }

    suspend fun togglePinned(noteId: String): PinnedNoteEntity? {
        val existing = pinnedNoteDao.getById(noteId) ?: return null
        val updated = existing.copy(
            isPinned = !existing.isPinned,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        pinnedNoteDao.upsert(updated)
        return updated
    }

    suspend fun deleteNote(noteId: String) {
        pinnedNoteDao.deleteById(noteId)
    }

    suspend fun ensureStarterNoteSeeded() {
        if (pinnedNoteDao.getAll().isNotEmpty()) return
        upsertNote(
            title = "RainDroid Launch Pad",
            body = "Tap checkboxes right from your home-screen widget.",
            checklist = listOf(
                ChecklistItem("starter_1", "Try Obsidian HUD frameless skin", false),
                ChecklistItem("starter_2", "Customize tiles in Widget Canvas", false),
                ChecklistItem("starter_3", "Open Command Palette (Ctrl+K)", false),
            ),
            isPinned = true,
        )
    }
}
