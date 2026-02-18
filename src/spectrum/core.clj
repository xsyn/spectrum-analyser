(ns spectrum.core
  (:require [spectrum.state :as state]
            [spectrum.audio.device :as device])
  (:gen-class))

(defn -main [& _args]
  (println "Spectrum Analyser")
  (println "Available audio input devices:")
  (doseq [d (device/list-input-devices)]
    (println (str "  - " (:name d))))
  (println "")
  (println "Start pipeline with: (spectrum.state/start!)")
  (println "Read state with:     (deref spectrum.state/spectrum-state)")
  (println "Stop with:           (spectrum.state/stop!)")
  ;; Keep JVM alive for REPL use
  (println "REPL ready."))
