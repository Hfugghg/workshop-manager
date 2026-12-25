package app.workshopmanager.download

/** [wifi] means the connection is not metered. */
data class NetworkState(val connected: Boolean, val wifi: Boolean)
