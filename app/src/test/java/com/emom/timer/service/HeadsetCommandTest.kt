package com.emom.timer.service

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeadsetCommandTest {
    @Test fun onePressStartsAndStopsWhateverTheHeadsetThinksIsPlaying() = listOf(
        KeyEvent.KEYCODE_MEDIA_PLAY,
        KeyEvent.KEYCODE_MEDIA_PAUSE,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        KeyEvent.KEYCODE_HEADSETHOOK,
    ).forEach { assertEquals(HeadsetCommand.TOGGLE, headsetCommand(it)) }

    @Test fun twoPressesResetAndThreeDoNothing() {
        assertEquals(HeadsetCommand.RESET, headsetCommand(KeyEvent.KEYCODE_MEDIA_NEXT))
        assertEquals(HeadsetCommand.IGNORE, headsetCommand(KeyEvent.KEYCODE_MEDIA_PREVIOUS))
    }

    @Test fun otherKeysAreLeftAlone() = assertNull(headsetCommand(KeyEvent.KEYCODE_VOLUME_UP))
}
