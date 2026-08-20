from __future__ import annotations

import json
import wave
from pathlib import Path

import numpy as np


ROOT = Path(__file__).resolve().parents[1]
FILES = {
    "pause_noise": ROOT / "build/audio-analysis/pause_noise.wav",
    "propeller": ROOT / "build/audio-analysis/propeller.wav",
    "underwater_mix": ROOT / "build/audio-analysis/underwater_mix.wav",
    "lava_mix": ROOT / "build/audio-analysis/lava_mix.wav",
}


def load_wav(path: Path) -> tuple[int, np.ndarray]:
    with wave.open(str(path), "rb") as source:
        rate = source.getframerate()
        channels = source.getnchannels()
        width = source.getsampwidth()
        data = source.readframes(source.getnframes())
    if width != 2:
        raise ValueError(f"Expected 16-bit PCM: {path}")
    samples = np.frombuffer(data, dtype="<i2").astype(np.float64) / 32768.0
    if channels > 1:
        samples = samples.reshape(-1, channels).mean(axis=1)
    return rate, samples


def averaged_spectrum(samples: np.ndarray, rate: int) -> tuple[np.ndarray, np.ndarray]:
    size = 16384
    hop = size // 2
    if samples.size < size:
        samples = np.pad(samples, (0, size - samples.size))
    starts = range(0, max(samples.size - size + 1, 1), hop)
    window = np.hanning(size)
    spectra = []
    for start in starts:
        frame = samples[start:start + size]
        if frame.size < size:
            frame = np.pad(frame, (0, size - frame.size))
        frame = frame - frame.mean()
        spectra.append(np.abs(np.fft.rfft(frame * window)) ** 2)
    power = np.mean(spectra, axis=0)
    freqs = np.fft.rfftfreq(size, 1.0 / rate)
    return freqs, power


def spectral_vector(freqs: np.ndarray, power: np.ndarray) -> tuple[np.ndarray, np.ndarray]:
    grid = np.arange(80.0, 8000.1, 5.0)
    db = 10.0 * np.log10(np.interp(grid, freqs, power) + 1e-20)
    # Remove the broad spectral tilt so that tonal ridges, not generic bass energy,
    # dominate the comparison.
    kernel = np.ones(41) / 41.0
    baseline = np.convolve(db, kernel, mode="same")
    detail = db - baseline
    detail -= detail.mean()
    norm = np.linalg.norm(detail)
    if norm:
        detail /= norm
    return grid, detail


def cosine(a: np.ndarray, b: np.ndarray) -> float:
    denom = np.linalg.norm(a) * np.linalg.norm(b)
    return float(np.dot(a, b) / denom) if denom else 0.0


def best_pitch_match(
    target_grid: np.ndarray,
    target: np.ndarray,
    reference_grid: np.ndarray,
    reference: np.ndarray,
) -> tuple[float, float]:
    best_score = -1.0
    best_ratio = 1.0
    for ratio in np.linspace(0.5, 2.0, 601):
        warped = np.interp(target_grid / ratio, reference_grid, reference, left=0.0, right=0.0)
        score = cosine(target, warped)
        if score > best_score:
            best_score = score
            best_ratio = float(ratio)
    return best_score, best_ratio


def strongest_peaks(freqs: np.ndarray, power: np.ndarray, count: int = 12) -> list[dict[str, float]]:
    mask = (freqs >= 80.0) & (freqs <= 3000.0)
    f = freqs[mask]
    db = 10.0 * np.log10(power[mask] + 1e-20)
    candidates = np.where((db[1:-1] > db[:-2]) & (db[1:-1] >= db[2:]))[0] + 1
    order = candidates[np.argsort(db[candidates])[::-1]]
    chosen: list[int] = []
    for index in order:
        if all(abs(f[index] - f[old]) >= 12.0 for old in chosen):
            chosen.append(int(index))
            if len(chosen) == count:
                break
    return [
        {"hz": round(float(f[index]), 1), "relative_db": round(float(db[index] - db.max()), 1)}
        for index in chosen
    ]


def envelope_vector(samples: np.ndarray, rate: int) -> tuple[np.ndarray, np.ndarray]:
    # 10 ms RMS envelope, then compare its modulation spectrum up to 40 Hz.
    frame = max(1, rate // 100)
    usable = samples[: samples.size - (samples.size % frame)]
    rms = np.sqrt(np.mean(usable.reshape(-1, frame) ** 2, axis=1) + 1e-20)
    rms -= rms.mean()
    size = 1
    while size < rms.size:
        size *= 2
    spectrum = np.abs(np.fft.rfft(rms * np.hanning(rms.size), n=size)) ** 2
    freqs = np.fft.rfftfreq(size, d=frame / rate)
    grid = np.arange(0.25, 40.01, 0.25)
    vector = np.log10(np.interp(grid, freqs, spectrum) + 1e-20)
    vector -= vector.mean()
    norm = np.linalg.norm(vector)
    if norm:
        vector /= norm
    return grid, vector


def main() -> None:
    loaded = {name: load_wav(path) for name, path in FILES.items()}
    spectra = {name: averaged_spectrum(samples, rate) for name, (rate, samples) in loaded.items()}
    vectors = {name: spectral_vector(*spectrum) for name, spectrum in spectra.items()}
    envelopes = {name: envelope_vector(samples, rate) for name, (rate, samples) in loaded.items()}

    target_grid, target_vector = vectors["pause_noise"]
    target_env_grid, target_env = envelopes["pause_noise"]
    comparisons = {}
    for name in ("propeller", "underwater_mix", "lava_mix"):
        grid, vector = vectors[name]
        env_grid, env = envelopes[name]
        pitch_score, pitch_ratio = best_pitch_match(target_grid, target_vector, grid, vector)
        comparisons[name] = {
            "same_pitch_tonal_similarity": round(cosine(target_vector, vector), 4),
            "best_pitch_tonal_similarity": round(pitch_score, 4),
            "best_frequency_ratio": round(pitch_ratio, 4),
            "envelope_modulation_similarity": round(
                cosine(target_env, np.interp(target_env_grid, env_grid, env)), 4
            ),
        }

    report = {
        "duration_seconds": {
            name: round(samples.size / rate, 3) for name, (rate, samples) in loaded.items()
        },
        "strongest_peaks": {
            name: strongest_peaks(*spectra[name]) for name in spectra
        },
        "pause_noise_comparisons": comparisons,
    }
    output = ROOT / "build/audio-analysis/report.json"
    output.write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
