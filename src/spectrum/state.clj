(ns spectrum.state
  (:require [spectrum.audio.capture :as capture]
            [spectrum.audio.device :as device]
            [spectrum.analysis.fft :as fft]
            [spectrum.analysis.mapping :as mapping]))

(def spectrum-state
  "Atom holding float[88] of dB amplitudes per piano key (A0-C8).
  Updated on every audio buffer (~93 times/sec at 44100 Hz / 4096 samples).
  Read by GUI thread at 30 fps."
  (atom (float-array 88 (float fft/db-floor))))

(def waveform-state
  "Atom holding the most recent float[] of raw PCM samples [-1.0, 1.0].
  Updated on every audio buffer (~93 times/sec). Read by GUI at 30 fps."
  (atom (float-array fft/fft-size (float 0.0))))

(def peak-state
  "Atom holding {:peak double :rms double} for loudness display.
  Updated on every audio buffer."
  (atom {:peak 0.0 :rms 0.0}))

;; Pre-allocate Hann window — computed once, reused every buffer.
(def ^:private hann-win
  (fft/hann-window fft/fft-size))

(defn- compute-peak-rms
  "Compute peak absolute value and RMS from float[] samples."
  [^floats samples]
  (let [n (alength samples)]
    (loop [i 0 peak 0.0 sum-sq 0.0]
      (if (>= i n)
        {:peak peak :rms (Math/sqrt (/ sum-sq (max 1 n)))}
        (let [s (double (Math/abs (double (aget samples i))))]
          (recur (inc i)
                 (max peak s)
                 (+ sum-sq (* s s))))))))

(defn- process-audio!
  "Audio callback: apply window, FFT, dB, key mapping, update atoms.
  Also stores raw PCM for waveform and computes peak/RMS for loudness.
  Called on the audio capture thread (~93 Hz)."
  [^floats samples]
  (when (= (alength samples) fft/fft-size)
    ;; Store raw PCM for waveform display
    (reset! waveform-state samples)
    ;; Compute peak/RMS for loudness meter
    (reset! peak-state (compute-peak-rms samples))
    ;; FFT pipeline
    (let [windowed (fft/apply-window samples hann-win)
          mags (fft/compute-fft windowed)
          db-mags (fft/magnitudes->db mags)
          key-amps (mapping/fft-bins->key-amplitudes db-mags)]
      (reset! spectrum-state key-amps))))

(defn start!
  "Start the audio capture and analysis pipeline.
  Auto-selects M8 device if found; falls back to first available input.
  Returns the device name selected, or throws if no input devices found."
  []
  (let [dev (device/select-device)]
    (when (nil? dev)
      (throw (ex-info "No audio input devices found" {})))
    (capture/start-capture! dev process-audio!)
    (println (str "Spectrum Analyser: capturing from \"" (:name dev) "\""))
    (:name dev)))

(defn stop!
  "Stop the audio capture and reset state to silence."
  []
  (capture/stop-capture!)
  (reset! spectrum-state (float-array 88 (float fft/db-floor)))
  (reset! waveform-state (float-array fft/fft-size (float 0.0)))
  (reset! peak-state {:peak 0.0 :rms 0.0})
  (println "Spectrum Analyser: stopped"))
