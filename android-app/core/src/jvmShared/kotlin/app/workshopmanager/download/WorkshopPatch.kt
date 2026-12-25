package app.workshopmanager.download

import `in`.dragonbra.javasteam.depotdownloader.DepotDownloader
import `in`.dragonbra.javasteam.enums.EWorkshopFileType

/**
 * Sanity check that the JavaSteam fork still accepts file_type=0 (EWorkshopFileType.First).
 * Workshop items that omit file_type decode to First, and upstream 1.8.0 silently skips them.
 * The fork (1.8.0-wm2+) already includes First, so this should never warn.
 */
object WorkshopPatch {
    private const val TAG = "WorkshopPatch"

    fun ensureFileTypesSupported() {
        try {
            val field = DepotDownloader::class.java.getDeclaredField("SupportedWorkshopFileTypes")
            field.isAccessible = true
            val current = field.get(null) as? Set<*> ?: return
            if (!current.contains(EWorkshopFileType.First)) {
                System.err.println("$TAG: JavaSteam build does not support EWorkshopFileType.First; items may be skipped")
            }
        } catch (t: Throwable) {
            System.err.println("$TAG: file type check skipped: $t")
        }
    }
}
