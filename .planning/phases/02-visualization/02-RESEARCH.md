# Phase 2: Visualization - Research

**Researched:** 2026-02-19
**Domain:** JavaFX Canvas rendering via cljfx, real-time animation loop, pixel aesthetic UI
**Confidence:** HIGH (cljfx canvas pattern verified from official example; JavaFX APIs verified from openjfx docs)

---

## Summary

Phase 2 renders two live displays driven by the `spectrum-state` atom (float[88]) produced by Phase 1. The bar chart shows 88 vertical bars (one per piano key) with height proportional to dB amplitude. The spectrogram is a scrolling waterfall with piano keys on the Y-axis and time scrolling left-to-right. Both displays must appear simultaneously and use a dark, pixelated M8-inspired aesthetic.

The core rendering architecture is a **JavaFX AnimationTimer on the FX application thread** that derefs `spectrum-state` at ~30fps and imperatively draws to two `Canvas` nodes via `GraphicsContext`. The cljfx `:draw` prop provides the canonical hook for canvas drawing. There is no need for cljfx's reactive renderer for the hot rendering path — the atom-driven AnimationTimer pattern is the correct approach for 30fps continuous updates to avoid re-diffing the entire scene tree on every frame.

The spectrogram scrolling technique is: each frame, snapshot the canvas to a `WritableImage`, then draw that image shifted one column left via `gc.drawImage()`, then paint the new rightmost column with the current spectrum data. This is a well-established pattern for JavaFX waterfall displays.

**Primary recommendation:** Use a single `proxy`-based `AnimationTimer` started imperatively after the cljfx window opens. Let the timer own the canvas references (obtained from the cljfx `:draw` callback) and call `deref` on `spectrum-state` at 30fps to drive both canvases without touching the cljfx reactive layer.

---

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| cljfx | 1.9.1 (already in deps.edn) | JavaFX wrapper, Stage/Scene/Canvas declarative setup | Already chosen; canvas `:draw` prop confirmed in e28_canvas.clj |
| javafx.scene.canvas.Canvas | OpenJDK 21 JavaFX bundled | Drawing surface for bars and spectrogram | Only canvas API in JavaFX; GraphicsContext provides all needed primitives |
| javafx.animation.AnimationTimer | OpenJDK 21 JavaFX bundled | 30fps render loop on FX thread | Called every frame pulse (up to 60fps); simple start/stop lifecycle |
| javafx.scene.image.WritableImage | OpenJDK 21 JavaFX bundled | Spectrogram scroll buffer | Required for canvas snapshot + drawImage shift technique |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| javafx.scene.paint.Color | OpenJDK 21 | Color constants and construction | Color.rgb(r,g,b) and Color constants for M8 palette |
| javafx.scene.text.Font | OpenJDK 21 | Monospaced font for key labels | Font.font("Monospaced", size) for pixel-consistent text |
| javafx.scene.SnapshotParameters | OpenJDK 21 | Config for canvas.snapshot() | Pass null for default; set fill to transparent if needed |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| AnimationTimer (30fps cap via nanosecond check) | cljfx reactive renderer + add-watch | Reactive renderer diffs entire scene tree on atom change (~93 calls/sec from audio thread); AnimationTimer is simpler and correct for continuous canvas redraws |
| canvas.snapshot() + drawImage for spectrogram scroll | PixelWriter/PixelReader pixel copy | snapshot+drawImage is higher-level and GPU-accelerated; pixel copy is CPU-bound but more control |
| javafx.scene.text.Font "Monospaced" | Load custom .ttf bitmap font | System monospaced is reliable cross-platform; custom font needs classpath resource loading (extra complexity, defer to later) |

---

## Architecture Patterns

### Recommended Project Structure

```
src/spectrum/
├── core.clj            # -main: start pipeline, open window
├── state.clj           # spectrum-state atom (Phase 1, done)
├── analysis/           # FFT and mapping (Phase 1, done)
│   ├── fft.clj
│   └── mapping.clj
├── audio/              # Capture pipeline (Phase 1, done)
│   ├── capture.clj
│   └── device.clj
└── ui/
    ├── window.clj      # cljfx stage/scene description, canvas layout
    ├── renderer.clj    # AnimationTimer, draw-bars!, draw-spectrogram!
    └── palette.clj     # M8 color constants
```

