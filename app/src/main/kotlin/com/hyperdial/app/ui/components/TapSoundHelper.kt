package com.hyperdial.app.ui.components

import android.view.SoundEffectConstants
import android.view.View

/**
 * Plays Android's native system click sound effect.
 * Automatically respects the user's system "Tap sounds" (SOUND_EFFECTS_ENABLED) setting —
 * silent when disabled in Settings, identical to system apps when enabled.
 */
fun View.playSystemTapSound() {
    runCatching {
        playSoundEffect(SoundEffectConstants.CLICK)
    }
}
