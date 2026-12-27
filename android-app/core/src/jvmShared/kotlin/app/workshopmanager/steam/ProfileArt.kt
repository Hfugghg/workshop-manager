package app.workshopmanager.steam

import `in`.dragonbra.javasteam.enums.EResult
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPlayerSteamclient.CPlayer_GetPlayerLinkDetails_Request
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPlayerSteamclient.CPlayer_GetProfileItemsEquipped_Request
import `in`.dragonbra.javasteam.rpc.service.Player
import java.util.concurrent.TimeUnit

private const val AVATARS = "https://avatars.steamstatic.com"
private const val ITEMS = "https://shared.fastly.steamstatic.com/community_assets/images"
private const val TIMEOUT_SECONDS = 15L

private fun itemUrl(path: String?) = path?.takeIf { it.isNotEmpty() }?.let { "$ITEMS/$it" }

/** [animated] is the still of an equipped animated avatar, which replaces the uploaded picture. */
internal fun avatarUrl(hash: ByteArray, animated: String): String? = when {
    animated.isNotEmpty() -> "$ITEMS/$animated"
    // Steam sends zeroes for an account that never set a picture.
    hash.all { it == 0.toByte() } -> null
    else -> "$AVATARS/${hash.joinToString("") { "%02x".format(it.toInt() and 0xff) }}_full.jpg"
}

/** Blocks until Steam answers. Reading these does not change how the account appears to others. */
internal fun Player.fetchProfileArt(steamId: Long): ProfileArt? {
    val details = getPlayerLinkDetails(CPlayer_GetPlayerLinkDetails_Request.newBuilder().addSteamids(steamId).build())
        .toFuture().get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
    if (details.result != EResult.OK) return null
    val account = details.body.accountsList.firstOrNull() ?: return null

    val request = CPlayer_GetProfileItemsEquipped_Request.newBuilder().setSteamid(steamId).build()
    val items = runCatching { getProfileItemsEquipped(request).toFuture().get(TIMEOUT_SECONDS, TimeUnit.SECONDS) }
        .getOrNull()?.takeIf { it.result == EResult.OK }?.body

    return ProfileArt(
        avatarUrl = avatarUrl(
            account.publicData.shaDigestAvatar.toByteArray(),
            items?.animatedAvatar?.imageLarge.orEmpty(),
        ),
        animatedAvatarUrl = itemUrl(items?.animatedAvatar?.imageSmall),
        frameUrl = itemUrl(items?.avatarFrame?.imageLarge),
        // For frames the "small" picture is the animated PNG.
        animatedFrameUrl = itemUrl(items?.avatarFrame?.imageSmall),
    )
}
