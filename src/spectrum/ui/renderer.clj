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

;; --- Smoothing ---
;; Exponential decay for bar fall-off. The display state chases the real spectrum.
;; Attack is instant (new value higher than display), decay is gradual.

(def ^:private decay-rate
  "Per-frame multiplier for falling bars. 0.92 gives ~300ms fall from peak to silence at 30fps."
  0.92)

(def ^:private display-spectrum
  "Smoothed float[88] of normalized amplitudes for display. Updated each frame."
  (atom (float-array 88 (float 0.0))))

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

;; --- Smoothing functions ---

(defn- smooth-spectrum!
  "Update display-spectrum with exponential decay smoothing.
  Attack: instant (jump to new value if higher). Decay: multiply by decay-rate.
  Returns the smoothed float[88]."
  ^floats [^floats raw-spectrum]
  (let [^floats display @display-spectrum]
    (dotimes [k 88]
      (let [db   (double (aget raw-spectrum k))
            norm (/ (+ db (- db-floor)) (- db-floor))
            norm (max 0.0 (min 1.0 norm))
            prev (double (aget display k))
            ;; Instant attack, gradual decay
            v    (if (> norm prev)
                   norm
                   (* prev decay-rate))]
        (aset display k (float v))))
    display))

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
  Uses pre-smoothed normalized values from display-spectrum.
  Bars grow upward from the bottom. Labels drawn at the very bottom."
  [^Canvas canvas ^floats smoothed]
  (let [gc    (.getGraphicsContext2D canvas)
        w     (.getWidth canvas)
        h     (.getHeight canvas)
        bar-w (/ w 88.0)
        label-h 12.0              ; px reserved at the bottom for labels
        draw-h  (- h label-h)]
    ;; Clear to black
    (.setFill gc palette/bg-color)
    (.fillRect gc 0.0 0.0 w h)
    ;; Draw 88 bars using smoothed normalized values
    (dotimes [k 88]
      (let [norm  (double (aget smoothed k))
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
    ;; Ensure scroll buffer matches current canvas dimensions (handles init + resize)
    (let [buf @scroll-buf]
      (when (or (nil? buf)
                (not= (long (.getWidth ^WritableImage buf)) w)
                (not= (long (.getHeight ^WritableImage buf)) h))
        (reset! scroll-buf (WritableImage. w h))))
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

;; --- Waveform drawing ---

(def ^:private wave-color
  "Green waveform line color."
  (Color/rgb 0 220 100))

(def ^:private wave-center-color
  "Dim line for the center zero-crossing."
  (Color/rgb 40 40 40))

(defn- draw-waveform!
  "Draw real-time waveform from raw PCM samples.
  Downsamples to canvas width, draws as connected line segments."
  [^Canvas canvas ^floats samples]
  (let [gc (.getGraphicsContext2D canvas)
        w  (.getWidth canvas)
        h  (.getHeight canvas)
        n  (alength samples)
        mid (/ h 2.0)]
    ;; Clear to black
    (.setFill gc palette/bg-color)
    (.fillRect gc 0.0 0.0 w h)
    ;; Draw center line
    (.setStroke gc wave-center-color)
    (.setLineWidth gc 1.0)
    (.strokeLine gc 0.0 mid w mid)
    ;; Draw waveform
    (.setStroke gc wave-color)
    (.setLineWidth gc 1.0)
    (.beginPath gc)
    (let [iw (int w)
          step (/ (double n) (double iw))]
      (dotimes [px iw]
        (let [si (int (* (double px) step))
              si (min si (dec n))
              s  (double (aget samples si))
              y  (- mid (* s mid))]
          (if (zero? px)
            (.moveTo gc (double px) y)
            (.lineTo gc (double px) y)))))
    (.stroke gc)
    ;; Label
    (.setFont gc label-font)
    (.setFill gc palette/label-color)
    (.fillText gc "WAVEFORM" 4.0 12.0)))

;; --- Loudness meter drawing ---

(def ^:private loudness-font
  (Font/font "Monospaced" 14))

(def ^:private peak-warn-color
  "Yellow for high peak levels."
  (Color/rgb 255 200 0))

(def ^:private peak-clip-color
  "Red for clipping."
  (Color/rgb 255 40 40))

(defn- db-from-linear ^double [^double v]
  (if (<= v 0.0)
    -120.0
    (* 20.0 (Math/log10 v))))

(defn- draw-loudness!
  "Draw a simple loudness meter with peak and RMS bar + dB readout."
  [^Canvas canvas peak-rms]
  (let [gc    (.getGraphicsContext2D canvas)
        w     (.getWidth canvas)
        h     (.getHeight canvas)
        {:keys [peak rms]} peak-rms
        peak  (double (or peak 0.0))
        rms   (double (or rms 0.0))
        peak-db (db-from-linear peak)
        rms-db  (db-from-linear rms)
        ;; Normalize to [0, 1] range from -60dB to 0dB for the bar
        norm-fn (fn [^double db] (max 0.0 (min 1.0 (/ (+ db 60.0) 60.0))))
        peak-n  (norm-fn peak-db)
        rms-n   (norm-fn rms-db)
        bar-y   4.0
        bar-h   (- (/ h 2.0) 6.0)
        label-x (- w 120.0)]
    ;; Clear to black
    (.setFill gc palette/bg-color)
    (.fillRect gc 0.0 0.0 w h)
    ;; RMS bar (full width = w - 130 for label space)
    (let [bar-w (- w 130.0)]
      ;; RMS bar background
      (.setFill gc (Color/rgb 20 20 20))
      (.fillRect gc 4.0 bar-y bar-w bar-h)
      ;; RMS fill
      (.setFill gc (Color/rgb 0 180 80))
      (.fillRect gc 4.0 bar-y (* bar-w rms-n) bar-h)
      ;; Peak indicator line
      (let [peak-x (+ 4.0 (* bar-w peak-n))]
        (.setStroke gc (if (> peak 0.95) peak-clip-color
                           (if (> peak 0.7) peak-warn-color
                               (Color/rgb 200 200 200))))
        (.setLineWidth gc 2.0)
        (.strokeLine gc peak-x bar-y peak-x (+ bar-y bar-h)))
      ;; Second row: labels
      (.setFont gc loudness-font)
      (.setFill gc palette/label-color)
      (.fillText gc (format "PEAK %6.1f dB" peak-db) label-x 16.0)
      (.fillText gc (format " RMS %6.1f dB" rms-db) label-x 34.0)
      ;; Module label
      (.setFont gc label-font)
      (.fillText gc "LOUDNESS" 4.0 (- h 4.0)))))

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
                           (let [spectrum  @state/spectrum-state
                                 waveform  @state/waveform-state
                                 peak-rms  @state/peak-state
                                 bar-c     @window/bar-canvas-atom
                                 spec-c    @window/spec-canvas-atom
                                 wave-c    @window/wave-canvas-atom
                                 loud-c    @window/loudness-canvas-atom]
                             (when bar-c
                               (let [smoothed (smooth-spectrum! spectrum)]
                                 (draw-bars! bar-c smoothed)))
                             (when spec-c
                               (draw-spectrogram! spec-c spectrum))
                             (when wave-c
                               (draw-waveform! wave-c waveform))
                             (when loud-c
                               (draw-loudness! loud-c peak-rms)))))))]
    (.start timer)
    timer))

(defn stop-render-loop!
  "Stop the render timer."
  [^AnimationTimer timer]
  (.stop timer))
