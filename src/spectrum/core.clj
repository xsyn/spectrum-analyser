(ns spectrum.core
  (:gen-class))

(defn -main [& _args]
  (println "Spectrum Analyser starting...")
  (println "Available audio devices:")
  (doseq [d ((requiring-resolve 'spectrum.audio.device/list-input-devices))]
    (println " -" (:name d))))
