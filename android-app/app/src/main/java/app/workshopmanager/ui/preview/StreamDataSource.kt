package app.workshopmanager.ui.preview

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import app.workshopmanager.content.StreamingFile
import java.io.IOException
import java.io.InterruptedIOException

/** Feeds the player from a [StreamingFile], so seeking fetches the data at the new position. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class StreamDataSource(private val file: StreamingFile) : BaseDataSource(true) {
    private var uri: Uri? = null
    private var position = 0L
    private var remaining = 0L

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        position = dataSpec.position
        remaining = if (dataSpec.length == C.LENGTH_UNSET.toLong()) file.size - position else dataSpec.length
        transferInitializing(dataSpec)
        transferStarted(dataSpec)
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining <= 0) return C.RESULT_END_OF_INPUT
        val read = try {
            file.read(position, buffer, offset, minOf(length.toLong(), remaining).toInt())
        } catch (e: InterruptedException) {
            throw InterruptedIOException()
        } catch (e: Exception) {
            throw e as? IOException ?: IOException(e)
        }
        if (read < 0) return C.RESULT_END_OF_INPUT
        position += read
        remaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        if (uri != null) {
            uri = null
            transferEnded()
        }
    }
}
