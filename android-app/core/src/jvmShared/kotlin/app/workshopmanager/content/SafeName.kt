package app.workshopmanager.content

/** Makes [name] usable as a single file or folder name on every supported system. */
fun safeName(name: String) =
    name.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_").trim().trim('.').take(60).trim().ifEmpty { "item" }
