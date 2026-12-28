package app.workshopmanager.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** A published release that is newer than the running build. */
data class AppUpdate(
    /** Normalized version without the tag's leading `v`, e.g. `0.2.0`. */
    val version: String,
    val title: String,
    /** Release notes as Markdown. */
    val notes: String,
    /** The asset that suits this platform, or null when the release has no package for it. */
    val assetUrl: String? = null,
    /** File name of [assetUrl], used for the saved download. */
    val assetName: String? = null,
    /** The release page on GitHub, opened when there is nothing to download in the app. */
    val pageUrl: String = "",
    /** SHA-256 of the release asset reported by GitHub. */
    val assetSha256: String? = null,
) {
    /** What the download button opens: the package itself, or the release page as a fallback. */
    val downloadUrl: String get() = assetUrl ?: pageUrl
}

/** Which published release asset a platform can install. */
enum class UpdateTarget {
    ANDROID, WINDOWS, LINUX,
}

/** What happened when the app asked the system to install a downloaded update. */
enum class UpdateInstallResult {
    /** The installer or system package screen was opened. */
    Started,
    /** The user was sent to allow installing apps; the install must be retried afterwards. */
    NeedsPermission,
    /** This platform has no in-app installer; open the release page instead. */
    Unsupported,
}

/**
 * Reads the latest GitHub Release of this repository.
 * The blocking [check] runs on a background dispatcher by [UpdateController].
 */
class UpdateChecker(
    private val client: () -> OkHttpClient,
    private val currentVersion: String,
    private val target: UpdateTarget,
    private val repository: String = REPOSITORY,
) {
    fun check(): AppUpdate? {
        val request = Request.Builder()
            .url("https://api.github.com/repos/$repository/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "WorkshopManager/$currentVersion")
            .build()
        // The shared client waits up to a minute for a Steam response; an update check should not.
        val http = client().newBuilder().callTimeout(20, TimeUnit.SECONDS).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return parseRelease(response.body.string(), currentVersion, target, repository)
        }
    }

    private data class ReleaseAsset(val name: String, val url: String, val sha256: String?)

    companion object {
        const val REPOSITORY = "Hfugghg/workshop-manager"

        private val json = Json { ignoreUnknownKeys = true }

        /** Exposed for tests: turns a GitHub "latest release" response into an update, if it is newer. */
        fun parseRelease(
            body: String,
            currentVersion: String,
            target: UpdateTarget,
            repository: String = REPOSITORY,
        ): AppUpdate? {
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
            val tag = root.string("tag_name")?.trim().orEmpty()
            if (tag.isEmpty()) return null
            if (root.boolean("draft") == true || root.boolean("prerelease") == true) return null
            val version = tag.removePrefix("v").removePrefix("V")
            if (!AppVersion.isNewer(version, currentVersion)) return null

            val pageUrl = root.string("html_url")?.takeIf { it.isNotBlank() }
                ?: "https://github.com/$repository/releases/tag/$tag"
            val assets = (root["assets"] as? JsonArray).orEmpty().mapNotNull { element ->
                val asset = element as? JsonObject ?: return@mapNotNull null
                val name = asset.string("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val url = asset.string("browser_download_url")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val digest = asset.string("digest")?.takeIf { it.startsWith("sha256:") }
                    ?.removePrefix("sha256:")?.takeIf(updateSha256Pattern::matches)
                ReleaseAsset(name, url, digest)
            }
            val selected = selectAsset(assets.map { it.name to it.url }, version, target)
            val asset = selected?.let { (name, url) -> assets.firstOrNull { it.name == name && it.url == url } }
                ?.takeIf { it.sha256 != null }
            return AppUpdate(
                version = version,
                title = root.string("name")?.takeIf { it.isNotBlank() } ?: tag,
                notes = root.string("body").orEmpty(),
                assetUrl = asset?.url,
                assetName = asset?.name,
                assetSha256 = asset?.sha256,
                pageUrl = pageUrl,
            )
        }

        /** The first asset that matches the platform, preferring one named for this version. */
        internal fun selectAsset(
            assets: List<Pair<String, String>>,
            version: String,
            target: UpdateTarget,
        ): Pair<String, String>? {
            val suffix = when (target) {
                UpdateTarget.ANDROID -> ".apk"
                UpdateTarget.WINDOWS -> "-setup.exe"
                UpdateTarget.LINUX -> return null
            }
            val candidates = assets.filter { (name, _) ->
                name.startsWith("WorkshopManager-") && name.endsWith(suffix, ignoreCase = true)
            }
            return candidates.firstOrNull { (name, _) -> name.contains(version) }
                ?: candidates.firstOrNull()
        }

        private fun JsonObject.string(key: String): String? =
            runCatching { this[key]?.jsonPrimitive?.contentOrNull }.getOrNull()

        private fun JsonObject.boolean(key: String): Boolean? =
            runCatching { this[key]?.jsonPrimitive?.booleanOrNull }.getOrNull()
    }
}
