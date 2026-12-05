package com.joker.coolmall.feature.user.view

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.joker.coolmall.core.data.repository.AvatarRepository
import com.joker.coolmall.core.flutter.FlutterPage
import com.joker.coolmall.core.navigation.user.UserRoutes
import com.joker.coolmall.core.ui.R
import com.joker.coolmall.core.util.toast.ToastUtils
import com.joker.coolmall.feature.user.viewmodel.AvatarViewModel
import com.joker.coolmall.navigation.navigateBack
import com.joker.coolmall.navigation.navigateBackTo
import io.flutter.plugin.common.MethodChannel
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AvatarFileProvider : FileProvider()

private class PickerRequest {
    var result: CompletableDeferred<Uri?>? = null
    var cameraUri: Uri? = null

    suspend fun await(launch: () -> Unit): Uri? {
        check(result == null)
        val pending = CompletableDeferred<Uri?>()
        result = pending
        return try {
            launch()
            pending.await()
        } finally {
            result = null
            cameraUri = null
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun AvatarRoute(model: AvatarViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val picker = remember { PickerRequest() }
    var sessionExpired by remember { mutableStateOf(false) }
    val album =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picker.result?.complete(it) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) {
        picker.result?.complete(picker.cameraUri.takeIf { _ -> it })
    }
    val document =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) {
            picker.result?.complete(it)
        }
    FlutterPage(
        route = "/profile/avatar",
        arguments = mapOf("cachedAvatarPreview" to true),
        onClose = {
            if (sessionExpired) {
                navigateBackTo(UserRoutes.Profile, inclusive = true)
            } else {
                navigateBack()
            }
        },
        onFailure = { navigateBack() },
        connect = { connection ->
            val directory = File(context.cacheDir, "avatar/${connection.id}-${UUID.randomUUID()}").apply { mkdirs() }
            val channel = MethodChannel(connection.messenger, "coolmall/avatar/${connection.id}")
            var work: Job? = null
            channel.setMethodCallHandler { call, reply ->
                if (call.method == "close") {
                    reply.success(null)
                    connection.close()
                } else if (work?.isCompleted == false) {
                    reply.error("busy", null, null)
                } else {
                    work = connection.scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        respondToAvatarCall(
                            reply,
                            onSessionExpired = {
                                sessionExpired = true
                                ToastUtils.showError(R.string.login_expired)
                                connection.close()
                            },
                        ) {
                            val current = model.current()
                            when (call.method) {
                                "preview" -> reply.success(current)

                                "current" -> reply.success(model.refresh())

                                "pick" -> {
                                    val uri = picker.await {
                                        when (call.arguments) {
                                            "camera" -> {
                                                val target = avatarUri(context, File(directory, "camera.jpg"))
                                                picker.cameraUri = target
                                                camera.launch(target)
                                            }

                                            "album" -> album.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                                                ),
                                            )

                                            else -> error("Unknown source")
                                        }
                                    }
                                    model.current()
                                    val path = uri?.let { copyCandidate(context, it, directory) }
                                    model.current()
                                    reply.success(path)
                                }

                                "commit" -> {
                                    val bytes = pngBytes(call.arguments)
                                    val file = File(directory, "crop.png")
                                    withContext(Dispatchers.IO) { file.writeBytes(bytes) }
                                    reply.success(model.commit(bytes, avatarUri(context, file)))
                                }

                                "saveToGallery" -> {
                                    val bytes = pngBytes(call.arguments)
                                    val name = "CoolMall-${System.currentTimeMillis()}.png"
                                    val destination = if (Build.VERSION.SDK_INT >=
                                        29
                                    ) {
                                        null
                                    } else {
                                        picker.await { document.launch(name) }
                                    }
                                    model.current()
                                    reply.success(savePhoto(context, name, bytes, destination))
                                }

                                else -> reply.notImplemented()
                            }
                        }
                    }
                }
            }
            AutoCloseable {
                channel.setMethodCallHandler(null)
                work?.cancel()
                work?.invokeOnCompletion { directory.deleteRecursively() } ?: directory.deleteRecursively()
            }
        },
    )
}

internal suspend fun respondToAvatarCall(
    reply: MethodChannel.Result,
    onSessionExpired: () -> Unit,
    action: suspend () -> Unit,
) {
    try {
        currentCoroutineContext().ensureActive()
        action()
    } catch (cancelled: CancellationException) {
        reply.error("avatar_cancelled", null, null)
        throw cancelled
    } catch (_: AvatarRepository.SessionExpired) {
        onSessionExpired()
        reply.error("avatar_session_expired", null, null)
    } catch (_: AvatarRepository.SessionUnavailable) {
        reply.error("avatar_session_unavailable", null, null)
    } catch (_: Exception) {
        reply.error("avatar_failed", null, null)
    }
}

private fun avatarUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.avatar", file)

private fun pngBytes(value: Any?): ByteArray {
    val bytes = value as? ByteArray ?: error("Missing PNG")
    require(
        bytes.size in 24..(2 * 1024 * 1024) &&
            bytes.take(4) == listOf(0x89.toByte(), 80.toByte(), 78.toByte(), 71.toByte()),
    )
    return bytes
}

private suspend fun copyCandidate(context: Context, uri: Uri, directory: File): String = withContext(Dispatchers.IO) {
    val target = File(directory, "candidate")
    try {
        requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
            target.outputStream().use { out ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0
                while (true) {
                    ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= 32 * 1024 * 1024)
                    out.write(buffer, 0, read)
                }
            }
        }
        target.absolutePath
    } catch (failure: Exception) {
        target.delete()
        throw failure
    }
}

private suspend fun savePhoto(context: Context, name: String, bytes: ByteArray, destination: Uri?): Boolean =
    withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT < 29) {
            if (destination == null) return@withContext false
            requireNotNull(resolver.openOutputStream(destination)).use { it.write(bytes) }
            return@withContext true
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CoolMall")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        try {
            requireNotNull(resolver.openOutputStream(uri)).use { it.write(bytes) }
            check(
                resolver.update(
                    uri,
                    ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    },
                    null,
                    null,
                ) ==
                    1,
            )
        } catch (failure: Exception) {
            resolver.delete(uri, null, null)
            throw failure
        }
        true
    }
