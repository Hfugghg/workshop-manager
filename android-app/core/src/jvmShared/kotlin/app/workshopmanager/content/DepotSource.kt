package app.workshopmanager.content

import app.workshopmanager.steam.SteamSession
import `in`.dragonbra.javasteam.enums.EDepotFileFlag
import `in`.dragonbra.javasteam.enums.EResult
import `in`.dragonbra.javasteam.steam.cdn.Client
import `in`.dragonbra.javasteam.steam.cdn.DepotChunk
import `in`.dragonbra.javasteam.steam.cdn.Server
import `in`.dragonbra.javasteam.steam.handlers.steamapps.PICSRequest
import `in`.dragonbra.javasteam.steam.handlers.steamapps.SteamApps
import `in`.dragonbra.javasteam.steam.handlers.steamcontent.SteamContent
import `in`.dragonbra.javasteam.types.ChunkData
import `in`.dragonbra.javasteam.types.FileData
import `in`.dragonbra.javasteam.util.SteamKitWebRequestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Reads an item straight from Steam's content servers: only the manifest is fetched up front,
 * file chunks are fetched on demand.
 */
class DepotSource private constructor(
    private val cacheDir: File,
    private val cdn: DepotCdn,
    private val byPath: Map<String, FileData>,
    private val threads: () -> Int,
) : CachedSource(cacheDir) {
    override val files = byPath.map { (path, data) -> ContentFile(path, data.totalSize) }

    override fun stream(file: ContentFile): StreamingFile {
        val pieces = byPath.getValue(file.path).chunks.map { chunk ->
            Piece(chunk.offset, chunk.uncompressedLength) { cdn.chunk(chunk, it) }
        }
        return StreamingFile(pieces, file.size, safeChild(cacheDir, file.path), threads())
    }

    override suspend fun download(file: ContentFile, into: File, onProgress: (Float) -> Unit) {
        val data = byPath.getValue(file.path)
        val done = AtomicLong()
        val permits = Semaphore(threads())
        withContext(Dispatchers.IO) {
            RandomAccessFile(into, "rw").use { output ->
                output.setLength(data.totalSize)
                coroutineScope {
                    data.chunks.forEach { chunk ->
                        launch {
                            permits.withPermit {
                                val bytes = cdn.chunk(chunk)
                                synchronized(output) {
                                    output.seek(chunk.offset)
                                    output.write(bytes)
                                }
                                onProgress(done.addAndGet(bytes.size.toLong()).toFloat() / data.totalSize)
                            }
                        }
                    }
                }
            }
        }
    }

    /** One depot's servers, key and CDN tokens. */
    private class DepotCdn(
        private val client: Client,
        private val content: SteamContent,
        private val appId: Int,
        private val depotId: Int,
        private val key: ByteArray,
        private val servers: List<Server>,
    ) {
        private val tokens = ConcurrentHashMap<String, String>()

        /** Runs [block] against successive servers, starting [skip] down the list, until one succeeds. */
        suspend fun <T> onServer(skip: Int = 0, block: suspend (Server, String?) -> T): T = coroutineScope {
            var failure: Exception? = null
            val first = servers.take(MAX_SERVERS)
            for (server in first.indices.map { first[(it + skip) % first.size] }) {
                val host = server.host.orEmpty()
                try {
                    return@coroutineScope try {
                        block(server, tokens[host])
                    } catch (e: SteamKitWebRequestException) {
                        if (e.statusCode != 403) throw e
                        val token = content.getCDNAuthToken(appId, depotId, host, this).await()
                        tokens[host] = token.token
                        block(server, token.token)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failure = e
                }
            }
            throw failure ?: IllegalStateException("没有可用的下载服务器")
        }

        suspend fun manifest(manifestId: Long, requestCode: ULong) = onServer { server, token ->
            client.downloadManifest(depotId, manifestId, requestCode, server, key, cdnAuthToken = token)
        }

        suspend fun chunk(chunk: ChunkData, skip: Int = 0): ByteArray = onServer(skip) { server, token ->
            val raw = ByteArray(chunk.compressedLength)
            client.downloadDepotChunk(depotId, chunk, server, raw, key, cdnAuthToken = token)
            val output = ByteArray(chunk.uncompressedLength)
            DepotChunk.process(chunk, raw, output, key)
            output
        }
    }

    companion object {
        private const val MAX_SERVERS = 5

        suspend fun open(
            session: SteamSession,
            appId: Int,
            manifestId: Long,
            cacheDir: File,
            threads: () -> Int,
        ): DepotSource = withContext(Dispatchers.IO) {
            val client = session.client ?: error("尚未连接到 Steam")
            val apps = client.getHandler(SteamApps::class.java) ?: error("尚未连接到 Steam")
            val content = client.getHandler(SteamContent::class.java) ?: error("尚未连接到 Steam")

            val depotId = workshopDepot(apps, appId)
            val key = apps.getDepotDecryptionKey(depotId, appId).toFuture().await()
            check(key.result == EResult.OK) { "无法读取文件，账号可能没有这个游戏（${key.result}）" }

            val servers = content.getServersForSteamPipe(client.cellID, MAX_SERVERS * 4, this).await()
                .filter { it.type == "SteamCache" || it.type == "CDN" }
                .filter { it.allowedAppIds.isEmpty() || appId in it.allowedAppIds }
                .sortedBy { it.weightedLoad }
            val cdn = DepotCdn(Client(client), content, appId, depotId, key.depotKey, servers)

            val code = content.getManifestRequestCode(depotId, appId, manifestId, parentScope = this)
                .await().toULong()
            check(code != 0UL) { "Steam 没有授予读取权限" }

            val files = cdn.manifest(manifestId, code).files
                .filter { EDepotFileFlag.Directory !in it.flags && EDepotFileFlag.Symlink !in it.flags }
                .associateBy { it.fileName.replace('\\', '/') }
            DepotSource(cacheDir, cdn, files, threads)
        }

        /** Games keep Workshop content in their own depot, usually (but not always) numbered like the app. */
        private fun workshopDepot(apps: SteamApps, appId: Int): Int {
            val result = apps.picsGetProductInfo(listOf(PICSRequest(id = appId)), emptyList(), false).runBlock()
            val info = result.results.firstNotNullOfOrNull { it.apps[appId] }
            val depot = info?.keyValues?.get("depots")?.get("workshopdepot")?.value?.toIntOrNull()
            return depot?.takeIf { it != 0 } ?: appId
        }
    }
}
