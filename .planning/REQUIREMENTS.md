# Requirements: Spectrum Analyser

**Defined:** 2026-02-18
**Core Value:** Real-time visualization of FM synthesis frequencies mapped to piano keys, so the user can see exactly where their sounds sit on a keyboard.

## v1 Requirements

Requirements for initial release. Each maps to roadmap phases.

### Audio Capture

- [x] **AUDIO-01**: User can see a list of available audio input devices and select one
- [x] **AUDIO-02**: App captures real-time PCM audio from the selected device
- [x] **AUDIO-03**: App auto-detects M8 tracker by scanning device names, falls back to device picker if not found

### Analysis

- [x] **ANAL-01**: App performs Hann-windowed FFT on captured audio buffers
- [x] **ANAL-02**: App converts FFT magnitudes to decibel (dB) scale
- [x] **ANAL-03**: App maps FFT frequency bins to 88 piano keys (A0-C8) using logarithmic frequency bands

### Visualization

- [ ] **VIS-01**: User sees real-time vertical bars, one per piano key, with height representing amplitude
- [ ] **VIS-02**: User sees a scrolling spectrogram with piano keys on Y-axis and time on X-axis
- [x] **VIS-03**: User can view both bar and scrolling displays simultaneously
- [x] **VIS-04**: Displays use M8-inspired pixel aesthetic (dark background, retro/low-res style)
- [ ] **VIS-05**: Piano key labels are visible (at minimum C notes and A4)

### Application

- [ ] **APP-01**: App runs as a desktop window with proper start/stop lifecycle
- [ ] **APP-02**: UI remains responsive during audio capture (audio on separate thread)

## v2 Requirements

Deferred to future release. Tracked but not in current roadmap.

### Enhancements

- **ENH-01**: User can freeze/snapshot the current spectrum for examination
- **ENH-02**: Peak hold indicators show maximum amplitude reached per key
- **ENH-03**: User can adjust FFT window size to trade frequency precision vs time responsiveness
- **ENH-04**: User can adjust scrolling spectrogram speed
- **ENH-05**: App handles device disconnect gracefully (notification, auto-reconnect attempt)

### Export

- **EXP-01**: User can export spectrogram view as image

## Out of Scope

| Feature | Reason |
|---------|--------|
| Note/pitch detection | Polyphonic detection is extremely unreliable with FM synthesis harmonics |
| MIDI output | Depends on note detection which is out of scope |
| Audio recording/playback | Analysis-only tool; user records elsewhere |
| VST/AU plugin format | Completely different architecture; standalone desktop only |
| Frequencies above C8 (~4186 Hz) | Piano range covers the musical frequencies relevant to sound design |
| Browser-based version | Desktop app for lower latency and direct audio device access |
| Multiple audio input comparison | Complex UI, niche use case — defer to v2+ |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| AUDIO-01 | Phase 1 | Complete |
| AUDIO-02 | Phase 1 | Complete |
| AUDIO-03 | Phase 1 | Complete |
| ANAL-01 | Phase 1 | Complete |
| ANAL-02 | Phase 1 | Complete |
| ANAL-03 | Phase 1 | Complete |
| VIS-01 | Phase 2 | Pending |
| VIS-02 | Phase 2 | Pending |
| VIS-03 | Phase 2 | Complete |
| VIS-04 | Phase 2 | Complete |
| VIS-05 | Phase 2 | Pending |
| APP-01 | Phase 3 | Pending |
| APP-02 | Phase 3 | Pending |

**Coverage:**
- v1 requirements: 13 total
- Mapped to phases: 13
- Unmapped: 0

---
*Requirements defined: 2026-02-18*
*Last updated: 2026-02-19 after 01-05 completion — Phase 1 complete (AUDIO-01, AUDIO-02, AUDIO-03, ANAL-01, ANAL-02, ANAL-03 all verified)*
