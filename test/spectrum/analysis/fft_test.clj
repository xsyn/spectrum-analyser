(ns spectrum.analysis.fft-test
  (:require [clojure.test :refer [deftest is testing run-tests]]
            [spectrum.analysis.fft :as fft]))

(defn- sine-wave
  "Generate n samples of a sine wave at freq Hz, sample-rate Hz."
  ^floats [freq sample-rate n]
  (let [out (float-array n)]
    (dotimes [i n]
      (aset out i (float (Math/sin (* 2 Math/PI freq i (/ 1.0 sample-rate))))))
    out))

(deftest hann-window-test
  (testing "Hann window length"
    (is (= 4096 (alength (fft/hann-window 4096)))))
  (testing "Hann window endpoints are zero"
    (let [w (fft/hann-window 8)]
      (is (< (Math/abs (aget w 0)) 1e-10))
      (is (< (Math/abs (aget w 7)) 1e-10))))
  (testing "Hann window peak is near 1.0 at center"
    (let [w (fft/hann-window 8)]
      (is (> (aget w 4) 0.9)))))

(deftest fft-peak-accuracy-test
  (testing "440 Hz sine peaks at correct FFT bin"
    (let [samples (sine-wave 440.0 44100.0 fft/fft-size)
          window (fft/hann-window fft/fft-size)
          windowed (fft/apply-window samples window)
          mags (fft/compute-fft windowed)
          peak-bin (first (apply max-key second (map-indexed vector mags)))
          expected-bin (Math/round (double (* 440.0 (/ fft/fft-size 44100.0))))]
      (is (<= (Math/abs (- peak-bin expected-bin)) 1)
          (str "Peak at bin " peak-bin " expected ~" expected-bin)))))

(deftest db-conversion-test
  (testing "Full-scale magnitude → 0 dB"
    (let [mags (double-array [1.0])
          db (fft/magnitudes->db mags)]
      (is (< (Math/abs (aget db 0)) 0.01))))
  (testing "Half-scale magnitude → ~-6 dB"
    (let [mags (double-array [0.5])
          db (fft/magnitudes->db mags)]
      (is (< (Math/abs (+ (aget db 0) 6.021)) 0.1))))
  (testing "Near-silence is clamped to db-floor (no -Infinity)"
    (let [mags (double-array [0.0])
          db (fft/magnitudes->db mags)]
      (is (>= (aget db 0) fft/db-floor))
      (is (not (Double/isInfinite (aget db 0)))))))

(run-tests)
