(ns spectrum.audio.capture
  (:require [spectrum.audio.device :as device])
  (:import [javax.sound.sampled AudioSystem AudioFormat TargetDataLine
            DataLine$Info LineUnavailableException]))

(def ^:private sample-rate 44100.0)
(def ^:private sample-size-bits 16)
(def ^:private channels 1)
(def ^:private buffer-samples 4096)
(def ^:private byte-buffer-size (* buffer-samples 2)) ; 16-bit = 2 bytes/sample

(def capture-state
  "Atom holding {:running? bool :device-name str :line TargetDataLine}"
  (atom {:running? false :device-name nil :line nil}))

(defn- bytes->floats
  "Convert big-endian signed 16-bit PCM bytes to float[] in-place.
  Returns a new float[] — called once per buffer, allocation is intentional."
  ^floats [^bytes buf ^long n-bytes]
  (let [n-samples (quot n-bytes 2)
        out (float-array n-samples)]
    (loop [i 0]
      (when (< i n-samples)
        (let [byte-i (* i 2)
              hi (aget buf byte-i)
              lo (bit-and (aget buf (inc byte-i)) 0xFF)
              sample (short (bit-or (bit-shift-left hi 8) lo))]
          (aset out i (float (/ sample 32768.0))))
        (recur (inc i))))
    out))

(defn- capture-loop
  "Main capture loop. Reads PCM from line, converts to float[], calls callback.
  Runs until :running? is false in capture-state."
  [^TargetDataLine line callback]
  (let [buf (byte-array byte-buffer-size)]
    (loop []
      (when (:running? @capture-state)
        (let [n-read (.read line buf 0 byte-buffer-size)]
          (when (pos? n-read)
            (callback (bytes->floats buf n-read))))
        (recur)))))

(defn start-capture!
  "Open TargetDataLine for the given device and start capturing on a dedicated thread.
  callback: (fn [^floats samples]) called on each buffer (~93 times/sec at 44100/4096).
  Returns the capture thread or throws on device open failure."
  ([callback] (start-capture! (device/select-device) callback))
  ([device-map callback]
   (when (:running? @capture-state)
     (throw (IllegalStateException. "Capture already running. Call stop-capture! first.")))
   (let [fmt (AudioFormat. sample-rate sample-size-bits channels true true)
         dl-info (DataLine$Info. TargetDataLine fmt)
         mixer (AudioSystem/getMixer ^javax.sound.sampled.Mixer$Info (:info device-map))
         ^TargetDataLine line (.getLine mixer dl-info)]
     (.open line fmt byte-buffer-size)
     (.start line)
     (swap! capture-state assoc
            :running? true
            :device-name (:name device-map)
            :line line)
     (doto (Thread. ^Runnable #(capture-loop line callback))
       (.setName "spectrum-audio-capture")
       (.setPriority (dec Thread/MAX_PRIORITY))
       (.setDaemon true)
       .start))))

(defn stop-capture!
  "Stop the capture thread and close the TargetDataLine."
  []
  (let [{:keys [^TargetDataLine line]} @capture-state]
    (swap! capture-state assoc :running? false)
    (when line
      (.stop line)
      (.close line)
      (swap! capture-state assoc :line nil :device-name nil))))
