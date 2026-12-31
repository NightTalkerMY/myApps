package my.nighttalker.sidea

import android.content.Context
import android.content.SharedPreferences
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer

const val PROFILE_KEY = "sound_profile"

fun Context.soundSettings(): SharedPreferences = getSharedPreferences("sound", Context.MODE_PRIVATE)
fun SharedPreferences.profile() = SoundProfile.fromKey(getString(PROFILE_KEY, null))

@UnstableApi
internal class SoundProcessor : BaseAudioProcessor() {
    @Volatile var selected = SoundProfile.ORIGINAL
    private var engine: PureSound? = null
    private var meter: SongMeter? = null
    var bufferTimeUs = 0L

    fun updateClock(positionUs: Long) {
        CatChoir.voice = meter?.at(positionUs) ?: Voice()
    }

    // Stay in the PCM chain even in Original mode so switching never restarts playback.
    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount in 1..2)
            inputAudioFormat else AudioFormat.NOT_SET

    override fun onFlush() {
        onReset()
        if (inputAudioFormat == AudioFormat.NOT_SET) return
        engine = PureSound(inputAudioFormat.sampleRate, inputAudioFormat.channelCount, selected)
        meter = SongMeter(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
    }

    override fun onReset() {
        engine = null
        meter = null
        CatChoir.voice = Voice()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // Media3 polls the chain with a shared empty buffer while draining.
        if (!inputBuffer.hasRemaining()) return
        meter?.feed(inputBuffer, bufferTimeUs)
        val output = replaceOutputBuffer(inputBuffer.remaining())
        checkNotNull(engine).process(inputBuffer, output, selected)
        output.flip()
    }
}

@UnstableApi
internal class SoundRenderers(context: Context, private val processor: SoundProcessor) :
    DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink {
        val sink = DefaultAudioSink.Builder(context)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioProcessors(arrayOf(processor))
            .build()
        return object : ForwardingAudioSink(sink) {
            override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, count: Int): Boolean {
                processor.bufferTimeUs = presentationTimeUs
                return super.handleBuffer(buffer, presentationTimeUs, count)
            }

            override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
                val clock = super.getCurrentPositionUs(sourceEnded)
                processor.updateClock(clock)
                return clock
            }
        }
    }
}
