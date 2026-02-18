# Architecture Research

**Domain:** Real-time audio spectrum analyser (Clojure/JVM desktop)
**Researched:** 2026-02-18
**Confidence:** HIGH

## Standard Architecture

### System Overview

```
┌─────────────────────────────────────────────────────────────┐
│                      GUI Layer (JavaFX)                       │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐       │
│  │  Bar View     │  │ Scroll View  │  │  Controls    │       │
│  │  (Canvas)     │  │  (Canvas)    │  │  (Widgets)   │       │
│  └──────┬───────┘  └──────┬───────┘  └──────┬───────┘       │
│         │                 │                  │               │
├─────────┴─────────────────┴──────────────────┴───────────────┤
│                    Rendering Pipeline                          │
│  ┌───────────────────────────────────────────────────┐       │
│  │  AnimationTimer (60fps) → read spectrum atom       │       │
│  │  → map to piano keys → draw to canvases            │       │
│  └───────────────────────────┬───────────────────────┘       │
├──────────────────────────────┼───────────────────────────────┤
│                    Analysis Layer                              │
│  ┌───────────────────────────┴───────────────────────┐       │
│  │  FFT Processor                                     │       │
│  │  audio buffer → window fn → FFT → magnitude →      │       │
│  │  → dB conversion → bin-to-key mapping → atom        │       │
│  └───────────────────────────┬───────────────────────┘       │
├──────────────────────────────┼───────────────────────────────┤
│                    Audio Capture Layer                         │
│  ┌───────────────────────────┴───────────────────────┐       │
│  │  javax.sound.sampled                               │       │
│  │  TargetDataLine → byte[] buffer → float[] samples  │       │
│  └───────────────────────────────────────────────────┘       │
└─────────────────────────────────────────────────────────────┘
```

### Component Responsibilities

| Component | Responsibility | Typical Implementation |
|-----------|----------------|------------------------|
| Audio Capture | Read raw PCM samples from USB audio device | Dedicated thread reading TargetDataLine into ring buffer |
| FFT Processor | Transform time-domain samples to frequency-domain | Windowed FFT (Hann window), magnitude extraction, dB conversion |
| Piano Key Mapper | Map FFT bins to 88 piano keys | Accumulate bin magnitudes within each key's frequency band |
| Bar View Renderer | Draw amplitude bars per piano key | JavaFX Canvas, one rect per key, height = amplitude |
| Scroll View Renderer | Draw scrolling spectrogram | JavaFX Canvas, shift image left each frame, draw new column |
| Device Manager | Enumerate and select audio inputs | javax.sound.sampled AudioSystem.getMixerInfo() |
| App State | Hold current spectrum, config, device selection | Clojure atoms — immutable snapshots for thread safety |

## Recommended Project Structure

```
src/
├── spectrum/
│   ├── core.clj            # Application entry point, window setup
│   ├── audio/
│   │   ├── capture.clj     # Audio device enumeration, TargetDataLine reading
│   │   └── device.clj      # Device detection, M8 auto-detect logic
│   ├── analysis/
│   │   ├── fft.clj         # FFT computation, windowing
│   │   └── mapping.clj     # Frequency bin → piano key mapping
│   ├── ui/
│   │   ├── app.clj         # Main window layout, cljfx component tree
│   │   ├── bar_view.clj    # Real-time bar chart renderer
│   │   ├── scroll_view.clj # Scrolling spectrogram renderer
│   │   └── theme.clj       # M8 pixel aesthetic — colors, fonts, styling
│   └── state.clj           # Application state atoms, subscriptions
```

### Structure Rationale

- **audio/:** Isolated audio concerns — capture is OS-dependent and needs careful resource management
- **analysis/:** Pure computation — FFT and mapping are stateless functions, easy to test
- **ui/:** All rendering code — depends on analysis output but not on audio capture details
- **state.clj:** Single source of truth — atoms that bridge audio thread and GUI thread

## Architectural Patterns

### Pattern 1: Producer-Consumer with Atom

**What:** Audio thread produces FFT results, GUI thread consumes them via a shared atom
**When to use:** Always — this is the core data flow pattern
**Trade-offs:** Atom swap is lock-free and fast. GUI may skip frames if audio is faster (acceptable — latest data is always what matters)

**Example:**
```clojure
;; Shared state
(def spectrum-data (atom {:keys [] :magnitudes []}))

;; Audio thread: produce
(reset! spectrum-data (analyze-buffer audio-buffer))

;; GUI thread: consume (in AnimationTimer)
(let [data @spectrum-data]
  (render-bars canvas data))
```

### Pattern 2: Pipeline Processing

**What:** Audio samples flow through a chain: capture → window → FFT → magnitude → dB → key-mapping
**When to use:** For the analysis pipeline — each stage is a pure function
**Trade-offs:** Clean separation, easy to test each stage. Slight overhead from intermediate allocations (mitigate with Java arrays for hot path)

**Example:**
```clojure
(defn process-buffer [samples sample-rate]
  (->> samples
       (apply-window hann-window)
       (compute-fft)
       (extract-magnitudes)
       (to-decibels)
       (map-to-piano-keys sample-rate)))
```

