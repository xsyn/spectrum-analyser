---
phase: 01-audio-analysis-pipeline
plan: 04
subsystem: analysis
tags: [piano-keys, frequency-mapping, fft, clojure, tdd, dsp, logarithmic]

# Dependency graph
requires:
  - phase: 01-03
    provides: fft/fft-size constant and db-floor used by mapping precomputation

provides:
  - Logarithmic frequency-to-piano-key mapping (key-frequencies, key-boundaries, freq->key-index)
  - fft-bins->key-amplitudes: float[88] amplitude array per piano key from FFT magnitudes
  - Precomputed bin->key lookup table at 44100 Hz for hot-path performance
  - Test suite verifying correct A0/A4/C8 frequencies, boundary ordering, and bin 41->key 48 mapping

affects:
  - 01-05 (audio pipeline wires fft-bins->key-amplitudes into the live analysis loop)
  - Phase 2 UI (reads float[88] atom to render piano key visualization)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - Precomputed int[] lookup table for bin->key mapping (not computed on every call)
    - Binary search on double[] boundary array for freq->key-index
    - float[] output (not double[]) for memory efficiency when stored in atom

key-files:
  created:
    - src/spectrum/analysis/mapping.clj
    - test/spectrum/analysis/mapping_test.clj
  modified:
    - deps.edn (updated :test alias to include mapping-test via run-all-tests)

key-decisions:
  - "Piano key formula: f(n) = 440 * 2^((n-48)/12) where n is 0-indexed (key 0 = A0)"
  - "Key boundaries use geometric mean (sqrt of adjacent frequencies) for equal log-scale spacing"
  - "Precomputed bin->key lookup table at 44100 Hz — avoids per-call recomputation on hot path"
  - "Output is float[88] not double[88] — halves memory per atom update, sufficient precision for dB display"
  - "db-floor fill (-120.0) for keys with no FFT bins avoids -Infinity in downstream rendering"

patterns-established:
  - "Precomputed lookup tables: build once at ns load time, reuse on every call"
  - "Binary search on sorted double[] boundaries (not linear scan)"
  - "float[] return type for memory-bound outputs stored in atoms"

requirements-completed: [ANAL-03]

# Metrics
duration: 2min
completed: 2026-02-19
---

# Phase 01 Plan 04: Piano Key Frequency Mapping Summary

**TDD-verified logarithmic frequency-to-piano-key mapping converting FFT magnitude bins to float[88] using geometric-mean boundaries and a precomputed bin-to-key lookup table**

## Performance

- **Duration:** 2 min
- **Started:** 2026-02-18T23:35:32Z
- **Completed:** 2026-02-18T23:36:59Z
- **Tasks:** 2 (RED + GREEN/REFACTOR)
- **Files modified:** 3

## Accomplishments

- `key-frequencies` double[88]: correct piano frequencies from A0 (27.5 Hz) to C8 (~4186 Hz) using standard formula f(n) = 440 * 2^((n-48)/12)
- `key-boundaries` double[89]: strictly ascending geometric-mean boundaries, enabling clean binary search for frequency-to-key lookup
- `freq->key-index`: binary search returning 0-87 or -1 for out-of-range, correct for A0, A4, C8, and boundary conditions
- `fft-bins->key-amplitudes`: float[88] with precomputed int[] bin-to-key map — bin 41 at 44100/4096 Hz correctly resolves to key 48 (A4), all keys initialized to db-floor

## Task Commits

Each task was committed atomically:

1. **Task 1: RED - Write failing piano key mapping tests** - `cb77c75` (test)
2. **Task 2: GREEN + REFACTOR - Implement piano key mapping** - `1e1f933` (feat)

_Note: TDD tasks committed as two commits (test → feat). No separate refactor commit needed — type hints and casts applied during initial implementation._

## Files Created/Modified

- `/Users/xsyn/Code/spectrum-analyser/src/spectrum/analysis/mapping.clj` — Piano key mapping: key-frequencies, key-boundaries, freq->key-index, fft-bins->key-amplitudes
- `/Users/xsyn/Code/spectrum-analyser/test/spectrum/analysis/mapping_test.clj` — 4 deftest groups, 17 assertions covering frequencies, boundaries, index lookup, and amplitude mapping
- `/Users/xsyn/Code/spectrum-analyser/deps.edn` — Updated :test alias to require mapping-test and run all tests via run-all-tests

## Decisions Made

- **Piano key formula:** Used standard equal-temperament formula f(n) = 440 * 2^((n-48)/12) with 0-indexed keys (key 0 = A0, key 48 = A4, key 87 = C8)
- **Geometric-mean boundaries:** boundaries[k] = sqrt(freq[k-1] * freq[k]) — gives equal logarithmic spacing, which is the correct boundary for musical pitch perception
- **Precomputed lookup table:** bin->key mapping computed once at namespace load (not on every fft-bins->key-amplitudes call) — critical for the hot path at 93 callbacks/sec
- **float[] output:** float[88] instead of double[88] halves memory per atom update; dB precision at float resolution is ample for visual display
- **db-floor initialization:** All 88 output floats initialized to fft/db-floor (-120.0) so keys with no FFT bin coverage never produce -Infinity downstream

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None. JAVA_HOME=/opt/homebrew/opt/openjdk@21 required (known from prior plan). Both RED and GREEN phases completed on first attempt with all 26 assertions passing.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `fft-bins->key-amplitudes` is the final piece of the analysis chain — ready to wire into the live audio loop (01-05)
- The function signature `(fft-bins->key-amplitudes db-magnitudes sample-rate)` matches the interface expected by the audio pipeline
- float[88] output type matches what the Phase 2 UI atom will hold for rendering

---
*Phase: 01-audio-analysis-pipeline*
*Completed: 2026-02-19*
