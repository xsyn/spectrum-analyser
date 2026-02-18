---
phase: 01-audio-analysis-pipeline
plan: 02
subsystem: audio
tags: [clojure, javax.sound.sampled, java-interop, TargetDataLine, pcm, audio-capture, threading]

# Dependency graph
requires:
  - phase: 01-01
    provides: spectrum.audio.device/select-device and device map with :info Mixer$Info
provides:
  - Real-time PCM audio capture from TargetDataLine on a dedicated high-priority thread
  - start-capture! — opens TargetDataLine, starts capture thread, returns Thread
  - stop-capture! — sets :running? false, stops and closes TargetDataLine
  - capture-state atom tracking :running?, :device-name, :line
  - bytes->floats — big-endian 16-bit PCM to float[-1.0, 1.0] conversion
affects: [01-03, 01-04, 01-05]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Raw Thread (not future/core.async) for explicit priority control on audio hot path"
    - "Java primitive arrays (byte-array, float-array) throughout capture loop — no persistent collections"
    - "Daemon thread named spectrum-audio-capture at MAX_PRIORITY-1"
    - "capture-state atom for REPL-observable running state"
    - "bytes->floats: big-endian signed 16-bit PCM to float using aget/aset loop with no intermediate arrays"

key-files:
  created:
    - src/spectrum/audio/capture.clj
  modified: []

key-decisions:
  - "Raw Thread used (not future or core.async) — explicit setPriority required for low-latency audio"
  - "Buffer size 4096 samples / 8192 bytes matches FFT window — ~93 callbacks/sec at 44100 Hz"
  - "big-endian audio format (AudioFormat. sample-rate 16 1 true true) — most compatible with Java audio"
  - "Capture thread is daemon — JVM can exit cleanly without explicit stop-capture! call"

patterns-established:
  - "Audio capture: byte-array buffer, .read TargetDataLine, bytes->floats, callback — pure Java interop hot path"
  - "State machine: capture-state atom checked by loop on each iteration for clean cooperative shutdown"

requirements-completed: [AUDIO-02]

# Metrics
duration: 1min
completed: 2026-02-18
---

# Phase 1 Plan 02: PCM Audio Capture Thread Summary

**Real-time PCM capture from javax.sound.sampled TargetDataLine on a dedicated daemon thread at MAX_PRIORITY-1, converting big-endian 16-bit PCM to float[-1.0, 1.0] buffers of 4096 samples (~93/sec) via inline byte arithmetic with no reflection warnings.**

## Performance

- **Duration:** 1 min
- **Started:** 2026-02-18T22:12:36Z
- **Completed:** 2026-02-18T22:13:35Z
- **Tasks:** 1
- **Files modified:** 1

## Accomplishments

- `src/spectrum/audio/capture.clj` with `start-capture!`, `stop-capture!`, and `capture-state` atom
- Capture runs on a raw Thread named "spectrum-audio-capture" at `Thread/MAX_PRIORITY - 1`, marked as daemon — no blocking of calling thread
- `bytes->floats` converts big-endian signed 16-bit PCM to float[-1.0, 1.0] using primitive `aget`/`aset` loop — no reflection, no intermediate allocations on the hot path (one float-array per buffer is intentional)
- `capture-state` atom provides REPL-observable running status: `:running?`, `:device-name`, `:line`
- Compiles cleanly with `*warn-on-reflection* true` — zero reflection warnings

## Task Commits

Each task was committed atomically:

1. **Task 1: PCM audio capture thread with TargetDataLine** - `cc8bfdb` (feat)

**Plan metadata:** _(this commit)_ (docs: complete plan)

## Files Created/Modified

- `src/spectrum/audio/capture.clj` - PCM audio capture namespace: start-capture!, stop-capture!, capture-state, bytes->floats, capture-loop

## Decisions Made

- Used raw `Thread` (not `future` or `core.async`) — explicit `.setPriority` requires a raw Thread; `future` gives no priority control and `core.async` adds unnecessary abstraction for a single hot-path thread
- Buffer: 4096 samples × 2 bytes = 8192-byte buffer — matches the FFT window size planned in 01-03, yields ~93 callbacks/sec at 44100 Hz
- Audio format: big-endian signed (`AudioFormat. 44100.0 16 1 true true`) — most compatible with Java audio subsystem
- Daemon thread: JVM can exit without an explicit `stop-capture!` call, preventing hanging threads in dev

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## Next Phase Readiness

- `start-capture!` and `stop-capture!` are ready for downstream FFT integration (Plan 03)
- float[] buffers of 4096 samples delivered to callback at ~93/sec — matches FFT window requirements
- REPL-testable: `(require 'spectrum.audio.capture)` compiles on any machine regardless of audio hardware

## User Setup Required

None — no external service configuration required.

## Self-Check: PASSED

- FOUND: src/spectrum/audio/capture.clj
- FOUND: .planning/phases/01-audio-analysis-pipeline/01-02-SUMMARY.md
- FOUND commit: cc8bfdb (Task 1)

---
*Phase: 01-audio-analysis-pipeline*
*Completed: 2026-02-18*
