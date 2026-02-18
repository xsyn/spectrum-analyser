(ns spectrum.analysis.mapping
  (:require [spectrum.analysis.fft :as fft]))

(def key-frequencies
  "double[] of 88 piano key center frequencies in Hz.
  Key 0 = A0 (27.5 Hz), key 48 = A4 (440 Hz), key 87 = C8 (4186 Hz).
  Formula: f(n) = 440 * 2^((n - 48) / 12)"
  (let [out (double-array 88)]
    (dotimes [n 88]
      (aset out n (double (* 440.0 (Math/pow 2.0 (/ (- n 48) 12.0))))))
    out))

(def key-boundaries
  "double[] of 89 frequency boundaries around the 88 piano keys.
  boundaries[0] = half-semitone below A0
  boundaries[k] = geometric mean of key[k-1] and key[k] frequencies, for k in 1..87
  boundaries[88] = half-semitone above C8"
  (let [out (double-array 89)
        half-semitone (Math/pow 2.0 (/ 1.0 24.0))]
    (aset out 0 (double (/ (aget key-frequencies 0) half-semitone)))
    (dotimes [k 87]
      (aset out (inc k) (double (Math/sqrt (* (aget key-frequencies k)
                                              (aget key-frequencies (inc k)))))))
    (aset out 88 (double (* (aget key-frequencies 87) half-semitone)))
    out))

(defn freq->key-index
  "Returns 0-indexed piano key (0-87) for a given frequency in Hz.
  Returns -1 if the frequency is outside the piano range (A0-C8)."
  ^long [^double freq-hz]
  (if (or (< freq-hz (aget key-boundaries 0))
          (>= freq-hz (aget key-boundaries 88)))
    -1
    (loop [lo 0 hi 87]
      (if (= lo hi)
        lo
        (let [mid (quot (+ lo hi) 2)]
          (if (< freq-hz (aget key-boundaries (inc mid)))
            (recur lo mid)
            (recur (inc mid) hi)))))))

(defn- make-bin-key-map
  "Precompute int[] mapping FFT bin index -> piano key index (-1 if out of range).
  Called once at namespace load time."
  ^ints [^long n-bins ^double sample-rate]
  (let [out (int-array n-bins -1)
        bin-hz (double (/ sample-rate fft/fft-size))]
    (dotimes [bin n-bins]
      (let [f (double (* bin bin-hz))]
        (aset out bin (int (freq->key-index f)))))
    out))

;; Precomputed at 44100 Hz. If a different sample rate is used, rebuild via make-bin-key-map.
(def ^:private default-bin-key-map
  (make-bin-key-map (/ fft/fft-size 2) 44100.0))

(defn fft-bins->key-amplitudes
  "Map double[] dB magnitude bins to float[88] piano key amplitudes.
  Each key receives the maximum dB value of all FFT bins in its frequency band.
  Keys with no FFT bins in range get fft/db-floor.
  Returns float[88] for memory efficiency."
  (^floats [^doubles db-magnitudes]
   (fft-bins->key-amplitudes db-magnitudes 44100.0))
  (^floats [^doubles db-magnitudes ^double sample-rate]
   (let [n-bins (alength db-magnitudes)
         bin-key-map (if (= sample-rate 44100.0)
                       default-bin-key-map
                       (make-bin-key-map n-bins sample-rate))
         out (float-array 88 (float fft/db-floor))]
     (dotimes [bin n-bins]
       (let [key-idx (aget bin-key-map bin)]
         (when (>= key-idx 0)
           (let [db (aget db-magnitudes bin)]
             (when (> db (aget out key-idx))
               (aset out key-idx (float db)))))))
     out)))
