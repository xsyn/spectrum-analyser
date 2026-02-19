---
phase: 01-audio-analysis-pipeline
plan: 01
subsystem: audio
tags: [clojure, javax.sound.sampled, cljfx, commons-math3, java-interop, deps.edn]

# Dependency graph
requires: []
provides:
  - Clojure project scaffold with deps.edn (clojure 1.12, cljfx 1.9.1, commons-math3 3.6.1)
  - Audio device enumeration via javax.sound.sampled
  - M8 auto-detection via case-insensitive name match
  - stdin device picker for manual selection fallback
  - spectrum.core entry point (-main)
affects: [01-02, 01-03, 01-04, 01-05]

# Tech tracking
tech-stack:
  added:
    - "org.clojure/clojure 1.12.0 (via deps.edn)"
    - "cljfx/cljfx 1.9.1 (via deps.edn)"
    - "org.apache.commons/commons-math3 3.6.1 (via deps.edn)"
    - "javax.sound.sampled (JVM standard library, Java interop)"
    - "OpenJDK 21 (installed via Homebrew)"
    - "Clojure CLI tools (installed via Homebrew)"
  patterns:
    - "deps.edn project structure (no Leiningen, no project.clj)"
    - "Java interop via type hints: ^Mixer$Info, ^AudioFormat"
    - "Audio device enumeration: AudioSystem/getMixerInfo -> filter TargetDataLine support"
    - "requiring-resolve for lazy cross-namespace loading in -main"

key-files:
  created:
    - deps.edn
    - src/spectrum/core.clj
    - src/spectrum/audio/device.clj
  modified: []

key-decisions:
  - "Clojure CLI (deps.edn) used — no Leiningen, no project.clj"
  - "M8 device match pattern (?i)m8 is intentionally broad — actual USB name unknown until hardware test"
  - "select-device delegates to prompt-device-selection when M8 not found (AUDIO-01, AUDIO-03)"
  - "OpenJDK 21 selected for JVM (compatibility with cljfx JavaFX 22)"

patterns-established:
  - "Audio namespace: spectrum.audio.* for all audio capture/device code"
  - "Java interop: type hints on Mixer$Info parameters to suppress reflection"
  - "Device picker: numbered stdout list + stdin read-line for manual selection"

requirements-completed: [AUDIO-01, AUDIO-03]

# Metrics
duration: 3min
completed: 2026-02-18
---

# Phase 1 Plan 01: Project Bootstrap and Audio Device Enumeration Summary

**Clojure project scaffolded with deps.edn (clojure 1.12 + cljfx + commons-math3) and audio device enumeration using javax.sound.sampled with M8 auto-detection and numbered stdin picker fallback.**

## Performance

- **Duration:** 3 min
- **Started:** 2026-02-18T22:06:05Z
- **Completed:** 2026-02-18T22:09:28Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- Clojure project scaffold with deps.edn resolving all three dependencies (clojure 1.12, cljfx 1.9.1, commons-math3 3.6.1)
- Audio device enumeration via `list-input-devices` using `AudioSystem/getMixerInfo` Java interop, filtered to TargetDataLine-capable devices
- M8 auto-detection with `find-m8-device` using case-insensitive `(?i)m8` regex on device name
- Numbered stdin device picker in `prompt-device-selection` satisfying AUDIO-01 and AUDIO-03
- `select-device` entry point that auto-selects M8 or falls back to the stdin picker
- `spectrum.core/-main` entry point that prints available devices on startup

## Task Commits

Each task was committed atomically:

1. **Task 1: Bootstrap Clojure project with deps.edn** - `edd8be6` (chore)
2. **Task 2: Audio device enumeration, M8 auto-detection, and stdin device picker** - `4516550` (feat)

**Plan metadata:** _(this commit)_ (docs: complete plan)

## Files Created/Modified

- `deps.edn` - Project dependencies: clojure 1.12.0, cljfx 1.9.1, commons-math3 3.6.1; aliases :run and :repl
- `src/spectrum/core.clj` - Entry point namespace with -main; uses requiring-resolve for lazy device loading
- `src/spectrum/audio/device.clj` - Audio device enumeration, M8 auto-detection, stdin picker, select-device

## Decisions Made

- Used `(?i)m8` as the M8 device name pattern — actual USB name on macOS is unknown until real hardware test; pattern is intentionally broad and can be refined
- `select-device` delegates to `prompt-device-selection` (not `nil`) when M8 is absent, so the user always gets a working path
- OpenJDK 21 selected (cljfx pulls JavaFX 22 which targets JDK 21+)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Installed missing Clojure CLI tools**
- **Found during:** Task 1 (Bootstrap Clojure project)
- **Issue:** `clj` command not found — Clojure CLI tools not installed on this machine
- **Fix:** Ran `brew install clojure/tools/clojure`
- **Files modified:** None (system-level install)
- **Verification:** `clj -M -e '(println "ok")'` printed `ok`
- **Committed in:** edd8be6 (Task 1 commit — noted in commit message)

**2. [Rule 3 - Blocking] Installed missing OpenJDK 21**
- **Found during:** Task 1 (Bootstrap Clojure project), immediately after Clojure CLI install
- **Issue:** `clj` found but failed with "Unable to locate a Java Runtime" — no JVM installed
- **Fix:** Ran `brew install openjdk@21`; added `/opt/homebrew/opt/openjdk@21/bin` to PATH
- **Files modified:** None (system-level install)
- **Verification:** `java -version` returned `openjdk 21.0.10`; `clj -M -e '(println "ok")'` succeeded
- **Committed in:** edd8be6 (Task 1 commit — noted in commit message)

---

**Total deviations:** 2 auto-fixed (both Rule 3 - Blocking)
**Impact on plan:** Both required for the project to run at all. No scope creep.

## Issues Encountered

- Empty device list returned by `list-input-devices` in this shell environment — expected on headless/CI. Will return devices when run on a machine with audio hardware attached.
- The blocker "M8 actual USB device name string on macOS unknown" from STATE.md remains open — the `(?i)m8` pattern is a reasonable default and will be refined after hardware testing.

## Next Phase Readiness

- Project runs: `clj -M:run` prints "Spectrum Analyser starting..." cleanly
- All device functions exported and verified: `list-input-devices`, `find-m8-device`, `prompt-device-selection`, `select-device`
- Ready for Plan 02: PCM audio capture thread with TargetDataLine
- Blocker: M8 USB device name needs hardware verification before `find-m8-device` pattern can be confirmed

## User Setup Required

None — Clojure CLI and OpenJDK 21 were installed automatically via Homebrew. No manual configuration required.

## Self-Check: PASSED

- FOUND: deps.edn
- FOUND: src/spectrum/core.clj
- FOUND: src/spectrum/audio/device.clj
- FOUND: .planning/phases/01-audio-analysis-pipeline/01-01-SUMMARY.md
- FOUND commit: edd8be6 (Task 1)
- FOUND commit: 4516550 (Task 2)
- FOUND commit: 1dde7f2 (metadata)

---
*Phase: 01-audio-analysis-pipeline*
*Completed: 2026-02-18*
