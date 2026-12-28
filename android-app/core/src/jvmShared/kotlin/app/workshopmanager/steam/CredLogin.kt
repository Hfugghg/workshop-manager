package app.workshopmanager.steam

import app.workshopmanager.i18n.t
import `in`.dragonbra.javasteam.steam.authentication.AuthPollResult
import `in`.dragonbra.javasteam.steam.authentication.AuthSessionDetails
import `in`.dragonbra.javasteam.steam.authentication.IAuthenticator
import `in`.dragonbra.javasteam.steam.authentication.SteamAuthentication
import `in`.dragonbra.javasteam.steam.steamclient.SteamClient
import java.util.concurrent.TimeUnit

/**
 * Username + password authentication (RSA-encrypted by JavaSteam) followed by Steam Guard.
 * The password lives only in memory for the duration of this call and is never persisted or logged.
 */
class CredLogin(
    private val client: SteamClient,
    private val deviceName: String,
    private val authenticator: IAuthenticator,
    private val onLog: (String) -> Unit,
    private val isActive: () -> Boolean,
) {
    fun authenticate(username: String, password: String): AuthPollResult {
        if (!waitForConnection(20_000)) throw IllegalStateException(t("未连接到 Steam CM"))
        val auth = SteamAuthentication(client)
        val details = AuthSessionDetails()
        details.username = username
        details.password = password
        details.deviceFriendlyName = deviceName
        details.persistentSession = true
        details.authenticator = authenticator
        val session = auth.beginAuthSessionViaCredentials(details).get(30, TimeUnit.SECONDS)
        onLog("账号密码已提交，等待 Steam Guard…")
        return session.pollingWaitForResult().get(10, TimeUnit.MINUTES)
    }

    private fun waitForConnection(timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (isActive()) {
            if (client.isConnected) return true
            if (System.currentTimeMillis() > deadline) return false
            Thread.sleep(300)
        }
        return client.isConnected
    }
}
