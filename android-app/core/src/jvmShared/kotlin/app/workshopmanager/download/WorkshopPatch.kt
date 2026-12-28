package app.workshopmanager.download

import app.workshopmanager.i18n.t
import `in`.dragonbra.javasteam.depotdownloader.DepotDownloader
import `in`.dragonbra.javasteam.enums.EWorkshopFileType
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Sanity check that the JavaSteam fork still accepts file_type=0 (EWorkshopFileType.First).
 * Workshop items that omit file_type decode to First, and upstream 1.8.0 silently skips them.
 * The fork (1.8.0-wm2+) already includes First, so this should never warn.
 */
object WorkshopPatch {
    private const val TAG = "WorkshopPatch"
    private val warned = AtomicBoolean(false)

    /** @param log receives the warning once per process; without one it still goes to stderr. */
    fun ensureFileTypesSupported(log: ((String) -> Unit)? = null) {
        try {
            val field = DepotDownloader::class.java.getDeclaredField("SupportedWorkshopFileTypes")
            field.isAccessible = true
            val current = field.get(null) as? Set<*> ?: return
            if (!current.contains(EWorkshopFileType.First)) {
                warn(t("JavaSteam 不支持缺少文件类型的工坊物品，这些物品可能被跳过"), log)
            }
        } catch (e: Throwable) {
            warn(t("无法检查 JavaSteam 工坊文件类型支持：{0}", e.message ?: e.javaClass.simpleName), log)
        }
    }

    private fun warn(message: String, log: ((String) -> Unit)?) {
        if (!warned.compareAndSet(false, true)) return
        if (log != null) log(message) else System.err.println("$TAG: $message")
    }
}
