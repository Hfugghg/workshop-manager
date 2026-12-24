package app.workshopmanager.ui.components

private const val APPS = "https://shared.cloudflare.steamstatic.com/store_item_assets/steam/apps"

/** Store artwork of a game, landscape. */
fun headerImage(appId: Int) = "$APPS/$appId/header.jpg"

/** Store artwork of a game, portrait; not every app has one. */
fun capsuleImage(appId: Int) = "$APPS/$appId/library_600x900.jpg"
