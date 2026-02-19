# Roadmap: Spectrum Analyser

## Overview

Three phases from raw audio to a shippable desktop tool. Phase 1 establishes the data pipeline — audio in, frequencies out, mapped to piano keys. Phase 2 turns that data into the two visual displays with M8 aesthetic. Phase 3 wraps it into a proper desktop application with responsive threading and lifecycle.

## Phases

**Phase Numbering:**
- Integer phases (1, 2, 3): Planned milestone work
- Decimal phases (2.1, 2.2): Urgent insertions (marked with INSERTED)

Decimal phases appear between their surrounding integers in numeric order.

- [x] **Phase 1: Audio + Analysis Pipeline** - Capture USB audio from M8 and produce a float[88] frequency array per piano key
- [ ] **Phase 2: Visualization** - Render both bar view and scrolling spectrogram with M8 pixel aesthetic
- [ ] **Phase 3: Application** - Ship a responsive desktop window with proper lifecycle and threaded audio

## Phase Details

### Phase 1: Audio + Analysis Pipeline
**Goal**: Real audio data flows from the M8 into a verified per-piano-key frequency array
**Depends on**: Nothing (first phase)
**Requirements**: AUDIO-01, AUDIO-02, AUDIO-03, ANAL-01, ANAL-02, ANAL-03
**Success Criteria** (what must be TRUE):
  1. User can see a list of available audio input devices and select one
  2. App captures a live PCM audio stream from the selected device without dropouts
  3. App automatically selects the M8 if found in the device list, prompting manually otherwise
  4. FFT output for a known test tone lands in the correct piano key band (verifiable via REPL)
  5. Amplitude values are expressed in dB and change visibly when audio input level changes
**Plans**: 5 plans

Plans:
- [x] 01-01-PLAN.md — Project scaffold (deps.edn, core namespace) + audio device enumeration with M8 auto-detection
- [x] 01-02-PLAN.md — PCM audio capture thread with TargetDataLine (producer side of pipeline)
- [x] 01-03-PLAN.md — TDD: Hann-windowed FFT and dB conversion functions (commons-math3)
- [x] 01-04-PLAN.md — TDD: Logarithmic frequency-to-piano-key mapping (float[88] output)
- [x] 01-05-PLAN.md — State atom + pipeline wiring + REPL verification checkpoint

### Phase 2: Visualization
**Goal**: Both visual displays render correctly with M8 aesthetic, driven by live analysis data
**Depends on**: Phase 1
**Requirements**: VIS-01, VIS-02, VIS-03, VIS-04, VIS-05
**Success Criteria** (what must be TRUE):
  1. User sees 88 vertical bars that animate in real-time as audio plays, one per piano key
  2. User sees a scrolling spectrogram with piano keys on the Y-axis and time scrolling on the X-axis
  3. Both displays are visible simultaneously on screen
  4. Display uses dark background and pixel-style rendering consistent with M8 aesthetic
  5. C notes and A4 are labeled on the key axis so orientation is instant
**Plans**: 2 plans

Plans:
- [ ] 02-01-PLAN.md — M8 color palette + cljfx window scaffold with dual canvases
- [ ] 02-02-PLAN.md — Renderer (bar chart + spectrogram + AnimationTimer) + core wiring + visual verification

### Phase 3: Application
**Goal**: The analyser runs as a proper desktop application that can be started, used, and stopped
**Depends on**: Phase 2
**Requirements**: APP-01, APP-02
**Success Criteria** (what must be TRUE):
  1. App opens as a desktop window and closes cleanly without hanging processes
  2. UI remains interactive (scrollable, responsive) while audio capture is running
  3. Audio thread and GUI thread are separated — a GUI lag does not cause audio glitches
**Plans**: TBD

## Progress

**Execution Order:**
Phases execute in numeric order: 1 → 2 → 3

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 1. Audio + Analysis Pipeline | 5/5 | Complete    | 2026-02-19 |
| 2. Visualization | 0/2 | Not started | - |
| 3. Application | 0/TBD | Not started | - |
