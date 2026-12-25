package app.workshopmanager

import android.app.Application
import app.workshopmanager.data.AppStore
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
    }

    override fun newImageLoader(context: coil3.PlatformContext): ImageLoader =
        newImageLoader(context) { store.session.httpClient }
}