### Pattern 1: cljfx Canvas with :draw prop

The `:draw` prop accepts a function `(fn [^Canvas canvas] ...)`. cljfx calls this function when the canvas is created or when the prop value changes (function identity changes). For a render loop, the canvas reference is obtained once through `:draw` and then held by the AnimationTimer directly — the `:draw` function is called once to capture the canvas, not on every frame.

**Verified from:** cljfx official example e28_canvas.clj

```clojure
;; Source: github.com/cljfx/cljfx/blob/master/examples/e28_canvas.clj
(defn bar-canvas-view [{:keys [width height]}]
  {:fx/type :canvas
   :width width
   :height height
   :draw (fn [^Canvas canvas]
           ;; Store canvas ref for the AnimationTimer to use
           (reset! bar-canvas-atom canvas))})
```

### Pattern 2: AnimationTimer with 30fps cap via nanosecond check

AnimationTimer.handle(long now) is called on the JavaFX Application Thread each frame pulse (max 60fps). Cap at 30fps by tracking elapsed nanoseconds.

**Verified from:** AnimationTimer official API docs (openjfx.io/javadoc/21) + fx-game-loops repository pattern

```clojure
;; Source: openjfx.io/javadoc/21 AnimationTimer + fx-game-loops pattern
(import '[javafx.animation AnimationTimer])

(def target-ns-per-frame (quot 1000000000 30))  ; 33,333,333 ns = 30fps

(defn start-render-loop! [bar-canvas-atom spec-canvas-atom spectrum-state]
  (let [last-frame (atom 0)
        timer (proxy [AnimationTimer] []
                (handle [now]
                  (when (>= (- now @last-frame) target-ns-per-frame)
                    (reset! last-frame now)
                    (let [spectrum @spectrum-state
                          bar-c    @bar-canvas-atom
                          spec-c   @spec-canvas-atom]
                      (when (and bar-c spec-c)
                        (draw-bars! bar-c spectrum)
                        (draw-spectrogram! spec-c spectrum))))))]
    (.start timer)
    timer))
```

### Pattern 3: Bar Chart Drawing

88 bars, one per piano key. Key 0 = A0, key 87 = C8. Bar height maps dB value linearly from db-floor (-120) to 0 dB. Each bar is `(width / 88)` pixels wide.

```clojure
;; Source: GraphicsContext API (openjfx.io/javadoc/21)
(defn draw-bars! [^Canvas canvas ^floats spectrum]
  (let [gc     (.getGraphicsContext2D canvas)
        w      (.getWidth canvas)
        h      (.getHeight canvas)
        n      88
        bar-w  (/ w n)
        db-floor -120.0]
    ;; Clear background
    (.setFill gc Color/BLACK)
    (.fillRect gc 0 0 w h)
    ;; Draw bars
    (dotimes [k n]
      (let [db        (aget spectrum k)
            norm      (/ (- db db-floor) (- db-floor))   ; 0.0 (silent) to 1.0 (max)
            bar-h     (* h (max 0.0 (min 1.0 (- 1.0 norm))))  ; invert: tall = loud
            x         (* k bar-w)]
        (.setFill gc (amplitude->color norm))
        (.fillRect gc x (- h bar-h) bar-w bar-h)))
    ;; Draw key labels
    (draw-key-labels! gc w h bar-w)))
```

### Pattern 4: Spectrogram Scrolling (Waterfall)

Standard waterfall technique: snapshot the full canvas, draw it shifted one column left, paint the rightmost column with the new spectrum slice.

**Verified from:** GraphicsContext drawImage API (openjfx.io/javadoc/21) — `drawImage(img, sx, sy, sw, sh, dx, dy, dw, dh)` for source-crop+destination mapping.

