package app.workshopmanager.steam

import app.workshopmanager.i18n.t

/**
 * The status line in the current language. [SessionState.message] holds the untranslated source,
 * so this must be read during composition to follow a language switch.
 */
val SessionState.messageText: String
    get() = if (message.isEmpty()) "" else t(message, *messageArgs.map { t(it) }.toTypedArray())
