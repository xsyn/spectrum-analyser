(ns spectrum.analysis.fft
  (:import [org.apache.commons.math3.transform FastFourierTransformer TransformType DftNormalization]
           [org.apache.commons.math3.complex Complex]))

(def fft-size
  "FFT window size in samples. Must be power of 2.
  4096 at 44100 Hz gives ~10.8 Hz frequency resolution — sufficient to resolve piano keys."
  4096)

(def db-floor
  "Minimum dB value — prevents -Infinity from silent bins."
  -120.0)

(defn hann-window
  "Returns a double[] of n Hann window coefficients.
  Formula: w(k) = 0.5 * (1 - cos(2π*k / (N-1)))"
  ^doubles [^long n]
  (let [out (double-array n)]
    (dotimes [k n]
      (aset out k (double (* 0.5 (- 1.0 (Math/cos (/ (* 2.0 Math/PI k) (dec n))))))))
    out))

(defn apply-window
  "Multiply float[] samples element-wise by double[] window coefficients.
  Returns double[] of length (min (alength samples) (alength window))."
  ^doubles [^floats samples ^doubles window]
  (let [n (min (alength samples) (alength window))
        out (double-array n)]
    (dotimes [i n]
      (aset out i (double (* (aget samples i) (aget window i)))))
    out))

(defn compute-fft
  "Compute magnitude spectrum of double[] windowed-samples using FFT.
  Input must be exactly fft-size samples.
  Returns double[] of fft-size/2 magnitude values (positive frequency bins only)."
  ^doubles [^doubles windowed-samples]
  (let [transformer (FastFourierTransformer. DftNormalization/STANDARD)
        ^"[Lorg.apache.commons.math3.complex.Complex;" complex-result
        (.transform transformer windowed-samples TransformType/FORWARD)
        n-bins (/ (alength windowed-samples) 2)
        mags (double-array n-bins)]
    (dotimes [i n-bins]
      (let [^Complex c (aget complex-result i)
            re (.getReal c)
            im (.getImaginary c)]
        (aset mags i (double (Math/sqrt (+ (* re re) (* im im)))))))
    mags))

(defn magnitudes->db
  "Convert double[] magnitude values to dB scale.
  Formula: 20 * log10(magnitude), clamped to [db-floor, +inf].
  Returns double[] of same length."
  ^doubles [^doubles magnitudes]
  (let [n (alength magnitudes)
        out (double-array n)]
    (dotimes [i n]
      (let [m (aget magnitudes i)
            db (double (* 20.0 (Math/log10 (max m 1e-10))))]
        (aset out i (double (max db-floor db)))))
    out))
