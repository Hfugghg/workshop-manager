package app.workshopmanager.steam

/** An owned Steam app (game/application) resolved from the account's license packages via PICS. */
data class OwnedGame(
    val appId: Int,
    val name: String,
    val type: String,
    val hasWorkshop: Boolean,
)