### Pattern 3: Declarative UI with cljfx

**What:** Describe UI as data, let cljfx diff and update JavaFX scene graph
**When to use:** For controls, layout, device picker — structural UI elements
**Trade-offs:** Clean, functional. But for high-fps canvas rendering, bypass cljfx and use JavaFX Canvas directly in an AnimationTimer

## Data Flow

### Audio-to-Visual Pipeline

```
[USB Audio Device]
    ↓ (PCM bytes, ~44100 Hz)
[Audio Capture Thread]
    ↓ (float[] samples, 2048-4096 per buffer)
[Windowing Function]
    ↓ (windowed float[])
[FFT Computation]
    ↓ (complex[] frequency domain)
[Magnitude Extraction]
    ↓ (float[] magnitudes, one per bin)
[dB Conversion]
    ↓ (float[] dB values)
[Piano Key Mapping]
    ↓ (float[88] — one amplitude per key)
[Atom Update]
    ↓ (immutable snapshot)
[GUI AnimationTimer @ 30-60fps]
    ↓ (read atom)
[Canvas Rendering]
    ↓
[Bar View]  +  [Scroll View]
```

### Piano Key Frequency Mapping (Mathematical Basis)

Each piano key n (where A4 = key 49, middle A = 440 Hz) has frequency:

```
f(n) = 440 × 2^((n - 49) / 12)
```

For 88 keys (A0 = key 1, C8 = key 88):
- A0 = 27.5 Hz
- C4 = 261.6 Hz (middle C)
- A4 = 440 Hz
- C8 = 4186 Hz

Each key spans a frequency band from halfway to the key below to halfway to the key above (on a log scale). FFT bins within that band are summed/averaged.

**FFT bin resolution:** For sample rate 44100 Hz and FFT size N:
- Bin width = 44100 / N
- N=4096 → bin width = ~10.8 Hz (good for upper keys, coarse for lowest keys)
- N=8192 → bin width = ~5.4 Hz (better low-end resolution, more latency)

**Low-frequency challenge:** A0 (27.5 Hz) and A#0 (29.1 Hz) are only 1.6 Hz apart. Need large FFT windows or interpolation for the lowest octaves.

### State Management

```
[App State Atom]
    ├── :spectrum → {:keys [...] :magnitudes [...]}  (updated by audio thread)
    ├── :device → {:name "M8" :line <TargetDataLine>}  (set by user/auto-detect)
    ├── :config → {:fft-size 4096 :view :both}  (set by user controls)
    └── :scroll-history → [ring-buffer of past spectrums]  (appended each frame)
```

## Threading Model

| Thread | Responsibility | Priority |
|--------|----------------|----------|
| Audio capture thread | Read samples from TargetDataLine, run FFT, update atom | High — must not drop audio |
| JavaFX Application Thread | Render UI, handle events | Normal — GUI thread |
| AnimationTimer (on FX thread) | Read spectrum atom, draw to canvases | Normal — runs at display refresh |

**Critical rule:** Audio capture thread must NEVER block on GUI. Atom provides lock-free handoff. If GUI is slow, audio thread overwrites previous data (latest wins).

## Anti-Patterns

### Anti-Pattern 1: FFT on GUI Thread

**What people do:** Compute FFT inside the render loop
**Why it's wrong:** FFT is CPU-intensive; blocks rendering, causes frame drops
**Do this instead:** Compute FFT on the audio capture thread, pass results via atom

### Anti-Pattern 2: Allocating in the Audio Loop

**What people do:** Create new Clojure collections in the tight audio loop
**Why it's wrong:** GC pressure causes pauses, audio glitches
**Do this instead:** Use pre-allocated Java arrays for the hot path (audio buffer, FFT input/output)

### Anti-Pattern 3: Trying to Sync Audio and Video Exactly

**What people do:** Try to match each audio buffer to exactly one rendered frame
**Why it's wrong:** Audio and video run at different rates (44100 Hz vs 60 fps). Coupling them causes jitter
**Do this instead:** Audio thread updates atom at its own pace. GUI reads latest value each frame. Some frames may show same data (fine).

## Integration Points

### External Services

| Service | Integration Pattern | Notes |
|---------|---------------------|-------|
| macOS CoreAudio (via JVM) | javax.sound.sampled abstracts it | USB audio devices appear as standard Java audio mixers |
| M8 Tracker USB Audio | Class-compliant USB audio device | No special drivers needed; appears as standard input |

### Internal Boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| Audio thread ↔ GUI thread | Clojure atom (lock-free) | Never block audio thread |
| Analysis ↔ Rendering | float[88] array per frame | Fixed-size, predictable |
| State ↔ UI | Atom deref + watch | cljfx can subscribe to atom changes |

## Sources

- javax.sound.sampled API documentation (HIGH confidence)
- FFT theory and piano frequency mathematics (HIGH confidence)
- JavaFX Canvas rendering patterns (HIGH confidence)
- Clojure concurrency model — atoms, agents (HIGH confidence)
- Real-time audio application architecture patterns (HIGH confidence)

---
*Architecture research for: Clojure desktop audio spectrum analyser*
*Researched: 2026-02-18*
