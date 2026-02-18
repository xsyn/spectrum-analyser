(ns spectrum.audio.device
  (:import [javax.sound.sampled AudioSystem Mixer$Info TargetDataLine
            AudioFormat DataLine$Info]))

(defn- target-data-line? [^Mixer$Info info]
  (try
    (let [mixer (AudioSystem/getMixer info)
          fmt (AudioFormat. 44100.0 16 1 true true)
          dl-info (DataLine$Info. TargetDataLine fmt)]
      (.isLineSupported mixer dl-info))
    (catch Exception _ false)))

(defn list-input-devices
  "Returns a seq of maps {:name str :description str :info Mixer$Info} for all audio input devices."
  []
  (->> (AudioSystem/getMixerInfo)
       (filter target-data-line?)
       (map (fn [^Mixer$Info info]
              {:name (.getName info)
               :description (.getDescription info)
               :info info}))))

(defn find-m8-device
  "Returns the first device whose name contains 'M8' (case-insensitive), or nil."
  []
  (->> (list-input-devices)
       (filter #(re-find #"(?i)m8" (:name %)))
       first))

(defn prompt-device-selection
  "Print a numbered list of available input devices and read a selection from stdin.
  Returns the chosen device map, or nil if no devices exist.
  Used as the fallback picker when M8 is not auto-detected (AUDIO-01, AUDIO-03)."
  []
  (let [devices (vec (list-input-devices))]
    (if (empty? devices)
      (do (println "No audio input devices found.") nil)
      (do
        (println "Select an audio input device:")
        (dorun (map-indexed (fn [i d]
                              (println (str "  [" i "] " (:name d))))
                            devices))
        (print "Enter device number: ")
        (flush)
        (let [input (read-line)
              idx   (try (Integer/parseInt (clojure.string/trim input))
                         (catch NumberFormatException _ -1))]
          (if (and (>= idx 0) (< idx (count devices)))
            (nth devices idx)
            (do (println "Invalid selection. Using device 0.")
                (first devices))))))))

(defn select-device
  "Auto-selects M8 if present. If not found, falls back to prompt-device-selection,
  which prints a numbered list and reads the user's choice from stdin.
  Returns a device map or nil if no input devices exist."
  []
  (or (find-m8-device)
      (prompt-device-selection)))
