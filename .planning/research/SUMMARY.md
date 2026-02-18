# Project Research Summary

**Project:** Spectrum Analyser
**Domain:** Real-time audio analysis desktop application (Clojure/JVM)
**Researched:** 2026-02-18
**Confidence:** HIGH

## Executive Summary

This is a real-time audio spectrum analyser that captures USB audio from a Dirtywave M8 tracker and visualises frequencies mapped to piano keys. The core technical challenge is a three-stage pipeline: audio capture (javax.sound.sampled), FFT analysis (commons-math3), and real-time rendering (JavaFX Canvas via cljfx). The M8-inspired pixel aesthetic and piano key mapping are the differentiators — most spectrum analysers show Hz axes, not musical note mapping.

The recommended approach uses Clojure on JVM with careful performance management: Java primitive arrays for the audio/FFT hot path (avoiding GC pressure), Clojure atoms for lock-free thread communication, and JavaFX Canvas for pixel-style rendering. The architecture is a classic producer-consumer pattern: a dedicated audio thread captures and analyses, publishing results to an atom that the GUI thread reads at 30fps.

Key risks are JVM GC pauses disrupting the audio pipeline (mitigate with pre-allocated arrays), low-frequency resolution requiring large FFT windows (use 4096+ samples), and macOS quirks with USB audio device enumeration. All are well-understood problems with known solutions.

## Key Findings

### Recommended Stack

Clojure 1.12+ on JDK 21 LTS, using cljfx as the JavaFX wrapper for declarative UI. Audio capture via JDK's built-in javax.sound.sampled (TargetDataLine). FFT via Apache commons-math3 (FastFourierTransformer) — well-tested and sufficient. JavaFX Canvas for custom pixel rendering.

**Core technologies:**
- **Clojure 1.12 + deps.edn**: Application language and build — user requirement, excellent Java interop
- **cljfx 1.9+**: Declarative JavaFX wrapper — functional, idiomatic Clojure GUI development
- **javax.sound.sampled**: Audio capture — JDK built-in, no external dependencies, USB audio support
- **commons-math3**: FFT computation — reliable, performant, well-documented

### Expected Features

**Must have (table stakes):**
- Real-time frequency display with responsive updates
- Audio device selection (dropdown)
- dB amplitude scaling
- Frequency/key labels on axes

**Should have (differentiators):**
- Piano key mapping (A0-C8) — the core unique value
- Dual view (bars + scrolling spectrogram)
- M8-inspired pixel aesthetic
- M8 auto-detection

**Defer (v2+):**
- Freeze/snapshot, peak hold, adjustable FFT size
- Export, multiple inputs, colour themes

### Architecture Approach

Producer-consumer pattern with a dedicated audio thread and a GUI render loop. The audio thread captures PCM samples, applies a Hann window, computes FFT, extracts magnitudes, converts to dB, maps to 88 piano keys, and publishes a float[88] array to a Clojure atom. The JavaFX AnimationTimer reads this atom at 30fps and renders to two Canvas elements (bar view + scrolling spectrogram).

**Major components:**
1. **Audio Capture** — TargetDataLine reading on dedicated thread, device enumeration/detection
2. **FFT/Analysis Pipeline** — windowing, FFT, magnitude, dB, piano key mapping (pure functions)
3. **Rendering Engine** — JavaFX Canvas for bar view and scrolling spectrogram, pixel aesthetic
4. **App State** — Clojure atoms bridging audio thread and GUI thread

### Critical Pitfalls

1. **Low-frequency resolution** — FFT size must be 4096+ to distinguish lowest piano keys. Use large window or interpolation.
2. **GC pauses in audio loop** — Use Java primitive arrays for hot path, not Clojure collections. Set G1GC with low pause targets.
3. **Spectral leakage** — Apply Hann window before FFT or single tones smear across multiple keys.
4. **macOS USB device quirks** — javax.sound.sampled may not enumerate USB devices reliably. Include refresh button and fallback.
5. **Log vs linear bin mapping** — Piano keys are logarithmic. Must calculate per-key frequency bands on log scale.

## Implications for Roadmap

### Phase 1: Audio Capture & Analysis Pipeline
**Rationale:** Everything depends on getting audio in and FFT working correctly. All critical pitfalls (GC, resolution, windowing, device detection) must be addressed here.
**Delivers:** Working audio capture from M8, correct FFT with piano key mapping, verified output data
**Addresses:** Audio device selection, M8 auto-detect, FFT analysis, piano key mapping
**Avoids:** GC pauses, spectral leakage, low-frequency resolution, device enumeration issues

### Phase 2: Real-Time Visualization
**Rationale:** With correct analysis data flowing, build both visual displays
**Delivers:** Bar view per piano key, scrolling spectrogram, M8 pixel aesthetic
**Uses:** JavaFX Canvas, cljfx, AnimationTimer
**Implements:** Both rendering components, theme/styling

### Phase 3: Integration & Polish
**Rationale:** Connect everything, handle edge cases, polish UX
**Delivers:** Complete working application with device disconnect handling, proper labels, responsive layout
**Addresses:** UX pitfalls (labels, scaling, feedback), error handling, app lifecycle

### Phase Ordering Rationale

- Audio capture and analysis MUST come first — both views depend on correct spectrum data
- Visualization depends on analysis output format being stable — build views on verified data
- Polish comes last — can't polish what doesn't exist

### Research Flags

Phases likely needing deeper research during planning:
- **Phase 1:** macOS-specific javax.sound.sampled behavior with USB devices — test early with real M8 hardware
- **Phase 2:** JavaFX Canvas pixel rendering performance — may need optimization techniques

Phases with standard patterns (skip research-phase):
- **Phase 3:** Standard application polish, well-documented patterns

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | MEDIUM | Library versions need verification against current Clojars/Maven |
| Features | HIGH | Well-understood domain, clear user need |
| Architecture | HIGH | Standard real-time audio patterns, well-proven on JVM |
| Pitfalls | HIGH | Well-documented issues in JVM audio community |

**Overall confidence:** HIGH

### Gaps to Address

- **cljfx version compatibility**: Verify latest cljfx version works with JDK 21 and OpenJFX 21 during Phase 1 setup
- **M8 USB audio device name**: Need to discover actual device name string on macOS for auto-detection — test with real hardware
- **Canvas pixel rendering performance**: May need benchmarking during Phase 2 to choose between Canvas and WritableImage approaches

## Sources

### Primary (HIGH confidence)
- javax.sound.sampled JDK API (stable, well-documented)
- FFT theory and piano frequency mathematics (textbook knowledge)
- Clojure concurrency model documentation

### Secondary (MEDIUM confidence)
- cljfx library documentation and examples
- commons-math3 FFT API
- JavaFX Canvas rendering patterns

### Tertiary (LOW confidence)
- Specific library version numbers (training data, verify before use)
- macOS USB audio device behavior specifics

---
*Research completed: 2026-02-18*
*Ready for roadmap: yes*