```clojure
;; Source: openjfx.io/javadoc/21 GraphicsContext.drawImage + Canvas.snapshot
(import '[javafx.scene SnapshotParameters]
        '[javafx.scene.image WritableImage])

(defn draw-spectrogram! [^Canvas canvas ^floats spectrum]
  (let [gc   (.getGraphicsContext2D canvas)
        w    (long (.getWidth canvas))
        h    (long (.getHeight canvas))
        col-w 1  ; pixels per time column
        ;; Step 1: snapshot current canvas content
        snap (WritableImage. w h)
        _    (.snapshot canvas nil snap)
        ;; Step 2: draw shifted left by col-w pixels
        ;;   drawImage(img, sx, sy, sw, sh, dx, dy, dw, dh)
        _    (.drawImage gc snap col-w 0 (- w col-w) h 0 0 (- w col-w) h)
        ;; Step 3: paint new rightmost column
        col-x (- w col-w)]
    (dotimes [k 88]
      (let [db    (aget spectrum k)
            norm  (/ (- db -120.0) 120.0)
            ;; Y mapping: key 0 (A0, lowest) at bottom, key 87 (C8) at top
            y     (- h (int (* (/ k 88.0) h)) 1)
            row-h (max 1 (int (/ h 88)))]
        (.setFill gc (amplitude->color norm))
        (.fillRect gc col-x y col-w row-h)))))
```

### Pattern 5: Piano Key Labels (VIS-05)

C notes are at key indices: C1=3, C2=15, C3=27, C4=39 (middle C), C5=51, C6=63, C7=75, C8=87.
A4 is at key index 48.

```clojure
;; Key index formula: C notes are white keys
;; C1=3, C2=15, C3=27, C4=39, C5=51, C6=63, C7=75, C8=87 (key 0 = A0)
(def c-key-indices [3 15 27 39 51 63 75 87])
(def c-key-labels  ["C1" "C2" "C3" "C4" "C5" "C6" "C7" "C8"])
(def a4-key-index  48)

(defn draw-key-labels! [gc w h bar-w]
  (.setFill gc Color/WHITE)
  (.setFont gc (Font/font "Monospaced" 9))
  ;; Label C notes
  (doseq [[idx label] (map vector c-key-indices c-key-labels)]
    (let [x (* idx bar-w)]
      (.fillText gc label x (- h 2))))
  ;; Label A4
  (let [x (* a4-key-index bar-w)]
    (.setFill gc Color/YELLOW)
    (.fillText gc "A4" x (- h 2))))
```

### Pattern 6: cljfx Layout for Both Displays

Both canvases visible simultaneously (VIS-03) via `:h-box` or `:v-box`.

```clojure
;; Source: cljfx README + HBox JavaFX API
(defn root-view [_]
  {:fx/type :v-box
   :spacing 4
   :padding 8
   :style "-fx-background-color: black;"
   :children
   [{:fx/type :label
     :text "SPECTRUM ANALYSER"
     :style "-fx-text-fill: #00FF41; -fx-font-family: Monospaced; -fx-font-size: 10;"}
    {:fx/type :canvas
     :width 880
     :height 200
     :draw (fn [^Canvas c] (reset! bar-canvas-atom c))}
    {:fx/type :canvas
     :width 880
     :height 200
     :draw (fn [^Canvas c] (reset! spec-canvas-atom c))}]})
```

### Anti-Patterns to Avoid

- **Calling cljfx renderer on every spectrum update:** The audio thread produces ~93 updates/sec. If each triggers a cljfx re-render (which happens synchronously on the FX thread), you get thread contention and dropped frames. The AnimationTimer pulls at 30fps instead.
- **Drawing on a non-FX thread:** Canvas GraphicsContext is not thread-safe. Never call drawing methods from the audio capture thread. Only draw inside AnimationTimer.handle() (which runs on the FX thread).
- **Using gc.drawImage() with the Canvas itself as source:** Canvas is not an `Image`. Must use `canvas.snapshot()` to get a `WritableImage` first, then pass that to `drawImage`.
- **PixelWriter for spectrogram scrolling:** Writing all pixels individually (~88 * width per frame) at 30fps is CPU-intensive. The snapshot+drawImage approach offloads the bulk copy to the GPU render pipeline.
- **Not pre-allocating WritableImage:** Allocating `new WritableImage(w, h)` every frame at 30fps creates GC pressure. Pre-allocate once and reuse via `canvas.snapshot(null, existing-image)`.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Frame timing | Custom Thread.sleep loop | AnimationTimer | AnimationTimer is FX-thread-native, pulse-synchronized, handles vsync; sleep loops drift |
| Color mapping dB->color | Custom LUT | Color.rgb() with clamped math | JavaFX Color handles all interpolation; one-liner |
| Spectrogram pixel shift | Custom pixel copy loop | canvas.snapshot() + gc.drawImage() | drawImage is GPU-accelerated; pixel copy is O(w*h) CPU per frame |
| Font for labels | Custom glyph rendering | Font.font("Monospaced", ...) | System monospaced is pixel-aligned at small sizes on HiDPI screens |
| Window/stage lifecycle | Manual JavaFX Application.launch | cljfx fx/create-renderer + fx/mount-renderer | cljfx already handles JavaFX startup; launch is irrelevant with cljfx |

