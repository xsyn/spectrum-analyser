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

;; --- Color map definitions ---
;; Each colormap is a vector of [position r g b] control points.
;; Position is in [0.0, 1.0], RGB values are 0-255.

(def ^:private colormaps
  {:viridis  [[0.00  68   1  84]
              [0.13  72  36 117]
              [0.25  59  82 139]
              [0.38  44 114 142]
              [0.50  33 145 140]
              [0.63  53 175 120]
              [0.75  94 201  98]
              [0.88 173 223  55]
              [1.00 253 231  37]]

   :magma    [[0.00   0   0   4]
              [0.13  18   5  60]
              [0.25  81  18 124]
              [0.38 137  30 126]
              [0.50 183  55 121]
              [0.63 227  97 105]
              [0.75 254 159 109]
              [0.88 254 209 148]
              [1.00 252 253 191]]

   :inferno  [[0.00   0   0   4]
              [0.13  26   9  67]
              [0.25  87  16 110]
              [0.38 147  24  96]
              [0.50 188  55  84]
              [0.63 227  97  49]
              [0.75 249 142   9]
              [0.88 252 198  56]
              [1.00 252 255 164]]

   :plasma   [[0.00  13   8 135]
              [0.13  75   2 162]
              [0.25 126   3 168]
              [0.38 168  34 150]
              [0.50 204  71 120]
              [0.63 231 109  90]
              [0.75 248 149  64]
              [0.88 252 194  39]
              [1.00 240 249  33]]

   :m8       [[0.00   0  30  10]
              [0.10   0  30  10]
              [0.40   0 180  40]
              [0.70   0 220 180]
              [0.90 255 200   0]
              [1.00 255 255 255]]

   :crest    [[0.00  42  24  64]
              [0.13  36  64 102]
              [0.25  28 107 107]
              [0.38  56 143  89]
              [0.50 108 170  69]
              [0.63 170 194  80]
              [0.75 216 214 109]
              [0.88 242 236 161]
              [1.00 243 252 209]]

   :rocket   [[0.00   3   5  18]
              [0.13  42  16  57]
              [0.25  98  22  78]
              [0.38 150  36  70]
              [0.50 196  63  54]
              [0.63 226 107  47]
              [0.75 241 162  68]
              [0.88 245 210 124]
              [1.00 246 245 198]]})

;; --- LUT generation ---
;; Pre-compute 256-entry lookup tables for O(1) per-pixel color access.

(def ^:private lut-size 256)

(defn- lerp ^double [^double a ^double b ^double t]
  (+ a (* (- b a) t)))

(defn- build-lut
  "Build a Color[256] lookup table from colormap control points."
  ^"[Ljavafx.scene.paint.Color;" [control-points]
  (let [lut (make-array Color lut-size)
        pts (vec control-points)
        n-pts (count pts)]
    (dotimes [i lut-size]
      (let [t (/ (double i) 255.0)
            ;; Find surrounding control points
            [seg-lo seg-hi]
            (loop [j 0]
              (if (>= (inc j) n-pts)
                [(pts (dec n-pts)) (pts (dec n-pts))]
                (let [p-hi (pts (inc j))]
                  (if (>= (double (p-hi 0)) t)
                    [(pts j) p-hi]
                    (recur (inc j))))))
            t0 (double (seg-lo 0))
            t1 (double (seg-hi 0))
            seg-t (if (== t0 t1) 0.0 (/ (- t t0) (- t1 t0)))
            r (int (Math/round (lerp (double (seg-lo 1)) (double (seg-hi 1)) seg-t)))
            g (int (Math/round (lerp (double (seg-lo 2)) (double (seg-hi 2)) seg-t)))
            b (int (Math/round (lerp (double (seg-lo 3)) (double (seg-hi 3)) seg-t)))]
        (aset lut i (Color/rgb (max 0 (min 255 r))
                               (max 0 (min 255 g))
                               (max 0 (min 255 b))))))
    lut))

;; Pre-build all LUTs at namespace load time
(def ^:private luts
  (into {} (map (fn [[k pts]] [k (build-lut pts)])) colormaps))

;; --- Active colormap ---

(def active-colormap
  "Atom holding the current colormap keyword. Default :viridis."
  (atom :viridis))

(def available-colormaps
  "Set of available colormap keywords."
  (set (keys colormaps)))

(defn set-colormap!
  "Switch the active colormap. Must be one of available-colormaps."
  [k]
  (when (contains? available-colormaps k)
    (reset! active-colormap k)))

;; --- Amplitude color mapping ---

(defn amplitude->color
  "Map a normalized amplitude value [0.0, 1.0] to a Color using the active colormap LUT.
  O(1) array lookup — called ~5280 times/sec."
  ^Color [^double norm]
  (let [lut ^"[Ljavafx.scene.paint.Color;" (luts @active-colormap)
        idx (max 0 (min 255 (int (* norm 255.0))))]
    (aget lut idx)))
