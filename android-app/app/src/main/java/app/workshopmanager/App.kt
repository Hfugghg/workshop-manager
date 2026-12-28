package app.workshopmanager

import android.app.Application
import app.workshopmanager.data.AppStore
import app.workshopmanager.i18n.t
import app.workshopmanager.log.CrashLog
import app.workshopmanager.platform.AndroidPlatform
import app.workshopmanager.ui.newImageLoader
import coil3.ImageLoader
import coil3.SingletonImageLoader
import `in`.dragonbra.javasteam.util.log.DefaultLogListener
import `in`.dragonbra.javasteam.util.log.LogManager

class App : Application(), SingletonImageLoader.Factory {
    lateinit var store: AppStore
        private set

    override fun onCreate() {
        super.onCreate()
        LogManager.addListener(DefaultLogListener())
        store = AppStore(AndroidPlatform(this))
        CrashLog.install(filesDir, versionName(), recent = { store.session.log.lines.value })
        CrashLog.latest(filesDir)?.let { store.session.log.add(t("上次崩溃日志：{0}", it.name)) }
    }

    private fun versionName(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName
    }.getOrNull().orEmpty()

    override fun newImageLoader(context: coil3.PlatformContext): ImageLoader =
        newImageLoader(context) { store.session.httpClient }
}
