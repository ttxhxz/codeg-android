package app.codeg.android.feature.sessions

import app.codeg.android.core.model.AgentType
import app.codeg.android.core.model.ConversationStatus
import app.codeg.android.core.model.ConversationSummary
import app.codeg.android.core.model.ConversationTag
import app.codeg.android.core.model.FolderDetail
import app.codeg.android.feature.tags.TagFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** Client-side `showCompleted` and the empty-state derivations on [SessionListUiState]. */
class ShowCompletedFilterTest {

    private fun conv(
        id: Int,
        folderId: Int = 1,
        status: ConversationStatus = ConversationStatus.IN_PROGRESS,
        pinnedAt: Long? = null,
        tags: List<Int> = emptyList(),
    ) = ConversationSummary(
        id = id,
        folderId = folderId,
        agentType = AgentType.CLAUDE_CODE,
        status = status,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.ofEpochSecond(id.toLong()),
        pinnedAt = pinnedAt?.let { Instant.ofEpochSecond(it) },
        tagIds = tags,
    )

    private val folders = listOf(FolderDetail(id = 1, name = "App", path = "/work/app"))
    private val tags = mapOf(9 to ConversationTag(id = 9, name = "bug", color = "#cf222e"))

    private fun ids(showCompleted: Boolean, convs: List<ConversationSummary>, filter: TagFilter = TagFilter.NONE) =
        buildSessionSections(folders, convs, tags, filter = filter, showCompleted = showCompleted)
            .flatMap { it.rows.map { row -> row.conversation.id } }

    @Test
    fun `completed is hidden by default and restored when enabled`() {
        val convs = listOf(
            conv(1, status = ConversationStatus.COMPLETED),
            conv(2, status = ConversationStatus.CANCELLED),
            conv(3, status = ConversationStatus.IN_PROGRESS),
            conv(4, status = ConversationStatus.PENDING_REVIEW),
            conv(5, status = ConversationStatus.OTHER),
        )
        assertEquals(listOf(5, 4, 3, 2), ids(false, convs)) // folder rows: updatedAt desc
        assertEquals(listOf(5, 4, 3, 2, 1), ids(true, convs))
    }

    @Test
    fun `pinned completed is hidden too and comes back in pinned order`() {
        val convs = listOf(
            conv(1, status = ConversationStatus.COMPLETED, pinnedAt = 200),
            conv(2, status = ConversationStatus.COMPLETED, pinnedAt = 100),
            conv(3, status = ConversationStatus.IN_PROGRESS),
        )
        assertFalse(buildSessionSections(folders, convs, showCompleted = false).any { it.id == "pinned" })
        val shown = buildSessionSections(folders, convs, showCompleted = true)
        assertEquals(listOf(1, 2), shown.first { it.id == "pinned" }.rows.map { it.conversation.id })
    }

    @Test
    fun `tag filter still applies after completed is hidden`() {
        val convs = listOf(
            conv(1, status = ConversationStatus.COMPLETED, tags = listOf(9)),
            conv(2, tags = listOf(9)),
            conv(3, tags = emptyList()),
        )
        assertEquals(listOf(2), ids(false, convs, TagFilter(tagIds = listOf(9))))
        assertEquals(listOf(2, 1), ids(true, convs, TagFilter(tagIds = listOf(9))))
        // All filter sections are dropped, not left as empty headers.
        assertEquals(emptyList<String>(), ids(true, convs, TagFilter(tagIds = listOf(999))))
    }

    @Test
    fun `empty folder headers remain when hiding completed with no tag filter`() {
        val sections = buildSessionSections(folders, listOf(conv(1, status = ConversationStatus.COMPLETED)), showCompleted = false)
        assertEquals(listOf("folder-1"), sections.map { it.id })
        assertEquals(0, sections.single().count)
    }

    @Test
    fun `ui state distinguishes raw empty, completed-hidden, and tag-only empty`() {
        val completed = conv(1, status = ConversationStatus.COMPLETED)
        val live = conv(2)
        val tag = TagFilter(tagIds = listOf(9))

        val rawEmpty = SessionListUiState(hasLoaded = true)
        assertTrue(rawEmpty.isEmpty)
        assertFalse(rawEmpty.hasHiddenCompleted)
        assertFalse(rawEmpty.allHiddenByCompleted)

        val hidden = SessionListUiState(hasLoaded = true, conversations = listOf(completed))
        assertFalse(hidden.isEmpty)
        assertTrue(hidden.hasHiddenCompleted)
        assertTrue(hidden.allHiddenByCompleted)
        assertTrue(hidden.copy(showCompleted = true).let { !it.allHiddenByCompleted && it.visibleConversations.size == 1 })

        val tagOnly = SessionListUiState(
            hasLoaded = true,
            conversations = listOf(live.copy(tagIds = emptyList())),
            tags = listOf(ConversationTag(id = 9, name = "bug", color = "#cf222e")),
            tagFilter = TagFilter(tagIds = listOf(9)),
        )
        // An active filter can hide every live conversation; it must not masquerade as the
        // completed-only empty state, and clearing the filter brings the row back.
        assertTrue(tagOnly.activeFilter.isActive)
        assertTrue(tagOnly.visibleConversations.isEmpty())
        assertTrue(tagOnly.copy(tagFilter = TagFilter.NONE).visibleConversations.single().id == 2)

        val both = SessionListUiState(
            hasLoaded = true,
            conversations = listOf(completed, live.copy(tagIds = emptyList())),
            tags = listOf(ConversationTag(id = 9, name = "bug", color = "#cf222e")),
            tagFilter = TagFilter(tagIds = listOf(9)),
        )
        assertTrue(both.hasHiddenCompleted)
        // Hiding completed wins so the user can always reach the toggle from the empty state.
        assertTrue(both.allHiddenByCompleted)
    }
}
