package app.workshopmanager.steam

import `in`.dragonbra.javasteam.steam.authentication.IAuthenticator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CompletableFuture

/** Turns JavaSteam's Steam Guard prompts into a request the UI can observe and answer. */
class GuardAuthenticator(private val onConfirmOnPhone: () -> Unit) : IAuthenticator {
    class CodeRequest(
        val title: String,
        val message: String,
        val previousWrong: Boolean,
        val result: CompletableFuture<String>,
    )

    private val _request = MutableStateFlow<CodeRequest?>(null)
    val request = _request.asStateFlow()

    override fun getDeviceCode(previousCodeWasIncorrect: Boolean) =
        ask("Steam 令牌验证码", "输入手机令牌上的 5 位验证码", previousCodeWasIncorrect)

    override fun getEmailCode(email: String?, previousCodeWasIncorrect: Boolean) =
        ask("邮箱验证码", "验证码已发送至 ${email ?: "绑定邮箱"}", previousCodeWasIncorrect)

    override fun acceptDeviceConfirmation(): CompletableFuture<Boolean> {
        onConfirmOnPhone()
        return CompletableFuture.completedFuture(true)
    }

    private fun ask(title: String, message: String, previousWrong: Boolean): CompletableFuture<String> {
        val future = CompletableFuture<String>()
        _request.value = CodeRequest(title, message, previousWrong, future)
        return future
    }

    fun answer(code: String?) {
        val pending = _request.value ?: return
        _request.value = null
        if (code.isNullOrBlank()) {
            pending.result.completeExceptionally(IllegalStateException("已取消输入验证码"))
        } else {
            pending.result.complete(code.trim())
        }
    }
}
