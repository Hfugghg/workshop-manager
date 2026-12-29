package app.workshopmanager.content

import app.workshopmanager.i18n.t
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
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.await
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownServiceException
import java.util.logging.Logger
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
        // One coroutine per chunk meant a big item created thousands at once; a small worker pool
        // fed by a channel keeps the same concurrency with bounded memory.
        val workers = minOf(threads(), data.chunks.size)
        val chunks = Channel<ChunkData>(capacity = workers * 2)
        withContext(Dispatchers.IO) {
            RandomAccessFile(into, "rw").use { output ->
                output.setLength(data.totalSize)
                coroutineScope {
                    repeat(workers) {
                        launch {
                            for (chunk in chunks) {
                                val bytes = cdn.chunk(chunk)
                                synchronized(output) {
                                    output.seek(chunk.offset)
                                    output.write(bytes)
                                }
                                onProgress(done.addAndGet(bytes.size.toLong()).toFloat() / data.totalSize)
                            }
                        }
                    }
                    data.chunks.forEach { chunks.send(it) }
                    chunks.close()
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
        private val ranking = ServerRanking(servers.take(MAX_SERVERS))
        private val chunksDone = AtomicLong()

        /** Runs [block] against successive servers, starting [skip] down the ranking, until one succeeds. */
        suspend fun <T : Any> onServer(
            skip: Int = 0,
            attemptTimeoutMs: Long? = null,
            block: suspend (Server, String?) -> T,
        ): T = coroutineScope {
            var failure: Exception? = null
            val ranked = ranking.order()
            for (server in ranked.indices.map { ranked[(it + skip) % ranked.size] }) {
                val host = server.host.orEmpty()
                try {
                    val request: suspend CoroutineScope.() -> T = {
                        try {
                            block(server, tokens[host])
                        } catch (e: SteamKitWebRequestException) {
                            if (e.statusCode != 403) throw e
                            val token = content.getCDNAuthToken(appId, depotId, host, this).await()
                            tokens[host] = token.token
                            block(server, token.token)
                        }
                    }
                    return@coroutineScope if (attemptTimeoutMs == null) request() else
                        withTimeoutOrNull(attemptTimeoutMs, request) ?: throw SocketTimeoutException()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val policyFailure = generateSequence<Throwable>(e) { it.cause }
                        .filterIsInstance<UnknownServiceException>()
                        .firstOrNull { it.message.orEmpty().startsWith("CLEARTEXT communication to ") }
                    if (policyFailure != null) {
                        val blockedHost = policyFailure.message.orEmpty().substringAfter("CLEARTEXT communication to ")
                            .substringBefore(' ').takeIf { it.matches(HOST_NAME) }
                        cdnLog.warning("Steam CDN cleartext blocked: candidate=${server.vHost ?: host}, destination=$blockedHost")
                    }
                    failure = e
                    ranking.failed(server)
                }
            }
            throw failure ?: IllegalStateException(t("没有可用的下载服务器"))
        }

        suspend fun manifest(manifestId: Long, requestCode: ULong) = onServer(
            attemptTimeoutMs = if (servers.any { it.protocol == Server.ConnectionProtocol.HTTP }) 10_000L else null,
        ) { server, token ->
            client.downloadManifest(depotId, manifestId, requestCode, server, key, cdnAuthToken = token)
        }

        suspend fun chunk(chunk: ChunkData, skip: Int = 0): ByteArray = onServer(skip) { server, token ->
            val raw = ByteArray(chunk.compressedLength)
            val began = System.nanoTime()
            client.downloadDepotChunk(depotId, chunk, server, raw, key, cdnAuthToken = token)
            ranking.record(server, raw.size * 1e9 / (System.nanoTime() - began).coerceAtLeast(1))
            if (chunksDone.incrementAndGet() % 32 == 0L) logSpeeds()
            val output = ByteArray(chunk.uncompressedLength)
            DepotChunk.process(chunk, raw, output, key)
            output
        }

        private fun logSpeeds() = cdnLog.info(
            "Steam CDN speed per request: " + servers.take(MAX_SERVERS).joinToString {
                "${it.vHost ?: it.host}=${ranking.speed(it)?.let { speed -> "%.1f MB/s".format(speed / 1048576) }}"
            },
        )
    }

    companion object {
        private const val METADATA_TIMEOUT_MS = 30_000L
        private const val MANIFEST_TIMEOUT_MS = 60_000L

        suspend fun open(
            session: SteamSession,
            appId: Int,
            manifestId: Long,
            cacheDir: File,
            threads: () -> Int,
            cell: Int = 0,
        ): DepotSource = withContext(Dispatchers.IO) {
          try {
            // The calls below are given the IO scope, not the shorter timeout scope.
            val ioScope = this
            val client = session.client ?: error(t("尚未连接到 Steam"))
            val apps = client.getHandler(SteamApps::class.java) ?: error(t("尚未连接到 Steam"))
            val content = client.getHandler(SteamContent::class.java) ?: error(t("尚未连接到 Steam"))

            val depotId = workshopDepot(apps, appId)
            val key = withTimeout(METADATA_TIMEOUT_MS) {
                apps.getDepotDecryptionKey(depotId, appId).toFuture().await()
            }
            check(key.result == EResult.OK) { t("无法读取文件，账号可能没有这个游戏（{0}）", key.result) }

            suspend fun serversIn(cellId: Int?) = withTimeout(METADATA_TIMEOUT_MS) {
                content.getServersForSteamPipe(cellId, MAX_SERVERS * 8, ioScope).await()
            }
                .filter { it.type == "SteamCache" || it.type == "CDN" }
                .filter { it.allowedAppIds.isEmpty() || appId in it.allowedAppIds }
            val candidates = if (cell > 0) {
                regionServers(serversIn(cell), serversIn(client.cellID))
            } else {
                serversIn(client.cellID)
            }
            val servers = depotServers(candidates, session.restrictCleartext)
            if (session.restrictCleartext) {
                val endpoints = candidates.distinctBy { Triple(it.protocol, it.host, it.vHost) }.joinToString {
                    "${it.protocol}:${it.host}/${it.vHost}"
                }
                val selected = servers.joinToString { "${it.protocol}:${it.vHost ?: it.host}" }
                cdnLog.info("Steam CDN candidates for app $appId: [$endpoints]; selected: [$selected]")
            }
            if (servers.isEmpty()) throw IOException(t("没有可用的下载服务器"))
            val transport = if (session.restrictCleartext) restrictedCdnClient(client, candidates) else Client(client)
            val cdn = DepotCdn(transport, content, appId, depotId, key.depotKey, servers)

            val code = withTimeout(METADATA_TIMEOUT_MS) {
                content.getManifestRequestCode(depotId, appId, manifestId, parentScope = this)
                    .await().toULong()
            }
            check(code != 0UL) { t("Steam 没有授予读取权限") }

            val files = withTimeout(MANIFEST_TIMEOUT_MS) { cdn.manifest(manifestId, code).files }
                .filter { EDepotFileFlag.Directory !in it.flags && EDepotFileFlag.Symlink !in it.flags }
                .associateBy { it.fileName.replace('\\', '/') }
            DepotSource(cacheDir, cdn, files, threads)
          } catch (e: TimeoutCancellationException) {
            // CM or CDN never answered; a bare "timed out" would leave the page spinning.
            throw SocketTimeoutException(t("读取文件列表超时")).apply { initCause(e) }
          }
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

private const val MAX_SERVERS = 5
private val cdnLog = Logger.getLogger("WorkshopCdn")
private val HOST_NAME = Regex("[a-zA-Z0-9.:-]+")

/**
 * A chosen region's list still holds the servers for this network, which usually carry less load
 * and would be picked first; leave them out unless nothing else is there.
 */
internal fun regionServers(region: List<Server>, assigned: List<Server>): List<Server> =
    region.filter { server -> assigned.none { it.host == server.host } }.ifEmpty { region }

internal fun depotServers(
    candidates: List<Server>,
    preferHttps: Boolean,
): List<Server> {
    val eligible = candidates.sortedBy { it.weightedLoad }
    if (!preferHttps) return eligible.take(MAX_SERVERS)
    val (https, http) = eligible.partition { it.protocol == Server.ConnectionProtocol.HTTPS }
    // Reserve a retry for an allowed HTTP server when Steam offers one.
    val httpsLimit = if (http.isEmpty()) MAX_SERVERS else MAX_SERVERS - 1
    return (https.take(httpsLimit) + http).take(MAX_SERVERS)
}
