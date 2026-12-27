package app.workshopmanager.ui

import app.workshopmanager.ui.components.OriginalGifInterceptor
import app.workshopmanager.ui.components.THUMB_ROW
import app.workshopmanager.ui.components.thumbnailUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlin.test.Test
import kotlin.test.assertEquals

class ThumbnailsTest {
    private val original = "https://images.steamusercontent.com/ugc/1/ABC/"

    @Test
    fun onlySteamUploadsAreResized() {
        assertEquals(
            "$original?imw=256&ima=fit&impolicy=Letterbox&letterbox=false",
            thumbnailUrl(original, THUMB_ROW),
        )
        assertEquals("https://example.com/a.jpg", thumbnailUrl("https://example.com/a.jpg", THUMB_ROW))
        assertEquals("", thumbnailUrl("", THUMB_ROW))
    }

    @Test
    fun gifsAreFetchedInTheirOriginalForm() {
        assertEquals(listOf(thumbnailUrl(original, THUMB_ROW), original), requested("image/gif"))
        assertEquals(listOf(thumbnailUrl(original, THUMB_ROW)), requested("image/jpeg"))
    }

    private fun requested(type: String): List<String> {
        val urls = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor(OriginalGifInterceptor)
            .addInterceptor { chain ->
                urls += chain.request().url.toString()
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_2).code(200).message("OK")
                    .body("x".toResponseBody(type.toMediaType())).build()
            }
            .build()
        client.newCall(Request.Builder().url(thumbnailUrl(original, THUMB_ROW)).build()).execute().close()
        return urls
    }
}
