package app.workshopmanager.content

/** Makes [name] usable as a single file or folder name on every supported system. */
fun safeName(name: String) = clean(name).take(60).trim().ifEmpty { "item" }

/**
 * Like [safeName] for files copied out of an item: the name is only shortened when the file system
 * would refuse it, and keeps its extension, so that different files stay different.
 */
fun safeFileName(name: String): String {
    val cleaned = clean(name)
    val extension = cleaned.substringAfterLast('.', "").takeIf { it.length in 1..15 }?.let { ".$it" }.orEmpty()
    var stem = cleaned.removeSuffix(extension)
    // Linux allows 255 bytes, Windows 255 UTF-16 units.
    while ((stem + extension).toByteArray().size > 240) {
        stem = stem.dropLast(if (stem.last().isLowSurrogate()) 2 else 1)
    }
    return (stem + extension).ifEmpty { "item" }
}

private fun clean(name: String) = name.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_").trim().trim('.')
