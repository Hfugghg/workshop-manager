package app.workshopmanager.update

import app.workshopmanager.data.Settings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateControllerTest {
    private val newer = AppUpdate("0.2.0", "v0.2.0", "notes", "https://example.com/app.apk")

    private fun settingsWith(check: Boolean) = Settings(
        proxy = "",
        hideMature = false,
        dynamicColor = false,
        appId = 0,
        appName = "",
        noticeAccepted = true,
        wifiOnly = false,
        autoUpdateCheck = check,
    )

    @Test
    fun checksOnlyWhileEnabled() = runTest {
        val settings = MutableStateFlow(settingsWith(false))
        var checks = 0
        val controller = UpdateController(
            scope = backgroundScope,
            settings = settings,
            check = { checks++; newer },
            ignoredVersion = { "" },
            ignoreVersion = {},
            startDelayMillis = 0,
            intervalMillis = 1_000,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
        controller.start()
        runCurrent()
        assertEquals(0, checks)
        assertNull(controller.update.value)

        settings.value = settingsWith(true)
        runCurrent()
        assertEquals(1, checks)
        assertEquals(newer, controller.update.value)

        settings.value = settingsWith(false)
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(1, checks)
    }

    @Test
    fun declinedVersionIsNotOfferedAgain() = runTest {
        val settings = MutableStateFlow(settingsWith(true))
        var current = newer
        var checks = 0
        var ignored = ""
        val controller = UpdateController(
            scope = backgroundScope,
            settings = settings,
            check = { checks++; current },
            ignoredVersion = { ignored },
            ignoreVersion = { ignored = it },
            startDelayMillis = 0,
            intervalMillis = 1_000,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
        controller.start()
        runCurrent()
        assertEquals(newer, controller.update.value)

        controller.dismiss()
        assertNull(controller.update.value)
        assertEquals("0.2.0", ignored)

        // The same release found by a later check stays hidden.
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(2, checks)
        assertNull(controller.update.value)

        // A newer release is offered again.
        current = newer.copy(version = "0.3.0")
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals("0.3.0", controller.update.value?.version)
    }

    @Test
    fun failedChecksAreIgnored() = runTest {
        val controller = UpdateController(
            scope = backgroundScope,
            settings = MutableStateFlow(settingsWith(true)),
            check = { error("offline") },
            ignoredVersion = { "" },
            ignoreVersion = {},
            startDelayMillis = 0,
            intervalMillis = 1_000,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
        controller.start()
        runCurrent()
        assertNull(controller.update.value)
    }

    @Test
    fun downloadUsesTheThreadSettingAndCanInstallAgainAfterCancellation() = runTest {
        val settings = MutableStateFlow(settingsWith(true).copy(downloadThreads = 5))
        var ignored = ""
        var usedThreads = 0
        val installed = mutableListOf<File>()
        val controller = UpdateController(
            scope = backgroundScope,
            settings = settings,
            check = { newer },
            ignoredVersion = { ignored },
            ignoreVersion = { ignored = it },
            startDelayMillis = 0,
            intervalMillis = 60_000,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            downloadFile = { update, threads, onProgress ->
                usedThreads = threads
                onProgress(50, 100, 10)
                File("updates/${update.version}/app.apk")
            },
            install = { file -> installed += file; UpdateInstallResult.Started },
            threads = { settings.value.downloadThreads },
        )
        controller.start()
        runCurrent()
        assertEquals(newer, controller.update.value)

        controller.startDownload()
        runCurrent()
        assertEquals(5, usedThreads)
        assertEquals(listOf("app.apk"), installed.map { it.name })
        assertEquals("", ignored)
        assertEquals(newer, controller.update.value)
        assertFalse(assertIs<UpdateDownloadState.Ready>(controller.download.value).needsPermission)

        controller.installReady()
        runCurrent()
        assertEquals(listOf("app.apk", "app.apk"), installed.map { it.name })
        assertEquals("", ignored)
    }

    @Test
    fun installPermissionKeepsDialogReadyForAnotherTap() = runTest {
        var ignored = ""
        var installs = 0
        val controller = UpdateController(
            scope = backgroundScope,
            settings = MutableStateFlow(settingsWith(true)),
            check = { newer },
            ignoredVersion = { ignored },
            ignoreVersion = { ignored = it },
            startDelayMillis = 0,
            intervalMillis = 60_000,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            downloadFile = { update, _, _ -> File("updates/${update.version}/app.apk") },
            install = {
                installs++
                if (installs == 1) UpdateInstallResult.NeedsPermission else UpdateInstallResult.Started
            },
        )
        controller.start()
        runCurrent()
        controller.startDownload()
        runCurrent()
        val ready = assertIs<UpdateDownloadState.Ready>(controller.download.value)
        assertEquals("app.apk", ready.file.name)
        assertTrue(ready.needsPermission)
        assertEquals(newer, controller.update.value)
        assertEquals("", ignored)

        controller.installReady()
        runCurrent()
        assertEquals(2, installs)
        assertEquals(newer, controller.update.value)
        assertFalse(assertIs<UpdateDownloadState.Ready>(controller.download.value).needsPermission)
        assertEquals("", ignored)
    }

    @Test
    fun failedDownloadCanBeRetriedAndCancelled() = runTest {
        var attempts = 0
        val controller = UpdateController(
            scope = backgroundScope,
            settings = MutableStateFlow(settingsWith(true)),
            check = { newer },
            ignoredVersion = { "" },
            ignoreVersion = {},
            startDelayMillis = 0,
            intervalMillis = 60_000,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            downloadFile = { update, _, _ ->
                attempts++
                if (attempts == 1) throw IOException("offline")
                if (attempts == 2) awaitCancellation()
                File("updates/${update.version}/app.apk")
            },
            install = { UpdateInstallResult.NeedsPermission },
        )
        controller.start()
        runCurrent()
        controller.startDownload()
        runCurrent()
        val failed = assertIs<UpdateDownloadState.Failed>(controller.download.value)
        assertEquals("offline", failed.message)

        controller.retryDownload()
        runCurrent()
        assertIs<UpdateDownloadState.Downloading>(controller.download.value)
        controller.cancelDownload()
        runCurrent()
        assertEquals(UpdateDownloadState.Idle, controller.download.value)
        assertEquals(newer, controller.update.value)

        controller.startDownload()
        runCurrent()
        assertTrue(attempts == 3)
        assertIs<UpdateDownloadState.Ready>(controller.download.value)
    }

    @Test
    fun immediateRetryWaitsForCancelledDownloadCleanup() = runTest {
        val finishCleanup = CompletableDeferred<Unit>()
        var attempts = 0
        var installs = 0
        val controller = UpdateController(
            scope = backgroundScope,
            settings = MutableStateFlow(settingsWith(true)),
            check = { newer },
            ignoredVersion = { "" },
            ignoreVersion = {},
            startDelayMillis = 0,
            intervalMillis = 60_000,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            downloadFile = { update, _, _ ->
                attempts++
                if (attempts == 1) {
                    try {
                        awaitCancellation()
                    } finally {
                        withContext(NonCancellable) { finishCleanup.await() }
                    }
                }
                File("updates/${update.version}/app.apk")
            },
            install = { installs++; UpdateInstallResult.Started },
        )
        controller.start()
        runCurrent()
        controller.startDownload()
        runCurrent()
        controller.cancelDownload()
        controller.startDownload()
        controller.cancelDownload()
        controller.startDownload()

        try {
            runCurrent()
            assertEquals(1, attempts)
            assertEquals(0, installs)
            assertIs<UpdateDownloadState.Downloading>(controller.download.value)
        } finally {
            finishCleanup.complete(Unit)
        }
        runCurrent()
        assertEquals(2, attempts)
        assertEquals(1, installs)
        assertIs<UpdateDownloadState.Ready>(controller.download.value)
    }
}
