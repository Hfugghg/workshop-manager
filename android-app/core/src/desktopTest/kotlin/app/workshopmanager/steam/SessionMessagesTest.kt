package app.workshopmanager.steam

import app.workshopmanager.i18n.I18n
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionMessagesTest {
    @AfterTest
    fun restore() = I18n.set("")

    @Test
    fun `the status line follows the ui language`() {
        val state = SessionState(online = true, message = "已连接")
        I18n.set("en")
        assertEquals("Connected", state.messageText)
        I18n.set("zh-Hans")
        assertEquals("已连接", state.messageText)
    }

    @Test
    fun `an argument that is itself a source key is translated too`() {
        val state = SessionState(message = "登录失败：{0}", messageArgs = listOf("账号或密码不正确"))
        I18n.set("en")
        assertEquals("Login failed: Incorrect account name or password", state.messageText)
    }

    @Test
    fun `plain values pass through unchanged`() {
        val state = SessionState(message = "登录失败：{0}", messageArgs = listOf("HTTP 401"))
        I18n.set("en")
        assertEquals("Login failed: HTTP 401", state.messageText)
    }
}
