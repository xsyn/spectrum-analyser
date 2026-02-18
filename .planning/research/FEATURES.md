# Feature Research

**Domain:** Audio spectrum analyser for musicians/sound designers
**Researched:** 2026-02-18
**Confidence:** HIGH

## Feature Landscape

### Table Stakes (Users Expect These)

Features users assume exist. Missing these = product feels incomplete.

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Real-time frequency display | Core purpose of a spectrum analyser | HIGH | FFT + rendering pipeline is the heart of the app |
| Audio device selection | Users need to pick their input | LOW | Dropdown of available audio inputs |
| Amplitude scaling (dB) | Musicians think in decibels, not linear amplitude | LOW | Log scale conversion on FFT magnitudes |
| Frequency axis labels | Need to know what you're looking at | LOW | Piano key names (C4, A4, etc.) on the axis |
| Responsive to audio changes | Must track sound in real-time, not laggy | HIGH | Buffer size and rendering frame rate critical |
| Window close / quit cleanly | App must release audio resources on exit | LOW | Proper cleanup of audio streams |

### Differentiators (Competitive Advantage)

Features that set the product apart. Not required, but valuable.

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| Piano key mapping | Most analysers show Hz — mapping to keys is unique for musicians | MEDIUM | Bin-to-key mapping with proper log distribution |
| Dual view (bars + scrolling) | See both instant spectrum and time evolution | HIGH | Two synchronized rendering surfaces |
| M8-inspired pixel aesthetic | Visual identity, feels like it belongs with the hardware | MEDIUM | Custom pixel font, limited color palette, chunky rendering |
| M8 auto-detection | Convenience — plug in M8, app finds it | LOW | Scan audio device names for "M8" or "Dirtywave" |
| Peak hold indicators | Shows maximum amplitude reached per key | LOW | Track and slowly decay peak values |
| Adjustable FFT resolution | Trade frequency precision vs time responsiveness | MEDIUM | UI control for FFT window size |

### Anti-Features (Commonly Requested, Often Problematic)

Features that seem good but create problems.

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| Note detection / pitch tracking | "Tell me what note is playing" | Polyphonic detection is extremely hard; FM synthesis produces dense harmonics that confuse pitch detectors | Show amplitude per piano key — user interprets visually |
| Audio recording | "Let me record while analysing" | Adds file I/O complexity, format concerns, storage management | Keep scope to analysis only; user records elsewhere |
| MIDI output | "Send detected notes to DAW" | Same pitch detection problem; unreliable results damage trust | Out of scope — visual tool only |
| Plugin format (VST/AU) | "Run inside my DAW" | Completely different architecture; GUI framework changes; massive scope increase | Standalone desktop app running alongside DAW |

## Feature Dependencies

```
[Audio Capture]
    └──requires──> [Device Selection]
                       └──enhances──> [M8 Auto-detect]

[FFT Analysis]
    └──requires──> [Audio Capture]
                       └──requires──> [Piano Key Mapping]

[Bar View]
    └──requires──> [FFT Analysis + Piano Key Mapping]

[Scrolling View]
    └──requires──> [FFT Analysis + Piano Key Mapping]
    └──requires──> [Bar View] (shared rendering infrastructure)

[Peak Hold]
    └──enhances──> [Bar View]

[Pixel Aesthetic]
    └──enhances──> [Bar View]
    └──enhances──> [Scrolling View]
```

### Dependency Notes

- **FFT Analysis requires Audio Capture:** Can't analyse without input audio
- **Piano Key Mapping requires FFT Analysis:** Need frequency bins to map to keys
- **Both views require Piano Key Mapping:** The key mapping is the shared data model
- **Scrolling View benefits from Bar View:** Share rendering infrastructure, coordinate system, color mapping

## MVP Definition

### Launch With (v1)

Minimum viable product — what's needed to validate the concept.

- [ ] Audio capture from selectable input device (with M8 auto-detect) — core input
- [ ] Real-time FFT analysis — core processing
- [ ] Piano key frequency mapping (A0-C8) — core differentiator
- [ ] Vertical bar display (amplitude per key) — primary visualization
- [ ] Scrolling spectrogram/piano roll — secondary visualization
- [ ] M8-inspired pixel aesthetic — visual identity
- [ ] dB amplitude scaling — musician-friendly units

### Add After Validation (v1.x)

Features to add once core is working.

- [ ] Peak hold indicators — when bar view is solid and users want more detail
- [ ] Adjustable FFT window size — when users want to tune frequency vs time resolution
- [ ] Color palette options — when base aesthetic is established
- [ ] Freeze/snapshot — when users want to examine a moment in detail

### Future Consideration (v2+)

Features to defer until product-market fit is established.

- [ ] Multiple audio input comparison — complex UI, niche use case
- [ ] Frequency range presets (bass focus, mids focus) — zoom/pan first
- [ ] Export spectrogram as image — file I/O complexity

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| Audio capture + device selection | HIGH | MEDIUM | P1 |
| FFT analysis | HIGH | MEDIUM | P1 |
| Piano key mapping | HIGH | LOW | P1 |
| Bar view | HIGH | MEDIUM | P1 |
| Scrolling view | HIGH | HIGH | P1 |
| M8 auto-detect | MEDIUM | LOW | P1 |
| Pixel aesthetic | MEDIUM | MEDIUM | P1 |
| dB scaling | MEDIUM | LOW | P1 |
| Peak hold | MEDIUM | LOW | P2 |
| Adjustable FFT size | LOW | LOW | P2 |
| Freeze/snapshot | MEDIUM | MEDIUM | P3 |

**Priority key:**
- P1: Must have for launch
- P2: Should have, add when possible
- P3: Nice to have, future consideration

## Competitor Feature Analysis

| Feature | SPAN (iZotope) | Voxengo SPAN | Spek | Our Approach |
|---------|-----------------|--------------|------|--------------|
| Frequency display | Hz axis (linear/log) | Hz axis with note overlay | Hz spectrogram | Piano key axis as primary |
| Real-time bars | Yes | Yes | No (offline) | Yes, per piano key |
| Scrolling spectrogram | No | No | Yes (full file) | Yes, real-time scrolling |
| Aesthetic | Professional/dark | Professional | Minimal | M8-inspired pixel art |
| Standalone | Plugin only | Plugin only | Standalone | Standalone |

## Sources

- Spectrum analyser feature analysis from iZotope, Voxengo, Spek
- Musician workflow patterns for FM synthesis sound design
- Dirtywave M8 user community feature expectations

---
*Feature research for: Audio spectrum analyser for musicians*
*Researched: 2026-02-18*
