import org.lwjgl.BufferUtils;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class TolokaAudioPreviewMixer {
    private static final int OUTPUT_RATE = 48_000;
    private static final int OUTPUT_CHANNELS = 2;
    private static final int PREVIEW_SECONDS = 12;

    private TolokaAudioPreviewMixer() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            throw new IllegalArgumentException("Usage: <gurgle.ogg> <propeller.ogg> <output.wav>");
        }

        AudioData gurgle = decode(Path.of(args[0]));
        AudioData propeller = decode(Path.of(args[1]));
        int frames = OUTPUT_RATE * PREVIEW_SECONDS;
        float[] mix = new float[frames * OUTPUT_CHANNELS];

        // Normalize both source layers first, then keep the gurgle layer 6 dB louder.
        double gurgleGain = 0.22D / Math.max(0.0001D, gurgle.rms());
        double propellerGain = 0.11D / Math.max(0.0001D, propeller.rms());
        for (int frame = 0; frame < frames; frame++) {
            for (int channel = 0; channel < OUTPUT_CHANNELS; channel++) {
                double g = gurgle.sampleLooped(frame, channel, OUTPUT_RATE);
                double p = propeller.sampleLooped(frame, channel, OUTPUT_RATE);
                mix[frame * OUTPUT_CHANNELS + channel] = (float) (g * gurgleGain + p * propellerGain);
            }
        }

        applyFade(mix, OUTPUT_RATE / 8);
        limitPeak(mix, 0.92F);
        writeWav(Path.of(args[2]), mix);
    }

    private static AudioData decode(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        ByteBuffer encoded = BufferUtils.createByteBuffer(bytes.length);
        encoded.put(bytes).flip();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer channels = stack.mallocInt(1);
            IntBuffer sampleRate = stack.mallocInt(1);
            ShortBuffer decoded = STBVorbis.stb_vorbis_decode_memory(encoded, channels, sampleRate);
            if (decoded == null) {
                throw new IOException("Unable to decode OGG: " + path);
            }
            try {
                float[] samples = new float[decoded.remaining()];
                for (int i = 0; i < samples.length; i++) {
                    samples[i] = decoded.get() / 32768.0F;
                }
                return new AudioData(samples, channels.get(0), sampleRate.get(0));
            } finally {
                MemoryUtil.memFree(decoded);
            }
        }
    }

    private static void applyFade(float[] samples, int fadeFrames) {
        int frames = samples.length / OUTPUT_CHANNELS;
        for (int frame = 0; frame < fadeFrames; frame++) {
            float gain = frame / (float) fadeFrames;
            float endGain = (fadeFrames - frame) / (float) fadeFrames;
            for (int channel = 0; channel < OUTPUT_CHANNELS; channel++) {
                samples[frame * OUTPUT_CHANNELS + channel] *= gain;
                samples[(frames - 1 - frame) * OUTPUT_CHANNELS + channel] *= endGain;
            }
        }
    }

    private static void limitPeak(float[] samples, float targetPeak) {
        float peak = 0.0F;
        for (float sample : samples) {
            peak = Math.max(peak, Math.abs(sample));
        }
        if (peak <= targetPeak || peak == 0.0F) {
            return;
        }
        float gain = targetPeak / peak;
        for (int i = 0; i < samples.length; i++) {
            samples[i] *= gain;
        }
    }

    private static void writeWav(Path output, float[] samples) throws IOException {
        Files.createDirectories(output.toAbsolutePath().getParent());
        int dataSize = samples.length * Short.BYTES;
        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(Files.newOutputStream(output)))) {
            out.writeBytes("RIFF");
            writeLeInt(out, 36 + dataSize);
            out.writeBytes("WAVEfmt ");
            writeLeInt(out, 16);
            writeLeShort(out, 1);
            writeLeShort(out, OUTPUT_CHANNELS);
            writeLeInt(out, OUTPUT_RATE);
            writeLeInt(out, OUTPUT_RATE * OUTPUT_CHANNELS * Short.BYTES);
            writeLeShort(out, OUTPUT_CHANNELS * Short.BYTES);
            writeLeShort(out, 16);
            out.writeBytes("data");
            writeLeInt(out, dataSize);
            for (float sample : samples) {
                int pcm = Math.round(Math.max(-1.0F, Math.min(1.0F, sample)) * 32767.0F);
                writeLeShort(out, pcm);
            }
        }
    }

    private static void writeLeInt(DataOutputStream out, int value) throws IOException {
        out.writeByte(value & 0xFF);
        out.writeByte((value >>> 8) & 0xFF);
        out.writeByte((value >>> 16) & 0xFF);
        out.writeByte((value >>> 24) & 0xFF);
    }

    private static void writeLeShort(DataOutputStream out, int value) throws IOException {
        out.writeByte(value & 0xFF);
        out.writeByte((value >>> 8) & 0xFF);
    }

    private record AudioData(float[] samples, int channels, int sampleRate) {
        double rms() {
            double sum = 0.0D;
            for (float sample : samples) {
                sum += sample * sample;
            }
            return Math.sqrt(sum / Math.max(1, samples.length));
        }

        float sampleLooped(int outputFrame, int outputChannel, int outputRate) {
            double sourceFrame = outputFrame * (sampleRate / (double) outputRate);
            int frameCount = samples.length / channels;
            int firstFrame = ((int) Math.floor(sourceFrame)) % frameCount;
            int secondFrame = (firstFrame + 1) % frameCount;
            float fraction = (float) (sourceFrame - Math.floor(sourceFrame));
            int sourceChannel = channels == 1 ? 0 : Math.min(outputChannel, channels - 1);
            float first = samples[firstFrame * channels + sourceChannel];
            float second = samples[secondFrame * channels + sourceChannel];
            return first + (second - first) * fraction;
        }
    }
}
