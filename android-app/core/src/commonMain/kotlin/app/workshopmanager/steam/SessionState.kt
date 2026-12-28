package app.workshopmanager.steam

/** The pictures of an account. A null field means the account has none. */
data class ProfileArt(
    val avatarUrl: String? = null,
    val animatedAvatarUrl: String? = null,
    val frameUrl: String? = null,
    val animatedFrameUrl: String? = null,
)

data class SessionState(
    /** A login flow is running or a session is established. */
    val active: Boolean = false,
    val online: Boolean = false,
    /** The source key of the status line, kept untranslated so it follows a language switch. */
    val message: String = "",
    /** Values for the `{0}`… placeholders in [message]; keys too where they have translations. */
    val messageArgs: List<String> = emptyList(),
    val qrUrl: String? = null,
    val account: String? = null,
    val persona: String? = null,
    val steamId: Long = 0,
    val art: ProfileArt = ProfileArt(),
    /** Another logon took over this session; only the user may reconnect. */
    val replaced: Boolean = false,
) {
    fun withMessage(source: String, vararg args: String) =
        copy(message = source, messageArgs = args.toList())
}
