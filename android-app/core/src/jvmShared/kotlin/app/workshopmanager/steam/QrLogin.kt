package app.workshopmanager.steam

import `in`.dragonbra.javasteam.steam.authentication.AuthPollResult
import `in`.dragonbra.javasteam.steam.authentication.AuthSessionDetails
import `in`.dragonbra.javasteam.steam.authentication.IChallengeUrlChanged
import `in`.dragonbra.javasteam.steam.authentication.SteamAuthentication
import `in`.dragonbra.javasteam.steam.steamclient.SteamClient
import java.util.concurrent.TimeUnit

/**
 * QR login with retry: Steam kicks unauthenticated CM connections after ~60 s and rotates the challenge URL.
 * Each retry creates a fresh auth session; the UI must replace the QR image whenever onQr fires.
 */
class QrLogin(
    private val client: SteamClient,
    private val deviceName: String,
    private val onQr: (String) -> Unit,
    private val onLog: (String) -> Unit,
    private val isActive: () -> Boolean,
) {
    fun authenticate(): AuthPollResult {
        var attempt = 0
        while (isActive() && attempt < 40) {
            attempt++
            try {
                if (!waitForConnection(20_000)) continue
                return qrLoginOnce()
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                throw e
            } catch (t: Throwable) {
                onLog("QR 会话中断（第 $attempt 次）：${rootMessage(t)}，重试…")
                try {
                    Thread.sleep(1000)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw e
                }
            }
        }
        throw IllegalStateException("QR 登录未完成")
    }

    private fun qrLoginOnce(): AuthPollResult {
        val auth = SteamAuthentication(client)
        val details = AuthSessionDetails()
        details.deviceFriendlyName = deviceName
        val session = auth.beginAuthSessionViaQR(details).get(30, TimeUnit.SECONDS)
        session.challengeUrlChanged = IChallengeUrlChanged { s -> s?.challengeUrl?.let(onQr) }
        onQr(session.challengeUrl)
        onLog("请用 Steam 手机 App 扫码")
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

    private fun rootMessage(t: Throwable): String {
        var c = t
        while (c.cause != null && c.cause !== c) c = c.cause!!
        return c.javaClass.simpleName + (c.message?.let { ": $it" } ?: "")
    }
}
