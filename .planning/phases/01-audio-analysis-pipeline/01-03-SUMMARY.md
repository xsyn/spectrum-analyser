---
phase: 01-audio-analysis-pipeline
plan: 03
subsystem: analysis
tags: [fft, commons-math3, clojure, dsp, windowing, hann, tdd]

requires:
  - phase: 01-01
    provides: project bootstrap with deps.edn including commons-math3 dependency

provides:
  - Hann-windowed FFT pipeline (hann-window, apply-window, compute-fft, magnitudes->db)
  - Test suite verifying 440Hz peak accuracy, windowing, and dB clamping
  - :test alias in deps.edn for running clojure.test tests

affects:
  - 01-04 (frequency-to-piano-key mapping uses compute-fft + magnitudes->db output)
  - 01-05 (audio pipeline wires this FFT module to live audio input)

tech-stack:
  added:
    - test/ directory with clojure.test tests
    - :test alias in deps.edn (extra-paths ["test"])
  patterns:
    - Pure Java primitive arrays (double[], float[]) on hot path — no Clojure persistent vectors
    - aget/aset for array access (not nth/assoc)
    - Explicit double casts in dotimes loops to prevent reflection
    - Complex[] type hint for commons-math3 FFT result array

key-files:
  created:
    - src/spectrum/analysis/fft.clj
    - test/spectrum/analysis/fft_test.clj
  modified:
    - deps.edn (added :test alias with extra-paths)

key-decisions:
  - "JAVA_HOME must be set to /opt/homebrew/opt/openjdk@21 — not on PATH by default on macOS"
  - "Test runner uses -M -e (require ...) pattern, not -m clojure.test (no main fn)"
  - "Type hint ^Complex + explicit double casts eliminate all reflection warnings"
  - "db-floor clamped to -120.0 (not -96 or -200) — sufficient floor for piano key mapping"

patterns-established:
  - "Array arithmetic: always cast results to (double ...) before aset to avoid reflection"
  - "Import Commons Math Complex type explicitly for ^Complex hints on FFT result arrays"
  - "TDD: write tests against non-existent namespace, confirm FileNotFoundException, then implement"

requirements-completed: [ANAL-01, ANAL-02]

duration: 79min
completed: 2026-02-18
---

# Phase 01 Plan 03: Hann-Windowed FFT Pipeline Summary

**TDD-verified Hann-windowed FFT and dB conversion using commons-math3, with zero reflection warnings and 440Hz peak accuracy within ±1 bin**

## Performance

- **Duration:** 79 min
- **Started:** 2026-02-18T22:12:41Z
- **Completed:** 2026-02-18T23:32:36Z
- **Tasks:** 2 (RED + GREEN/REFACTOR)
- **Files modified:** 3

## Accomplishments

- Pure function FFT pipeline: hann-window, apply-window, compute-fft, magnitudes->db — all operating on Java primitive arrays with no reflection warnings
- 440Hz sine wave peaks at bin 41 (expected ~40.8, tolerance ±1) at 44100Hz/4096-sample window
- dB conversion clamps silence to -120.0 dB (not -Infinity), preventing downstream NaN/Infinity in piano key mapping
- TDD cycle confirmed: RED (FileNotFoundException on missing namespace) → GREEN (9/9 assertions pass) → REFACTOR (type hints added, still green)

## Task Commits

Each task was committed atomically:

1. **Task 1: RED - Write failing FFT pipeline tests** - `ac133c8` (test)
2. **Task 2: GREEN + REFACTOR - Implement FFT pipeline** - `b3fba4b` (feat)

_Note: The GREEN and REFACTOR cycles were combined — type hints were added during implementation review before committing._

## Files Created/Modified

- `/Users/xsyn/Code/spectrum-analyser/src/spectrum/analysis/fft.clj` — Hann window, FFT, dB conversion pure functions using commons-math3
- `/Users/xsyn/Code/spectrum-analyser/test/spectrum/analysis/fft_test.clj` — 3 deftest groups, 9 assertions covering window, peak accuracy, dB floor
- `/Users/xsyn/Code/spectrum-analyser/deps.edn` — Added `:test` alias with `extra-paths ["test"]` and `-e (require ...)` main-opts

## Decisions Made

- **JAVA_HOME not on PATH:** macOS ships a stub `java` binary that errors unless JDK is installed. `openjdk@21` is at `/opt/homebrew/opt/openjdk@21` but not symlinked. All `clj` invocations require `JAVA_HOME=/opt/homebrew/opt/openjdk@21` prefix.
- **Test alias pattern:** The plan suggested `-m clojure.test spectrum.analysis.fft-test` which fails (clojure.test has no main). Used `-e "(require 'spectrum.analysis.fft-test)"` instead, which loads the namespace and triggers the `(run-tests)` call at the bottom of the test file.
- **Reflection elimination:** Added `^Complex` type hint on the FFT result array element and explicit `(double ...)` casts in dotimes loops. This matches the plan's intent for hot-path performance.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed test runner alias — `-m clojure.test` has no main function**
- **Found during:** Task 1 (RED phase test run)
- **Issue:** Plan specified `:main-opts ["-m" "clojure.test" "spectrum.analysis.fft-test"]` but `clojure.test` has no `-main` function — this causes NullPointerException
- **Fix:** Changed alias to `:main-opts ["-e" "(require 'spectrum.analysis.fft-test)"]` which loads the test namespace (triggering `(run-tests)` in it)
- **Files modified:** deps.edn
- **Verification:** `clj -M:test` runs and reports "Ran 3 tests, 0 failures, 0 errors"
- **Committed in:** ac133c8 (Task 1 commit)

**2. [Rule 2 - Missing Critical] Added reflection-elimination type hints**
- **Found during:** Task 2 verification (reflection check)
- **Issue:** Plan verification step 3 specifies no reflection warnings. Initial implementation had 3 warnings: `getReal`/`getImaginary` on Object, and `aset` on boxed double
- **Fix:** Added `^"[Lorg.apache.commons.math3.complex.Complex;"` type hint on complex-result, `^Complex` hint on individual elements, and explicit `(double ...)` casts in all aset calls
- **Files modified:** src/spectrum/analysis/fft.clj
- **Verification:** `(binding [*warn-on-reflection* true] (require 'spectrum.analysis.fft))` produces no output
- **Committed in:** b3fba4b (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (1 bug, 1 missing critical)
**Impact on plan:** Both fixes essential for correctness and the plan's own verification criteria. No scope creep.

## Issues Encountered

- JAVA_HOME not set in shell environment — `clj` script requires explicit `JAVA_HOME=/opt/homebrew/opt/openjdk@21` prefix on every `clojure`/`clj` invocation. Not a bug in this code — environment setup gap. Future plans will need same prefix.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- FFT pipeline is tested and correct — ready to wire into frequency-to-piano-key mapping (01-04)
- All functions return Java primitive arrays (`double[]`) matching the expected interface for the analysis chain
- `fft-size` (4096) and `db-floor` (-120.0) are canonical constants importable by downstream namespaces
- Concern: JAVA_HOME must be set for any `clj` command — this is an environment concern for 01-04 and 01-05

---
*Phase: 01-audio-analysis-pipeline*
*Completed: 2026-02-18*
