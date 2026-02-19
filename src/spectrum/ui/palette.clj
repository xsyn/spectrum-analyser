(ns spectrum.ui.palette
  (:import [javafx.scene.paint Color]))

;; --- Color constants ---

(def bg-color
  "Black background — matches M8 screen background."
  (Color/rgb 0 0 0))

(def text-color
  "M8-style green for general text and UI elements."
  (Color/rgb 0 255 65))

(def label-color
  "Dim grey for piano key labels."
  (Color/rgb 160 160 160))

(def a4-color
  "Yellow highlight for the A4 reference label."
  (Color/rgb 255 220 0))

;; --- Amplitude color mapping ---

(defn amplitude->color
  "Map a normalized amplitude value [0.0, 1.0] to an M8-inspired color.
  Called 88 times per canvas per frame (176 total at 30fps = 5280 calls/sec).
  Uses cond for near-branchless dispatch — no allocation beyond the Color object."
  [^double norm]
  (cond
    (< norm 0.1) (Color/rgb 0 30 10)    ; near-silence, very dark green
    (< norm 0.4) (Color/rgb 0 180 40)   ; low amplitude, green
    (< norm 0.7) (Color/rgb 0 220 180)  ; mid amplitude, cyan-green
    (< norm 0.9) (Color/rgb 255 200 0)  ; high amplitude, yellow
    :else        (Color/rgb 255 255 255) ; peak, white
    ))
