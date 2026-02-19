---
phase: 01-audio-analysis-pipeline
plan: 05
subsystem: audio
tags: [clojure, audio, fft, piano-keys, pipeline, state-atom, repl-verification]

# Dependency graph
requires:
  - phase: 01-02
    provides: capture/start-capture! and capture/stop-capture! for the pipeline wiring
  - phase: 01-04
    provides: fft-bins->key-amplitudes, fft/fft-size, fft/db-floor, and Hann window functions

provides:
  - spectrum.state namespace with spectrum-state atom (float[88]) updated at ~93 Hz from live audio
  - start! — auto-selects M8 device or fallback, begins audio capture with analysis callback
  - stop! — terminates capture thread and resets atom to silence
  - REPL-verified end-to-end pipeline: audio capture -> Hann window -> FFT -> dB -> key mapping -> atom
  - core/-main entry point listing available devices with REPL usage instructions

affects:
  - Phase 2 UI (reads spectrum-state atom at 30fps to render piano key visualization)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - Producer-consumer via shared atom: audio thread resets atom at ~93 Hz, GUI reads at 30fps
    - Pre-allocated Hann window (def ^:private) — computed once at ns load, reused every callback
    - Undersized-buffer guard (alength check) — skips first partial buffer without crashing

key-files:
  created:
    - src/spectrum/state.clj
  modified:
    - src/spectrum/core.clj

key-decisions:
  - "spectrum-state is a plain Clojure atom (not a ref or agent) — reset! is lock-free, safe for single-writer/single-reader"
  - "Hann window pre-allocated as private def at ns load — avoids repeated allocation on the 93 Hz hot path"
  - "Undersized first-buffer guard: (when (= (alength samples) fft/fft-size)) — silently skips without error"
  - "start! throws ex-info on no devices found rather than returning nil — forces explicit error handling at call site"
  - "core/-main does not auto-start capture — prints REPL instructions and stays alive for interactive use"

patterns-established:
  - "State via atom: single writer (audio thread), multiple readers (GUI) — no locks required"
  - "Pre-allocate expensive objects at ns load time, not inside hot-path callbacks"
  - "Partial-buffer guard pattern for audio callbacks to avoid index out-of-bounds on startup"

requirements-completed: [AUDIO-01, AUDIO-02, AUDIO-03, ANAL-01, ANAL-02, ANAL-03]

# Metrics
duration: ~10min
completed: 2026-02-19
---

# Phase 01 Plan 05: State Atom and Pipeline Wiring Summary

**End-to-end audio analysis pipeline wired into a shared Clojure atom: live PCM audio -> Hann window -> FFT -> dB -> float[88] piano-key amplitudes at ~93 Hz, REPL-verified with real audio hardware**

## Performance

- **Duration:** ~10 min
- **Started:** 2026-02-19
- **Completed:** 2026-02-19
- **Tasks:** 2 (Task 1: implementation; Task 2: checkpoint — REPL verification)
- **Files modified:** 2

## Accomplishments

- `spectrum.state` namespace connects all Phase 1 subsystems (capture, FFT, mapping) into a single producer-consumer loop
- `spectrum-state` atom holds float[88] initialized to db-floor (-120.0), reset on every ~93 Hz audio callback
- `start!` auto-selects M8 device via device/select-device (M8 pattern matching) or prompts fallback, throws on no devices
- `stop!` cleanly terminates the audio capture thread and resets atom to silence — no hanging threads
- End-to-end REPL verification approved: 440 Hz test tone produces peak at key index 48 (A4), values change >10 dB from silence to audio input

## Task Commits

Each task was committed atomically:

1. **Task 1: State atom and pipeline wiring** - `60e8fdb` (feat)
2. **Task 2: Checkpoint — REPL verification** - user-approved (no code commit, verification only)

**Plan metadata:** (docs commit — this SUMMARY, STATE, ROADMAP)

## Files Created/Modified

- `/Users/xsyn/Code/spectrum-analyser/src/spectrum/state.clj` — Pipeline wiring: spectrum-state atom, pre-allocated Hann window, process-audio! callback, start!, stop!
- `/Users/xsyn/Code/spectrum-analyser/src/spectrum/core.clj` — Entry point: lists devices, prints REPL usage instructions, does not auto-start capture

## Decisions Made

- **Atom over ref/agent:** `reset!` on atom is lock-free and safe for single-writer (audio thread) / single-reader (GUI) — no coordination overhead needed
- **Pre-allocated Hann window:** Defined as `^:private def` at namespace load time — avoids repeated `(fft/hann-window fft/fft-size)` allocation on the 93 Hz hot path
- **Undersized-buffer guard:** `(when (= (alength samples) fft/fft-size))` silently skips the first partial audio buffer on capture start — prevents index-out-of-bounds crashes at startup
- **start! throws on no devices:** Returns device name on success, throws `ex-info` on nil device — forces explicit error handling at call site rather than silent nil propagation
- **core/-main as REPL launcher:** Does not auto-start audio capture; lists devices and prints instructions so users can interactively control the pipeline from the REPL

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None. Implementation matched plan specification exactly. REPL verification with real audio hardware confirmed: pipeline starts, float[88] values transition from db-floor (-120.0) in silence to elevated dB with audio input, 440 Hz tone peaks at key 48 (A4), and stop! terminates cleanly.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 1 complete: `spectrum-state` atom is the live data source for Phase 2 visualization
- Phase 2 UI can `(deref spectrum.state/spectrum-state)` to get current float[88] at any time, safely from any thread
- M8 device name still unknown (hardware test pending per STATE.md blocker) — auto-detection pattern `(?i)m8` will match when M8 is connected
- No blockers for Phase 2 start: the atom contract (float[88], 0=A0, 48=A4, 87=C8, dB scale, -120.0 floor) is verified and stable

---
*Phase: 01-audio-analysis-pipeline*
*Completed: 2026-02-19*

## Self-Check: PASSED

- FOUND: `.planning/phases/01-audio-analysis-pipeline/01-05-SUMMARY.md`
- FOUND: `src/spectrum/state.clj`
- FOUND: `src/spectrum/core.clj`
- FOUND: commit `60e8fdb` (feat(01-05): State atom and pipeline wiring)
