package app.workshopmanager.steam

import app.workshopmanager.i18n.t
import `in`.dragonbra.javasteam.steam.authentication.IAuthenticator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Turns JavaSteam's Steam Guard prompts into a request the UI can observe and answer. */
class GuardAuthenticator(private val onConfirmOnPhone: () -> Unit) : IAuthenticator {
    /** Text is kept as source keys so a language switch also relabels a dialog that is still open. */
    class CodeRequest(
        val titleSource: String,
        val messageSource: String,
        val messageArgs: List<String>,
        val previousWrong: Boolean,
        val result: CompletableFuture<String>,
    ) {
        val title: String get() = t(titleSource)
        val message: String get() = t(messageSource, *messageArgs.map { t(it) }.toTypedArray())
    }

    private val _request = MutableStateFlow<CodeRequest?>(null)
    val request = _request.asStateFlow()

    override fun getDeviceCode(previousCodeWasIncorrect: Boolean) =
        ask("Steam 令牌验证码", "输入手机令牌上的 5 位验证码", previousCodeWasIncorrect)

    override fun getEmailCode(email: String?, previousCodeWasIncorrect: Boolean) =
        ask("邮箱验证码", "验证码已发送至 {0}", previousCodeWasIncorrect, email ?: "绑定邮箱")

    override fun acceptDeviceConfirmation(): CompletableFuture<Boolean> {
        onConfirmOnPhone()
        return CompletableFuture.completedFuture(true)
    }

    private fun ask(title: String, message: String, previousWrong: Boolean, vararg args: String): CompletableFuture<String> {
        val future = CompletableFuture<String>()
        val request = CodeRequest(title, message, args.toList(), previousWrong, future)
        // Never silently abandon a prompt the login thread is still waiting on.
        val previous = _request.value
        _request.value = request
        previous?.result?.completeExceptionally(IllegalStateException(t("已取消输入验证码")))
        // The login thread waits on this future; an unanswered prompt must not hang it forever.
        timeout.schedule(Runnable {
            // answer() clears the request first, so a race leaves exactly one of the two paths to finish it.
            if (_request.compareAndSet(request, null)) {
                future.completeExceptionally(IllegalStateException(t("验证码输入超时")))
            }
        }, ANSWER_TIMEOUT_MINUTES, TimeUnit.MINUTES)
        return future
    }

    fun answer(code: String?) {
        val pending = _request.value ?: return
        _request.value = null
        if (code.isNullOrBlank()) {
            pending.result.completeExceptionally(IllegalStateException(t("已取消输入验证码")))
        } else {
            pending.result.complete(code.trim())
        }
    }

    private companion object {
        /** Slightly under the auth session's 10-minute poll limit so the timeout is reported first. */
        const val ANSWER_TIMEOUT_MINUTES = 9L
        val timeout = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "steam-guard-timeout").apply { isDaemon = true }
        }
    }
}
