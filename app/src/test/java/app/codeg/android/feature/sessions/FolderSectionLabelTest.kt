package app.codeg.android.feature.sessions

import app.codeg.android.core.model.AgentType
import app.codeg.android.core.model.ConversationStatus
import app.codeg.android.core.model.ConversationSummary
import app.codeg.android.core.model.FolderDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** Same-named folder headers must carry stable, distinguishable path hints. */
class FolderSectionLabelTest {

    private fun folder(id: Int, name: String, path: String, kind: String? = null) =
        FolderDetail(id = id, name = name, path = path, kind = kind)

    private fun conv(id: Int, folderId: Int, status: ConversationStatus = ConversationStatus.IN_PROGRESS) =
        ConversationSummary(
            id = id,
            folderId = folderId,
            agentType = AgentType.CLAUDE_CODE,
            status = status,
            createdAt = Instant.EPOCH,
            updatedAt = Instant.ofEpochSecond(id.toLong()),
        )

    private fun label(id: Int, name: String, path: String) =
        buildFolderSectionLabels(listOf(folder(id, name, path), folder(id + 100, name, "/other/$id")))[id]!!

    @Test
    fun `a unique name keeps the exact original header`() {
        val folders = listOf(folder(1, "Solo", "/a/b"))
        assertTrue(buildFolderSectionLabels(folders).isEmpty())
        val section = buildSessionSections(folders, listOf(conv(10, 1))).single()
        assertEquals("Solo", (section.kind as SectionKind.Folder).displayLabel)
    }

    @Test
    fun `same names get the last two path segments and an 8 digit hash`() {
        val folders = listOf(
            folder(1, "app", "/work/team/app/"),
            folder(2, "app", """/work\other\\app"""),
        )
        val labels = buildFolderSectionLabels(folders)
        assertEquals(listOf(1, 2), labels.keys.sorted())
        assertEquals(2, labels.values.size.toLong())
        assertNotEquals(labels[1], labels[2])
        for (label in labels.values) {
            assertTrue(label.startsWith("app · "))
            assertTrue("label must end in an 8-digit hash: $label", Regex(""" · [0-9a-f]{8}$""").containsMatchIn(label))
        }
        assertTrue(labels[1]!!.contains("team/app"))
        assertTrue(labels[2]!!.contains("other/app"))
    }

    @Test
    fun `path normalization is stable across separators and repeated calls`() {
        val a = folder(1, "app", "/root//team/app/")
        val b = folder(2, "app", "\\root\\team\\app")
        val first = buildFolderSectionLabels(listOf(a, b))
        val second = buildFolderSectionLabels(listOf(b, a))
        assertEquals(first, second)
        // With the same tail AND the same normalized path, the id fallback separates them.
        assertTrue(first[1]!!.contains("#1"))
        assertTrue(first[2]!!.contains("#2"))
        assertNotEquals(first[1], first[2])
    }

    @Test
    fun `same tail but different paths still distinguish via the id fallback`() {
        val labels = buildFolderSectionLabels(
            listOf(folder(7, "app", "/x/team/app"), folder(8, "app", "/y/team/app")),
        )
        // The tail alone is identical; the different path hashes still separate them, so the
        // id fallback is intentionally not applied (it is reserved for full suffix collisions).
        assertTrue(labels[7]!!.contains("team/app"))
        assertNotEquals(labels[7], labels[8])
    }

    @Test
    fun `personal folders participate in disambiguation without becoming a section`() {
        val folders = listOf(
            folder(1, "app", "/work/team/app"),
            folder(2, "app", "/work/personal/app", kind = "personal"),
        )
        val labels = buildFolderSectionLabels(folders)
        assertEquals(2, labels.size)
        val sections = buildSessionSections(folders, listOf(conv(10, 1), conv(20, 2)))
        assertEquals(listOf("folder-1"), sections.map { it.id })
        assertTrue((sections.single().kind as SectionKind.Folder).displayLabel.contains("team/app"))
    }

    @Test
    fun `section ids stay folder id based and section labels are distinct`() {
        val folders = listOf(folder(1, "app", "/work/team/app"), folder(2, "app", "/work/other/app"))
        val sections = buildSessionSections(folders, listOf(conv(10, 1), conv(20, 2)))
        assertEquals(listOf("folder-1", "folder-2"), sections.map { it.id })
        val labels = sections.map { (it.kind as SectionKind.Folder).displayLabel }
        assertEquals(2, labels.toSet().size)
        assertFalse(labels.any { it == "app" })
    }

    @Test
    fun `hash and tail are appended to a single-segment path with the id fallback`() {
        val l = label(4, "app", "app")
        assertTrue(l.contains("app · app · "))
        assertTrue(Regex(""" · [0-9a-f]{8}$""").containsMatchIn(l))
    }
}
