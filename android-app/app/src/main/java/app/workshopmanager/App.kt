package app.workshopmanager

import android.app.Application
import app.workshopmanager.data.AppStore
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import `in`.dragonbra.javasteam.util.log.DefaultLogListener
import `in`.dragonbra.javasteam.util.log.LogManager
import okhttp3.Call

class App : Application(), SingletonImageLoader.Factory {
    lateinit var store: AppStore
        private set

    override fun onCreate() {
        super.onCreate()
        LogManager.addListener(DefaultLogListener())
        store = AppStore(this)
    }

    override fun newImageLoader(context: coil3.PlatformContext): ImageLoader {
        // Resolve the client per request so images follow the current proxy setting.
        val calls = Call.Factory { request -> store.session.httpClient.newCall(request) }
        return ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { calls })) }
            .crossfade(true)
            .build()
    }
}