**Key insight:** The spec says "canvas pixel rendering performance may need benchmarking." The snapshot+drawImage scrolling technique is the standard JavaFX approach and should perform well at 30fps. If benchmarking reveals it is slow (e.g., on large canvases), the fallback is PixelWriter-based column painting (write only the new column, use drawImage to shift without snapshot). Benchmark before optimizing.

---

## Common Pitfalls

### Pitfall 1: WritableImage snapshot called before Canvas is in Scene

**What goes wrong:** `canvas.snapshot()` called before the Canvas is attached to a live Scene returns a blank/transparent image. The spectrogram stays empty.
**Why it happens:** JavaFX Canvas is not rendered until it is part of a displayed Scene.
**How to avoid:** Only start the AnimationTimer after the Stage is shown (`:showing true` in cljfx description). Use the atom-of-canvas-ref pattern: the `:draw` callback sets the atom, timer checks for nil before drawing.
**Warning signs:** Spectrogram canvas remains black even when spectrum data is non-zero.

### Pitfall 2: cljfx :draw fires once, not every frame

**What goes wrong:** Developer expects `:draw` to be called at 30fps like a React render function. It is not. `:draw` fires only when the function value changes (structural change in the cljfx description map).
**Why it happens:** cljfx diffing treats the `:draw` function as a prop — if the same function reference is passed, it does nothing. Only a new function reference triggers a redraw.
**How to avoid:** Do NOT put the rendering logic inside `:draw`. Use `:draw` only to capture the Canvas reference into an atom. Put the actual drawing in the AnimationTimer.handle().
**Warning signs:** Display updates only once on startup and never again.

### Pitfall 3: dB normalization produces inverted or clipped bars

**What goes wrong:** Bar heights are inverted (loud = short bar) or always zero/full.
**Why it happens:** `db-floor` is -120.0. Normalization formula must map [-120, 0] to [0, 1]. Formula: `norm = (db - db-floor) / (-db-floor)` = `(db + 120) / 120`.
**How to avoid:** Verify formula: at db=-120, norm=0 (silent, bar height=0); at db=0, norm=1 (full, bar height=canvas-height). Clamp to [0,1].
**Warning signs:** All bars same height, or bars at bottom when audio is playing.

### Pitfall 4: HiDPI / Retina canvas size vs visual size

**What goes wrong:** On macOS Retina, a 880x200 Canvas renders at 880 device pixels but appears at 440 CSS pixels, or vice versa. Labels appear blurry; bars appear wider than expected.
**Why it happens:** JavaFX Canvas width/height are in logical (CSS) pixels. The actual pixel count is `width * devicePixelRatio`. The snapshot WritableImage will be at the logical resolution, not device resolution.
**How to avoid:** For the M8 pixel aesthetic, logical pixel resolution is fine — the retro look benefits from large pixels. If crisp labels are needed, use `Screen.getPrimary().getOutputScaleX()` to multiply canvas dimensions.
**Warning signs:** Text appears blurry on Mac; bars look antialiased instead of pixel-sharp.

### Pitfall 5: Spectrogram Y-axis orientation

