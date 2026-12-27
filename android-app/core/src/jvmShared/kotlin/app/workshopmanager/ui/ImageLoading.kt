package app.workshopmanager.ui

import app.workshopmanager.ui.components.OriginalGifInterceptor
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.decode.Decoder
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import okhttp3.Call
import okhttp3.OkHttpClient

fun newImageLoader(
    context: PlatformContext,
    decoders: List<Decoder.Factory> = emptyList(),
    client: () -> OkHttpClient,
): ImageLoader {
    // Resolve the client per request so images follow the current proxy setting.
    val calls = Call.Factory { request ->
        client().newBuilder().addInterceptor(OriginalGifInterceptor).build().newCall(request)
    }
    return ImageLoader.Builder(context)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = { calls }))
            decoders.forEach { add(it) }
        }
        .crossfade(true)
        .build()
}
