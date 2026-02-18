# Spectrum Analyser

## What This Is

A desktop spectrum analyser built in Clojure that captures audio from a Dirtywave M8 tracker via USB audio and displays the frequency spectrum mapped against a piano keyboard. It provides both a real-time bar display (amplitude per piano key) and a scrolling spectrogram/piano roll hybrid, rendered in an M8-inspired pixel aesthetic.

## Core Value

Real-time visualization of FM synthesis frequencies mapped to piano keys, so the user can see exactly where their sounds sit on a keyboard.

## Requirements

### Validated

(None yet — ship to validate)

### Active

- [ ] Capture audio from M8 USB audio device (auto-detect, fallback to device picker)
- [ ] Perform FFT analysis and map frequency bins to piano keys (A0–C8, 88 keys)
- [ ] Display real-time vertical bar view (one bar per piano key, height = amplitude)
- [ ] Display scrolling piano roll spectrogram (piano keys on Y-axis, time on X-axis)
- [ ] Toggle or show both views simultaneously
- [ ] M8-inspired pixel aesthetic (dark background, low-res/retro style)
- [ ] Responsive real-time performance (low latency from audio input to visual update)

### Out of Scope

- Snapshot/freeze/overlay features — v2 after core works
- Browser-based version — desktop only
- MIDI output or note detection — visual only
- Audio recording or playback — analysis only
- Frequencies beyond piano range (>~4186 Hz) — A0–C8 covers the use case

## Context

- The Dirtywave M8 is a portable tracker/synth that appears as a USB audio device when connected to a computer
- FM synthesis produces complex harmonic content — seeing which harmonics land on which piano keys helps with sound design
- Clojure on JVM gives access to `javax.sound.sampled` for audio capture and JavaFX/Swing for GUI
- The M8 has a distinctive low-resolution screen aesthetic — the analyser should feel like it belongs alongside the hardware

## Constraints

- **Language**: Clojure (JVM) — user preference
- **Platform**: macOS desktop (Darwin) — primary development environment
- **Audio**: Must work with USB audio class-compliant devices
- **Performance**: Real-time FFT and rendering at usable frame rates (target 30+ fps)

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Clojure (JVM) | User preference, good Java interop for audio/GUI | — Pending |
| Desktop app, not browser | Lower latency, direct audio device access | — Pending |
| Piano range A0–C8 only | Covers musical frequencies relevant to FM sound design | — Pending |
| M8 auto-detect with fallback | Convenience for primary use case, flexibility for others | — Pending |

---
*Last updated: 2026-02-18 after initialization*
