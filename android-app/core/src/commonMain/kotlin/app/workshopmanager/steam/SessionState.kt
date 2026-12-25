package app.workshopmanager.steam

data class SessionState(
    /** A login flow is running or a session is established. */
    val active: Boolean = false,
    val online: Boolean = false,
    val message: String = "",
    val qrUrl: String? = null,
    val account: String? = null,
    val persona: String? = null,
    val steamId: Long = 0,
)
