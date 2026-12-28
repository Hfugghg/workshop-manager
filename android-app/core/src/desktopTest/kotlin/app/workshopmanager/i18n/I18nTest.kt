package app.workshopmanager.i18n

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class I18nTest {
    @AfterTest
    fun restore() = I18n.set("")

    @Test
    fun `a missing translation falls back to the chinese source`() {
        I18n.set("ja")
        assertEquals("没有翻译的文案", I18n.format("没有翻译的文案"))
    }

    @Test
    fun `placeholders are filled in the order the translation expects`() {
        I18n.set("zh-Hans")
        assertEquals("下载 3 项，失败 1 项", I18n.format("下载 {0} 项，失败 {1} 项", 3, 1))
    }

    @Test
    fun `an argument that was not passed leaves the placeholder`() {
        I18n.set("")
        assertEquals("a {1}", I18n.format("a {1}"))
    }
}
