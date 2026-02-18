(ns spectrum.analysis.mapping-test
  (:require [clojure.test :refer [deftest is testing run-tests]]
            [spectrum.analysis.mapping :as mapping]
            [spectrum.analysis.fft :as fft]))

(deftest key-frequencies-test
  (testing "88 piano key center frequencies"
    (is (= 88 (alength mapping/key-frequencies))))
  (testing "A0 = 27.5 Hz (key 0)"
    (is (< (Math/abs (- (aget mapping/key-frequencies 0) 27.5)) 0.1)))
  (testing "A4 = 440 Hz (key 48)"
    (is (< (Math/abs (- (aget mapping/key-frequencies 48) 440.0)) 0.1)))
  (testing "C8 = 4186 Hz (key 87)"
    (is (< (Math/abs (- (aget mapping/key-frequencies 87) 4186.0)) 2.0))))

(deftest key-boundaries-test
  (testing "89 boundary values (one more than 88 keys)"
    (is (= 89 (alength mapping/key-boundaries))))
  (testing "Lower boundary is below A0"
    (is (< (aget mapping/key-boundaries 0) 27.5)))
  (testing "Upper boundary is above C8"
    (is (> (aget mapping/key-boundaries 88) 4186.0)))
  (testing "Boundaries are strictly ascending"
    (let [bounds mapping/key-boundaries
          n (alength bounds)]
      (is (every? true?
                  (for [i (range (dec n))]
                    (< (aget bounds i) (aget bounds (inc i)))))))))

(deftest freq->key-index-test
  (testing "440 Hz -> key 48 (A4)"
    (is (= 48 (mapping/freq->key-index 440.0))))
  (testing "27.5 Hz -> key 0 (A0)"
    (is (= 0 (mapping/freq->key-index 27.5))))
  (testing "4186 Hz -> key 87 (C8)"
    (is (= 87 (mapping/freq->key-index 4186.0))))
  (testing "Below range -> -1"
    (is (= -1 (mapping/freq->key-index 20.0))))
  (testing "Above range -> -1"
    (is (= -1 (mapping/freq->key-index 5000.0)))))

(deftest fft-bins->key-amplitudes-test
  (testing "Returns float[88]"
    (let [db-mags (double-array (/ fft/fft-size 2) -60.0)
          result (mapping/fft-bins->key-amplitudes db-mags 44100.0)]
      (is (instance? (Class/forName "[F") result))
      (is (= 88 (alength result)))))
  (testing "Bin ~41 (440 Hz at 44100/4096) maps to key 48 (A4)"
    (let [db-mags (double-array (/ fft/fft-size 2) -120.0)
          _ (aset db-mags 41 0.0)    ; strong signal at bin 41 ~= 440 Hz
          result (mapping/fft-bins->key-amplitudes db-mags 44100.0)]
      (is (= 0.0 (float (aget result 48)))
          (str "Key 48 should have 0.0 dB from bin 41, got: " (aget result 48)))))
  (testing "Keys outside FFT bin coverage get db-floor"
    ;; A0 at 27.5 Hz is below bin 3 (32 Hz at 44100/4096), may have no bins
    (let [db-mags (double-array (/ fft/fft-size 2) -120.0)
          result (mapping/fft-bins->key-amplitudes db-mags 44100.0)]
      ;; All results should be >= db-floor (no -Infinity)
      (is (every? #(>= % fft/db-floor)
                  (map #(aget result %) (range 88)))))))

(run-tests)
