package com.emom.timer.service

import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * Whether a phone or internet call is in progress; ringing does not count. Reads the audio mode,
 * which needs no permission. Emits the current value first.
 */
fun callActive(context: Context): Flow<Boolean> {
    val audio = context.getSystemService(AudioManager::class.java)
    val modes: Flow<Int> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        callbackFlow {
            val listener = AudioManager.OnModeChangedListener { trySend(it) }
            trySend(audio.mode)
            audio.addOnModeChangedListener(ContextCompat.getMainExecutor(context), listener)
            awaitClose { audio.removeOnModeChangedListener(listener) }
        }
    } else {
        flow {
            while (true) {
                emit(audio.mode)
                delay(1_000)
            }
        }
    }
    return modes
        .map { it == AudioManager.MODE_IN_CALL || it == AudioManager.MODE_IN_COMMUNICATION }
        .distinctUntilChanged()
}
