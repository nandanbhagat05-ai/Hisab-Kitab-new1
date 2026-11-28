package com.example.ui.audio

import android.media.AudioManager
import android.media.ToneGenerator
import android.view.SoundEffectConstants
import android.view.View

class CalculatorSoundPlayer {

    private var toneGenerator: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 34)
    } catch (_: Throwable) {
        null
    }

    fun playDigitOrSymbol(symbol: String, fallbackView: View? = null) {
        val tone = when (symbol) {
            "0" -> ToneGenerator.TONE_DTMF_0
            "1" -> ToneGenerator.TONE_DTMF_1
            "2" -> ToneGenerator.TONE_DTMF_2
            "3" -> ToneGenerator.TONE_DTMF_3
            "4" -> ToneGenerator.TONE_DTMF_4
            "5" -> ToneGenerator.TONE_DTMF_5
            "6" -> ToneGenerator.TONE_DTMF_6
            "7" -> ToneGenerator.TONE_DTMF_7
            "8" -> ToneGenerator.TONE_DTMF_8
            "9" -> ToneGenerator.TONE_DTMF_9
            "." -> ToneGenerator.TONE_DTMF_S
            "(", ")" -> ToneGenerator.TONE_DTMF_P
            else -> ToneGenerator.TONE_PROP_BEEP
        }
        playTone(tone, 32, fallbackView)
    }

    fun playEquals(fallbackView: View? = null) {
        playTone(ToneGenerator.TONE_PROP_ACK, 55, fallbackView)
    }

    fun playClearOrBackspace(fallbackView: View? = null) {
        playTone(ToneGenerator.TONE_PROP_BEEP2, 34, fallbackView)
    }

    fun playMemoryOrToggle(fallbackView: View? = null) {
        playTone(ToneGenerator.TONE_PROP_BEEP, 26, fallbackView)
    }

    private fun playTone(toneType: Int, durationMs: Int, fallbackView: View?) {
        val gen = toneGenerator
        if (gen != null) {
            try {
                gen.startTone(toneType, durationMs)
                return
            } catch (_: Throwable) {
            }
        }
        fallbackView?.playSoundEffect(SoundEffectConstants.CLICK)
    }

    fun release() {
        try {
            toneGenerator?.release()
        } catch (_: Throwable) {
        } finally {
            toneGenerator = null
        }
    }
}
