# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-02-18)

**Core value:** Real-time visualization of FM synthesis frequencies mapped to piano keys, so the user can see exactly where their sounds sit on a keyboard.
**Current focus:** Phase 1 — Audio + Analysis Pipeline

## Current Position

Phase: 1 of 3 (Audio + Analysis Pipeline)
Plan: 1 of 5 in current phase
Status: In progress
Last activity: 2026-02-18 — Completed 01-01: project bootstrap and audio device enumeration

Progress: [█░░░░░░░░░] 7%

## Performance Metrics

**Velocity:**
- Total plans completed: 1
- Average duration: 3 min
- Total execution time: 0.05 hours

**By Phase:**

| Phase | Plans | Total | Avg/Plan |
|-------|-------|-------|----------|
| 01-audio-analysis-pipeline | 1 | 3 min | 3 min |

**Recent Trend:**
- Last 5 plans: 3 min
- Trend: Baseline (1 plan)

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

### Pending Todos

None yet.

### Blockers/Concerns

- M8 actual USB device name string on macOS unknown — test with real hardware in Phase 1 (still open)
- cljfx version compatibility with JDK 21: RESOLVED — cljfx 1.9.1 downloads and runs cleanly with OpenJDK 21
- Canvas pixel rendering performance may need benchmarking in Phase 2

## Session Continuity

Last session: 2026-02-18
Stopped at: Completed 01-01-PLAN.md (project bootstrap + audio device enumeration)
Resume file: None