**What goes wrong:** Low frequencies appear at the top, high at the bottom (or vice versa), confusing the piano-key mapping.
**Why it happens:** Canvas Y=0 is at the top. Key 0 = A0 (lowest frequency) should be at the bottom (Y=canvas-height). Key 87 = C8 (highest) should be at the top (Y=0).
**How to avoid:** Y mapping for spectrogram: `y = height - (key_index / 88.0 * height)`. For bar chart: bars grow upward from the bottom edge, so `bar_top_y = height - bar_height`.
**Warning signs:** Piano keys on spectrogram Y-axis appear in wrong order; A0 is at top.

### Pitfall 6: AnimationTimer not stopped when window closes

**What goes wrong:** The AnimationTimer keeps running after the Stage closes, consuming CPU and preventing JVM exit.
**Why it happens:** AnimationTimer runs until `.stop()` is called explicitly.
**How to avoid:** Set an `on-close-request` handler in the cljfx Stage description that calls `.stop()` on the timer and `stop!` on the audio pipeline. Or use `Platform.setImplicitExit(true)` (default) so JVM exits on last window close.
**Warning signs:** App process still running after window is closed.

---

## Code Examples

Verified patterns from official and verified sources:

### cljfx Canvas :draw Prop (Official Pattern)

```clojure
;; Source: github.com/cljfx/cljfx/blob/master/examples/e28_canvas.clj (verified)
(ns e28-canvas
  (:require [cljfx.api :as fx])
  (:import [javafx.scene.canvas Canvas]
           [javafx.scene.paint Color]))

(defn canvas-progress-bar [{:keys [progress width height]}]
  {:fx/type :canvas
   :width width
   :height height
   :draw (fn [^Canvas canvas]
           (doto (.getGraphicsContext2D canvas)
             (.clearRect 0 0 width height)
             (.setFill Color/LIGHTGREY)
             (.fillRoundRect 0 0 width height height height)
             (.setFill Color/GREEN)
             (.fillRoundRect 0 0 (* width progress) height height height)))})
```

### AnimationTimer 30fps Frame Capping

```clojure
;; Source: AnimationTimer API (openjfx.io/javadoc/21) + fx-game-loops pattern (github.com/svanimpe/fx-game-loops)
(import '[javafx.animation AnimationTimer])

(def ^:private nanos-per-frame (quot 1000000000 30))  ; 30fps = 33_333_333 ns

(defn make-render-timer [draw-fn]
  (let [last-t (atom 0)]
    (proxy [AnimationTimer] []
      (handle [now]
        (when (>= (- now @last-t) nanos-per-frame)
          (reset! last-t now)
          (draw-fn))))))
```

### GraphicsContext Key Methods (Verified API)

```clojure
;; Source: openjfx.io/javadoc/21/javafx.graphics/javafx/scene/canvas/GraphicsContext.html

;; Clear
(.clearRect gc x y w h)

;; Fill solid rectangle
(.setFill gc (Color/rgb 0 255 65))   ; M8-green
(.fillRect gc x y w h)

;; Text with font
(.setFont gc (Font/font "Monospaced" 9))
(.setFill gc Color/WHITE)
(.fillText gc "C4" x y)

;; Image (for spectrogram scroll)
;; drawImage(img, sx, sy, sw, sh, dx, dy, dw, dh)
(.drawImage gc snap-img 1 0 (- w 1) h 0 0 (- w 1) h)  ; shift left 1px

;; PixelWriter (fallback for direct pixel writes)
(let [pw (.getPixelWriter gc)]
  (.setArgb pw x y argb-int))
```

### Canvas Snapshot Pattern (Spectrogram Scroll)

```clojure
;; Source: Canvas.snapshot API (openjfx.io/javadoc/21)
;; Pre-allocate scroll buffer once — reuse every frame
(def scroll-buf (WritableImage. canvas-w canvas-h))

(defn scroll-spectrogram! [^Canvas canvas ^floats spectrum]
  (let [gc (.getGraphicsContext2D canvas)
        w  (long (.getWidth canvas))
        h  (long (.getHeight canvas))]
    ;; Snapshot current state into reusable buffer
    (.snapshot canvas nil scroll-buf)
    ;; Draw shifted 1px left (sx=1, sy=0, sw=w-1, sh=h -> dx=0, dy=0, dw=w-1, dh=h)
    (.drawImage gc scroll-buf 1 0 (- w 1) h 0 0 (- w 1) h)
    ;; Paint new rightmost column
    (dotimes [k 88]
      (let [db   (aget spectrum k)
            norm (/ (+ db 120.0) 120.0)
            y    (int (- h (* (/ (inc k) 88.0) h)))
            row  (max 1 (int (/ h 88)))]
        (.setFill gc (amplitude->color (max 0.0 (min 1.0 norm))))
        (.fillRect gc (- w 1) y 1 row)))))
```

