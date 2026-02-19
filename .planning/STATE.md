# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-02-18)

**Core value:** Real-time visualization of FM synthesis frequencies mapped to piano keys, so the user can see exactly where their sounds sit on a keyboard.
**Current focus:** Phase 2 — Visualization

## Current Position

Phase: 2 of 3 (Visualization)
Plan: 1 of 2 in current phase
Status: In progress
Last activity: 2026-02-19 — Completed 02-01: M8 color palette and cljfx window scaffold

Progress: [████████░░] 67%

## Performance Metrics

**Velocity:**
- Total plans completed: 3
- Average duration: 28 min
- Total execution time: 1.4 hours

**By Phase:**

| Phase | Plans | Total | Avg/Plan |
|-------|-------|-------|----------|
| 01-audio-analysis-pipeline | 5 | 95 min | 19 min |
| 02-visualization | 1 | 6 min | 6 min |

**Recent Trend:**
- Last 5 plans: 3 min, 1 min, 79 min, 2 min, 10 min, 6 min
- Trend: Variable (TDD plan with reflection debugging took longer; palette/window scaffold was fast)

*Updated after each plan completion*

## Accumulated Context

### Decisions

Decisions are logged in PROJECT.md Key Decisions table.
Recent decisions affecting current work:

- Stack: Clojure 1.12 + cljfx + javax.sound.sampled + commons-math3 (confirmed by research)
- Architecture: Producer-consumer — dedicated audio thread publishing float[88] to atom, GUI reads at 30fps
- FFT: 4096+ sample window required for low-frequency piano key resolution
- [01-01] M8 device match pattern (?i)m8 is intentionally broad — actual USB name unknown until hardware test
- [01-01] OpenJDK 21 selected for JVM (cljfx JavaFX 22 targets JDK 21+)
- [01-01] select-device delegates to prompt-device-selection when M8 not found (AUDIO-01, AUDIO-03)
- [01-02] Raw Thread used for audio capture (not future/core.async) — explicit priority control required for low-latency audio
- [01-02] Buffer size 4096 samples/8192 bytes matches FFT window — ~93 callbacks/sec at 44100 Hz
- [01-02] Capture thread is daemon — JVM exits cleanly without explicit stop-capture! call
- [01-03] JAVA_HOME=/opt/homebrew/opt/openjdk@21 must be set explicitly — macOS PATH stub java errors without it
- [01-03] Test runner uses -e (require ...) pattern, not -m clojure.test (no -main fn in clojure.test)
- [01-03] ^Complex type hint + explicit double casts eliminate all FFT reflection warnings
- [01-04] Piano key formula: f(n) = 440 * 2^((n-48)/12), 0-indexed (key 0=A0, key 48=A4, key 87=C8)
- [01-04] Key boundaries use geometric mean of adjacent frequencies for correct log-scale spacing
- [01-04] fft-bins->key-amplitudes precomputes bin->key int[] lookup table at ns load time
- [01-04] Output is float[88] (not double[]) for memory efficiency in the atom
- [01-05] spectrum-state is a plain atom (not ref/agent) — reset! is lock-free, safe for single-writer/single-reader
- [01-05] Hann window pre-allocated as private def at ns load — avoids repeated allocation on 93 Hz hot path
- [01-05] Undersized first-buffer guard: (when (= (alength samples) fft/fft-size)) silently skips partial startup buffers
- [01-05] start! throws ex-info on no devices found rather than returning nil
- [01-05] core/-main does not auto-start capture — prints REPL instructions and stays alive for interactive use
- [02-01] fx/wrap-defaults does not exist in cljfx 1.9.1 — use :opts with fx/keyword->lifecycle + fx/fn->lifecycle dispatch fn
- [02-01] Canvas :draw callback used only to capture ref into atom; all drawing deferred to AnimationTimer in Plan 02-02
- [02-01] Window dimensions fixed at canvas-w=880 / canvas-h=200; resizing is Phase 3+ scope

### Pending Todos

None yet.

### Blockers/Concerns

- M8 actual USB device name string on macOS unknown — still open (REPL verification used non-M8 device; M8 auto-detection pending real hardware)
- cljfx version compatibility with JDK 21: RESOLVED — cljfx 1.9.1 downloads and runs cleanly with OpenJDK 21
- Canvas pixel rendering performance may need benchmarking in Phase 2

## Session Continuity

Last session: 2026-02-19
Stopped at: Completed 02-01-PLAN.md — Phase 2 Plan 1 complete. Ready for Plan 02-02: AnimationTimer renderer.
Resume file: None
