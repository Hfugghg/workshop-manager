package app.workshopmanager.steam

import app.workshopmanager.i18n.t
import `in`.dragonbra.javasteam.enums.EResult

/**
 * The untranslated source behind [text]. Status lines keep source keys so a language switch
 * can relabel them; a plain Steam name passes through because it has no entry either way.
 */
fun EResult.sourceText(): String = when (this) {
    EResult.OK -> "OK"
    EResult.RateLimitExceeded -> "请求过于频繁，请稍后再试"
    EResult.InvalidPassword -> "账号或密码不正确"
    EResult.Expired, EResult.InvalidLoginAuthCode -> "登录已过期，请重新登录"
    EResult.AccountDisabled -> "账号已被停用"
    EResult.ServiceUnavailable, EResult.TryAnotherCM -> "Steam 服务暂不可用，请稍后重试"
    EResult.LimitExceeded -> "请求超出限制，请稍后再试"
    EResult.AccessDenied -> "访问被拒绝，请重新登录后重试"
    EResult.Timeout -> "Steam 响应超时，请稍后重试"
    EResult.FileNotFound -> "内容不存在或已被删除"
    EResult.Busy -> "Steam 服务繁忙，请稍后重试"
    EResult.Fail -> "请求失败，请稍后重试"
    else -> name
}

/**
 * An actionable sentence for a Steam result, in the current language. Results without a mapping
 * keep their Steam name, which is at least recognisable in a log or a report.
 */
fun EResult.text(): String = t(sourceText())
