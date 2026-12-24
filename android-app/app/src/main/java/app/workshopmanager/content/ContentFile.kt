package app.workshopmanager.content

import java.io.File

/** A file inside a Workshop item; [path] is relative to the item root and uses '/'. */
data class ContentFile(val path: String, val size: Long) {
    val name get() = path.substringAfterLast('/')
}

data class ContentFolder(val path: String, val fileCount: Int, val size: Long) {
    val name get() = path.substringAfterLast('/')
}

/** The direct children of [dir] ("" is the root), folders first. */
fun listChildren(files: List<ContentFile>, dir: String): Pair<List<ContentFolder>, List<ContentFile>> {
    val prefix = if (dir.isEmpty()) "" else "$dir/"
    val inside = files.filter { it.path.startsWith(prefix) }
    val (nested, direct) = inside.partition { '/' in it.path.substring(prefix.length) }
    val folders = nested.groupBy { prefix + it.path.substring(prefix.length).substringBefore('/') }
        .map { (path, children) -> ContentFolder(path, children.size, children.sumOf { it.size }) }
    return folders.sortedBy { it.name.lowercase() } to direct.sortedBy { it.name.lowercase() }
}

/** Resolves [path] under [root], rejecting names that would escape it. */
fun safeChild(root: File, path: String): File {
    val file = File(root, path)
    require(file.canonicalPath.startsWith(root.canonicalPath + File.separator)) { "非法的文件路径：$path" }
    return file
}
