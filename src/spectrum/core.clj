(ns spectrum.core
  (:require [spectrum.state :as state]
            [spectrum.audio.device :as device]
            [spectrum.ui.window :as window]
            [spectrum.ui.renderer :as renderer])
  (:import [javafx.application Platform])
  (:gen-class))

;; --- Application state ---

(def ^:private render-timer
  "Holds the running AnimationTimer so shutdown! can stop it."
  (atom nil))

;; --- Lifecycle functions ---

(defn launch!
  "Launch the Spectrum Analyser: open window, start renderer, start audio capture.
  Safe to call from REPL. Returns the selected audio device name."
  []
  (let [_renderer (window/open-window!)]
    ;; Brief delay for canvas :draw callbacks to fire and populate atoms
    (Thread/sleep 500)
    ;; AnimationTimer.start() must be called on the FX Application Thread
    (Platform/runLater
      (fn []
        (let [timer (renderer/start-render-loop!)]
          (reset! render-timer timer))))
    (state/start!)))

(defn shutdown!
  "Stop audio capture and render loop."
  []
  (state/stop!)
  (when-let [timer @render-timer]
    (Platform/runLater
      (fn []
        (renderer/stop-render-loop! timer)))
    (reset! render-timer nil)))

;; --- Entry point ---

(defn -main [& _args]
  (println "Spectrum Analyser — launching...")
  (println "Available audio input devices:")
  (doseq [d (device/list-input-devices)]
    (println (str "  - " (:name d))))
  (println "")
  (try
    (launch!)
    (println "Spectrum Analyser running. Close window or call (spectrum.core/shutdown!) to stop.")
    (catch Exception e
      (println (str "Error launching: " (.getMessage e)))
      (shutdown!))))
