(ns spectrum.ui.renderer
  (:require [spectrum.ui.window :as window]
            [spectrum.ui.palette :as palette]
            [spectrum.state :as state])
  (:import [javafx.animation AnimationTimer]
           [javafx.scene.canvas Canvas GraphicsContext]
           [javafx.scene.paint Color]
           [javafx.scene.text Font]
           [javafx.scene.image WritableImage]
           [javafx.scene SnapshotParameters]))

;; --- Constants ---

(def ^:private db-floor
  "Minimum dB value — matches spectrum.analysis.fft/db-floor."
  -120.0)

(def ^:private nanos-per-frame
  "Nanoseconds per frame at 30fps cap."
  (quot 1000000000 30))

;; --- Piano key label data ---

(def ^:private c-key-indices
  "0-indexed positions of C notes (C1-C8) in the 88-key layout (A0 = 0)."
  [3 15 27 39 51 63 75 87])

(def ^:private c-key-labels
  ["C1" "C2" "C3" "C4" "C5" "C6" "C7" "C8"])

(def ^:private a4-key-index
  "0-indexed position of A4 in the 88-key layout."
  48)

(def ^:private label-font
  "Monospaced 9pt font for piano key labels."
  (Font/font "Monospaced" 9))

;; --- Scroll buffer (lazy init) ---

(def ^:private scroll-buf
  "Pre-allocated WritableImage for spectrogram snapshot. Created on first spectrogram frame
  when canvas dimensions are known. Avoids allocation on the animation hot path thereafter."
  (atom nil))

;; --- Drawing functions ---

(defn- draw-key-labels-bar!
  "Draw C note and A4 labels at the bottom of the bar chart canvas."
  [^GraphicsContext gc ^double w ^double h ^double bar-w]
  (.setFont gc label-font)
  ;; C note labels in grey
  (.setFill gc palette/label-color)
  (doseq [[idx label] (map vector c-key-indices c-key-labels)]
    (let [x (+ (* (double idx) bar-w) 1.0)]
      (.fillText gc ^String label x (- h 2.0))))
  ;; A4 label in yellow
  (.setFill gc palette/a4-color)
  (.fillText gc "A4" (+ (* (double a4-key-index) bar-w) 1.0) (- h 2.0)))

(defn- draw-bars!
  "Draw 88 vertical bars on the bar chart canvas.
  Bar height is proportional to dB amplitude normalised from db-floor (-120) to 0.
  Bars grow upward from the bottom. Labels drawn at the very bottom."
  [^Canvas canvas ^floats spectrum]
  (let [gc    (.getGraphicsContext2D canvas)
        w     (.getWidth canvas)
        h     (.getHeight canvas)
        bar-w (/ w 88.0)
        label-h 12.0              ; px reserved at the bottom for labels
        draw-h  (- h label-h)]
    ;; Clear to black
    (.setFill gc palette/bg-color)
    (.fillRect gc 0.0 0.0 w h)
    ;; Draw 88 bars
    (dotimes [k 88]
      (let [db    (double (aget spectrum k))
            ;; Normalise: [-120, 0] -> [0, 1]
            norm  (/ (+ db (- db-floor)) (- db-floor))
            norm  (max 0.0 (min 1.0 norm))
            bar-h (* draw-h norm)
            x     (* (double k) bar-w)
            y     (- draw-h bar-h)]
        (.setFill gc (palette/amplitude->color norm))
        (.fillRect gc x y bar-w bar-h)))
    ;; Draw piano key labels
    (draw-key-labels-bar! gc w h bar-w)))

(defn- draw-spectrogram-labels!
  "Draw piano key labels on the Y-axis of the spectrogram canvas.
  Called once per frame, overlaid on the left edge."
  [^GraphicsContext gc ^double h]
  (.setFont gc label-font)
  ;; C note labels in grey
  (.setFill gc palette/label-color)
  (doseq [[idx label] (map vector c-key-indices c-key-labels)]
    (let [y (- h (* (/ (double idx) 88.0) h))]
      (.fillText gc ^String label 2.0 y)))
  ;; A4 label in yellow
  (.setFill gc palette/a4-color)
  (let [y (- h (* (/ (double a4-key-index) 88.0) h))]
    (.fillText gc "A4" 2.0 y)))

(defn- draw-spectrogram!
  "Scrolling waterfall spectrogram. Each frame:
  1. Snapshot current canvas to pre-allocated WritableImage.
  2. Draw that image shifted 1 pixel to the left.
  3. Paint the new rightmost column with current spectrum data.
  4. Overlay key labels on the left edge.

  Y-axis: key 0 (A0, lowest) at bottom (y=canvas-height), key 87 (C8, highest) at top (y=0)."
  [^Canvas canvas ^floats spectrum]
  (let [gc    (.getGraphicsContext2D canvas)
        w     (long (.getWidth canvas))
        h     (long (.getHeight canvas))
        col-w 1]
    ;; Lazy-init scroll buffer on first frame when dimensions are known
    (when (nil? @scroll-buf)
      (reset! scroll-buf (WritableImage. w h)))
    ;; Step 1: Snapshot current canvas to buffer
    (.snapshot canvas nil ^WritableImage @scroll-buf)
    ;; Step 2: Draw shifted 1px to the left
    ;; drawImage(img, sx, sy, sw, sh, dx, dy, dw, dh)
    (.drawImage gc ^WritableImage @scroll-buf
                (double col-w) 0.0 (double (- w col-w)) (double h)
                0.0 0.0 (double (- w col-w)) (double h))
    ;; Step 3: Paint new rightmost column with current spectrum
    (let [col-x (double (- w col-w))
          row-h (max 1.0 (/ (double h) 88.0))]
      (dotimes [k 88]
        (let [db   (double (aget spectrum k))
              norm (/ (+ db (- db-floor)) (- db-floor))
              norm (max 0.0 (min 1.0 norm))
              ;; Y mapping: key 0 (A0) at bottom, key 87 (C8) at top
              y    (- (double h) (* (/ (double (inc k)) 88.0) (double h)))]
          (.setFill gc (palette/amplitude->color norm))
          (.fillRect gc col-x y (double col-w) row-h))))
    ;; Step 4: Overlay labels on left edge
    (draw-spectrogram-labels! gc (double h))))

;; --- Render loop ---

(defn start-render-loop!
  "Start the 30fps render loop. Returns the AnimationTimer (call .stop to halt).
  Caps frame rate to nanos-per-frame (33,333,333 ns) to avoid burning CPU.
  Must be called after the JavaFX platform and window are initialised."
  []
  (let [last-frame (atom (long 0))
        timer      (proxy [AnimationTimer] []
                     (handle [now]
                       (let [last-t (long @last-frame)]
                         (when (>= (- (long now) last-t) nanos-per-frame)
                           (reset! last-frame (long now))
                           (let [spectrum @state/spectrum-state
                                 bar-c    @window/bar-canvas-atom
                                 spec-c   @window/spec-canvas-atom]
                             (when (and bar-c spec-c)
                               (draw-bars! bar-c spectrum)
                               (draw-spectrogram! spec-c spectrum)))))))]
    (.start timer)
    timer))

(defn stop-render-loop!
  "Stop the render timer."
  [^AnimationTimer timer]
  (.stop timer))
