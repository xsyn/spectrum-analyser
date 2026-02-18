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

;; Pre-allocate Hann window — computed once, reused every buffer.
(def ^:private hann-win
  (fft/hann-window fft/fft-size))

(defn- process-audio!
  "Audio callback: apply window, FFT, dB, key mapping, update atom.
  Called on the audio capture thread (~93 Hz). Must not allocate persistent collections."
  [^floats samples]
  (when (= (alength samples) fft/fft-size)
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
  (println "Spectrum Analyser: stopped"))
