package app.workshopmanager.content

import app.workshopmanager.i18n.t
import kotlinx.coroutines.TimeoutCancellationException
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.UnknownServiceException

internal class CleartextContentUnavailable : IOException()

internal fun Throwable.contentErrorMessage(fallback: String = javaClass.simpleName): String {
    val causes = generateSequence(this) { it.cause?.takeUnless { cause -> cause === it } }.toList()
    val cleartext = causes.any {
        it is CleartextContentUnavailable ||
            (it is UnknownServiceException && it.message.orEmpty().startsWith("CLEARTEXT"))
    }
    return when {
        cleartext -> t("Steam 暂未提供可用的 HTTPS 文件服务器，请检查系统代理或应用内的 HTTP 代理设置后重试")
        causes.any {
            it is UnknownHostException || it is SocketException ||
                it is SocketTimeoutException || it is TimeoutCancellationException
        } -> t("无法连接到 Steam 文件服务器，请检查网络、系统代理或应用内的 HTTP 代理设置后重试")
        else -> message ?: fallback
    }
}
