package app.codeg.android.feature.sessions

import app.codeg.android.core.model.FolderDetail

/**
 * Same-named folders need more than their display name in a section header. This computes the
 * disambiguating label for every folder whose name occurs more than once in [folders] (exact,
 * case-sensitive match); a folder with a unique name is absent and keeps the plain name.
 *
 * A duplicated label is `"<name> · <last two path segments> · <path hash8>"`. If two entries in
 * the same name group still collide on that suffix (e.g. the same two-segment path tail), each
 * colliding entry additionally gets `" · #<folder id>"`. Personal/chat folders take part in
 * disambiguation even though they don't render a section, so labels never shift with filtering.
 */
internal fun buildFolderSectionLabels(folders: List<FolderDetail>): Map<Int, String> {
    val byName = folders.groupBy { it.name }
    val out = HashMap<Int, String>()
    for ((name, sameNamed) in byName) {
        if (sameNamed.size < 2) continue
        val suffixes = HashMap<Int, String>()
        for (folder in sameNamed) {
            val segments = normalizedSegments(folder.path)
            val tail = if (segments.isEmpty()) "-" else segments.takeLast(2).joinToString("/")
            val hash = pathHash(segments)
            suffixes[folder.id] = "$tail · $hash"
        }
        // Only the entries that would otherwise be indistinguishable need the id fallback.
        val collisions = suffixes.values.groupingBy { it }.eachCount()
        for (folder in sameNamed) {
            val suffix = suffixes.getValue(folder.id)
            val idSuffix = if (collisions.getValue(suffix) > 1) " · #${folder.id}" else ""
            out[folder.id] = "$name · $suffix$idSuffix"
        }
    }
    return out
}

/** `\` counts as `/`; empty segments from leading/trailing/repeated separators are dropped. */
private fun normalizedSegments(path: String): List<String> =
    path.replace('\\', '/').split('/').filter { it.isNotEmpty() }

/** Stable 32-bit hash, formatted as an 8-digit lowercase hex string. */
private fun pathHash(segments: List<String>): String =
    String.format("%08x", segments.joinToString("/").hashCode())
