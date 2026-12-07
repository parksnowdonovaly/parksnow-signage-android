package sk.parksnow.signage.media

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import sk.parksnow.signage.ui.TvButton as Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sk.parksnow.signage.R
import sk.parksnow.signage.player.OfflinePlayerActivity

@Composable
internal fun LocalMediaControls(lifecycle: Lifecycle) {
    val context = LocalContext.current
    val store = remember(context) { LocalMediaStore(context.applicationContext) }
    val preferences = remember(context) { context.getSharedPreferences("offline-player", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var mediaCount by remember { mutableIntStateOf(0) }
    var importing by remember { mutableStateOf(false) }
    var feedback by rememberSaveable { mutableIntStateOf(0) }
    var duration by rememberSaveable {
        mutableStateOf(preferences.getInt("image-seconds", 8).toString())
    }
    val seconds = duration.toIntOrNull()?.takeIf { it in 1..300 }

    LaunchedEffect(store, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                mediaCount = store.list().size
                delay(2_000)
            }
        }
    }

    fun importMedia(sources: suspend () -> List<Uri>, showEmptyInbox: Boolean = false) {
        importing = true
        feedback = 0
        scope.launch {
            try {
                val files = sources()
                if (files.isEmpty() && showEmptyInbox) feedback = R.string.media_inbox_empty
                for (file in files) {
                    try {
                        store.import(file)
                    } catch (_: MediaCapacityException) {
                        feedback = R.string.media_capacity
                        break
                    } catch (_: InvalidMediaException) {
                        feedback = R.string.media_invalid
                    } catch (error: IOException) {
                        Log.w("ParkSnowMedia", "Could not import selected media", error)
                        feedback = R.string.media_import_error
                    } catch (error: SecurityException) {
                        Log.w("ParkSnowMedia", "Selected document could not be opened", error)
                        feedback = R.string.media_import_error
                    }
                }
                mediaCount = store.list().size
            } finally {
                importing = false
            }
        }
    }

    val select = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files ->
        if (files.isNotEmpty()) importMedia({ files })
    }

    Text(stringResource(R.string.media_count, mediaCount))
    Button(enabled = !importing, onClick = {
        feedback = 0
        try {
            select.launch(arrayOf("video/mp4", "image/jpeg", "image/png", "image/webp"))
        } catch (_: ActivityNotFoundException) {
            feedback = R.string.media_picker_unavailable
        }
    }) {
        Text(stringResource(if (importing) R.string.media_importing else R.string.media_import))
    }
    Button(enabled = !importing, onClick = {
        importMedia(store::inboxFiles, showEmptyInbox = true)
    }) {
        Text(stringResource(R.string.media_import_inbox))
    }
    if (feedback != 0) Text(stringResource(feedback))

    OutlinedTextField(
        value = duration,
        onValueChange = { input ->
            if (input.length <= 3 && input.all { it in '0'..'9' }) duration = input
        },
        singleLine = true,
        label = { Text(stringResource(R.string.media_image_seconds)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        isError = seconds == null,
    )
    Button(onClick = {
        context.startActivity(
            Intent(context, OfflinePlayerActivity::class.java).putExtra(OfflinePlayerActivity.SHOW_CLOCK, true),
        )
    }) {
        Text(stringResource(R.string.media_clock))
    }
    Button(enabled = mediaCount > 0 && seconds != null && !importing, onClick = {
        val imageSeconds = seconds ?: return@Button
        preferences.edit { putInt("image-seconds", imageSeconds) }
        context.startActivity(
            Intent(context, OfflinePlayerActivity::class.java)
                .putExtra(OfflinePlayerActivity.IMAGE_DURATION_SECONDS, imageSeconds),
        )
    }) {
        Text(stringResource(R.string.media_play))
    }
}