### M8-Inspired Color Palette

Based on M8 tracker aesthetic research: dark background, green/cyan primary display color, warm highlights for amplitude.

```clojure
;; Source: M8 tracker community themes (d-huck/m8-themes repo) + M8 16-bit display character
;; Colors are approximate; exact M8 palette is device-specific and user-configurable
(import '[javafx.scene.paint Color])

(def bg-color     (Color/rgb 0   0   0))    ; #000000 — black background
(def text-color   (Color/rgb 0   255 65))   ; #00FF41 — M8-style green
(def label-color  (Color/rgb 160 160 160))  ; #A0A0A0 — dim grey for labels
(def a4-color     (Color/rgb 255 220 0))    ; #FFDC00 — yellow highlight for A4

(defn amplitude->color
  "Map normalized amplitude [0.0, 1.0] to M8-style color.
  Silent = dark green; loud = bright yellow-white."
  [^double norm]
  (cond
    (< norm 0.1) (Color/rgb 0  30  10)    ; near-silence: very dark green
    (< norm 0.4) (Color/rgb 0  180 40)    ; low: green
    (< norm 0.7) (Color/rgb 0  220 180)   ; mid: cyan-green
    (< norm 0.9) (Color/rgb 255 200 0)    ; high: yellow
    :else        (Color/rgb 255 255 255))) ; peak: white
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Manual JavaFX Application.launch in Clojure | cljfx fx/create-renderer + fx/mount-renderer handles platform init | cljfx v1.x (2019+) | No Application subclass needed; min Java 11 |
| WritableImage pixel-by-pixel scroll in loop | canvas.snapshot() + gc.drawImage() shift | JavaFX 8+ | GPU-accelerated bulk copy; much faster |
| Thread.sleep-based render loops | AnimationTimer (FX-thread-native) | JavaFX 2.2+ | No thread synchronization needed; pulse-aligned |
| Separate update+render threads | Single AnimationTimer reading shared atom | N/A for audio viz | Simpler; atom deref is lockless (Clojure STM) |

**Deprecated/outdated:**
- `javafx.embed.swing.SwingFXUtils`: Not needed for pure JavaFX canvas work.
- `fn-fx`: Predecessor to cljfx, deprecated; use cljfx instead.
- `Platform.runLater()` for canvas updates: Correct but unnecessary when AnimationTimer.handle() is already on the FX thread.

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| VIS-01 | User sees real-time vertical bars, one per piano key, with height representing amplitude | Pattern 3 (draw-bars!): 88 fillRect calls per frame, bar height mapped from float[88] dB values at 30fps via AnimationTimer |
| VIS-02 | User sees a scrolling spectrogram with piano keys on Y-axis and time on X-axis | Pattern 4 (scroll-spectrogram!): snapshot+drawImage shift technique scrolls time left; Y-axis maps key index to pixel row |
| VIS-03 | User can view both bar and scrolling displays simultaneously | Pattern 6 (cljfx layout): Both canvases in a :v-box; both drawn each AnimationTimer frame |
| VIS-04 | Displays use M8-inspired pixel aesthetic (dark background, retro/low-res style) | Color palette section: black background + green/cyan/yellow amplitude colors; monospaced font; no anti-aliasing concern at 9pt |
| VIS-05 | Piano key labels are visible (at minimum C notes and A4) | Pattern 5 (draw-key-labels!): C note indices [3,15,27,39,51,63,75,87] + A4 index 48 labeled via fillText on the bar canvas and spectrogram Y-axis |
</phase_requirements>

---

## Open Questions

1. **Canvas size and bar width**
   - What we know: 88 bars needed; suggested canvas width 880px = 10px/bar. But actual display resolution depends on screen.
   - What's unclear: Should the canvas be fixed-width or resizable? Resizable means bar-w must be computed dynamically each frame.
   - Recommendation: Start with fixed 880x200 for bars, 880x200 for spectrogram. Can add resizing in a follow-up.

2. **Spectrogram scroll rate**
   - What we know: At 30fps with 1px/frame scroll, 880px of spectrogram = 29.3 seconds of history.
   - What's unclear: Is 29 seconds of history appropriate? Should scroll rate be configurable?
   - Recommendation: Start with 1px/frame at 30fps (29s history). Document as a constant for easy tuning.

3. **WritableImage pre-allocation timing**
   - What we know: Must pre-allocate after canvas is attached to scene (has defined width/height). `:draw` callback fires after attachment.
   - What's unclear: The `scroll-buf` needs to be created with the actual canvas dimensions.
   - Recommendation: Allocate `scroll-buf` inside the `:draw` callback alongside capturing the canvas ref. Store both in atoms.

4. **HiDPI rendering**
   - What we know: JavaFX Canvas uses logical pixels. On Retina Mac, content will appear at 2x scale — bars will look wider/blockier.
   - What's unclear: Whether this is acceptable for the M8 aesthetic or feels unintentionally blurry.
   - Recommendation: Accept logical pixels for Phase 2 (the retro look benefits from chunky pixels). Document HiDPI scaling as a Phase 3+ concern.

5. **cljfx :draw callback thread**
   - What we know: cljfx calls `:draw` on the FX application thread. AnimationTimer.handle() also runs on the FX application thread. Canvas is not thread-safe.
   - What's unclear: Exact timing of `:draw` relative to Stage :showing — does it fire before or after the window is visible?
   - Recommendation: The atom-of-canvas-ref pattern (`:draw` sets atom, timer checks for nil) is robust regardless of order.

---

## Sources

### Primary (HIGH confidence)
- github.com/cljfx/cljfx/blob/master/examples/e28_canvas.clj — Canvas `:draw` prop API, verified from official repo
- openjfx.io/javadoc/21/javafx.graphics/javafx/scene/canvas/GraphicsContext.html — All GraphicsContext method signatures
- openjfx.io/javadoc/21/javafx.graphics/javafx/animation/AnimationTimer.html — AnimationTimer API, handle(long now), start/stop

### Secondary (MEDIUM confidence)
- github.com/svanimpe/fx-game-loops — AnimationTimer 30fps capping pattern (nanosecond elapsed check); cross-verified with AnimationTimer docs
- github.com/cljfx/cljfx (README) — cljfx layout types (:h-box, :v-box, :canvas, :stage, :scene); cross-verified with examples
- gist.github.com/frenchy64/7d89a6cb3920e3395066bdd5e7c56a87 — AnimationTimer lifecycle in cljfx context (RFC, not merged, but pattern confirmed)

### Tertiary (LOW confidence)
- d-huck/m8-themes (GitHub) — M8 theme color community collection; exact hex values not extracted (need to open .m8t files); color palette in research is inferred from M8 display description and theme names
- draculatheme.com/m8 — M8 Dracula theme colors not directly readable from page; Dracula canonical palette (dark bg + purple/pink/cyan) could be applied as alternative aesthetic

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — cljfx canvas example is official; JavaFX APIs verified from openjfx.io docs
- Architecture: HIGH — AnimationTimer + atom-of-canvas-ref is the correct pattern; verified from multiple sources
- Spectrogram scroll technique: MEDIUM — snapshot+drawImage is well-documented JavaFX API usage; no cljfx-specific spectrogram example found; logic is sound based on API docs
- M8 color palette: LOW — exact M8 colors not extracted; palette provided is an approximation based on community knowledge of M8 display characteristics
- Pitfalls: HIGH — most pitfalls derived from JavaFX threading docs and cljfx architectural patterns

**Research date:** 2026-02-19
**Valid until:** 2026-05-19 (stable JavaFX APIs; cljfx 1.9.x unlikely to change canvas behavior)
