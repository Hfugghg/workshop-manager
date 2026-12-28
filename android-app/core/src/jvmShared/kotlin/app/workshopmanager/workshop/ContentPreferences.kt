package app.workshopmanager.workshop

import app.workshopmanager.steam.SteamSession
import `in`.dragonbra.javasteam.enums.EResult
import `in`.dragonbra.javasteam.protobufs.steamclient.EnumsProductinfo.EContentDescriptorID
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPlayerSteamclient.CPlayer_GetCommunityPreferences_Request
import `in`.dragonbra.javasteam.rpc.service.Player
import `in`.dragonbra.javasteam.steam.handlers.steamunifiedmessages.SteamUnifiedMessages
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withTimeout

/** The kinds of mature content the account has chosen, in its Steam preferences, not to see. */
class ContentPreferences(private val session: SteamSession) {
    private class Cached(val steamId: Long, val at: Long, val excluded: List<EContentDescriptorID>)

    @Volatile private var cached: Cached? = null

    /** Falls back to hiding sexual content when the preferences cannot be read. */
    suspend fun excluded(): List<EContentDescriptorID> {
        val steamId = session.state.value.steamId
        cached?.let {
            if (it.steamId == steamId && System.currentTimeMillis() - it.at < MAX_AGE_MS) return it.excluded
        }
        val excluded = read() ?: return SEXUAL
        session.log.add("Steam 内容偏好：不显示 ${excluded.map { it.number }}")
        cached = Cached(steamId, System.currentTimeMillis(), excluded)
        return excluded
    }

    private suspend fun read(): List<EContentDescriptorID>? {
        val client = session.client ?: return null
        val service = client.getHandler(SteamUnifiedMessages::class.java)?.createService(Player::class.java)
            ?: return null
        val request = CPlayer_GetCommunityPreferences_Request.getDefaultInstance()
        val response = try {
            withTimeout(TIMEOUT_MS) { service.getCommunityPreferences(request).toFuture().await() }
        } catch (e: TimeoutCancellationException) {
            // A slow preferences lookup must fall back, not fail the whole query.
            return null
        }
        if (response.result != EResult.OK) return null
        return response.body.contentDescriptorPreferences.contentDescriptorsToExcludeList
            .mapNotNull { EContentDescriptorID.forNumber(it.contentDescriptorid) }
    }

    companion object {
        /** Short enough that a change made on the Steam website is picked up soon. */
        private const val MAX_AGE_MS = 5 * 60_000L
        private const val TIMEOUT_MS = 15_000L
        val SEXUAL = listOf(
            EContentDescriptorID.k_EContentDescriptor_NudityOrSexualContent,
            EContentDescriptorID.k_EContentDescriptor_AdultOnlySexualContent,
            EContentDescriptorID.k_EContentDescriptor_GratuitousSexualContent,
        )
    }
}
