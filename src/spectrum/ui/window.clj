(ns spectrum.ui.window
  (:require [cljfx.api :as fx]
            [spectrum.ui.palette :as palette])
  (:import [javafx.scene.canvas Canvas]
           [javafx.scene.layout Region]
           [javafx.application Platform]
           [javafx.beans.value ChangeListener]
           [javafx.scene.input KeyEvent KeyCode]))

;; --- Default canvas dimensions (used as initial Stage size) ---

(def canvas-w
  "Default width: 88 keys * 10px per bar."
  880)

(def canvas-h
  "Default height for each canvas."
  200)

(def wave-h
  "Default height for waveform canvas."
  100)

(def loudness-h
  "Default height for loudness meter."
  40)

;; --- Module visibility state ---

(def module-visibility
  "Atom of map: module keyword -> boolean. Controls which modules are shown."
  (atom {:spectrum    true
         :waveform    true
         :spectrogram true
         :loudness    true}))

(defn toggle-module!
  "Toggle a module's visibility."
  [module-key]
  (swap! module-visibility update module-key not))

;; --- Canvas reference atoms ---
;; Populated by :draw callbacks once the Canvas nodes are added to the scene.
;; The AnimationTimer reads these to get canvas refs for drawing.

(def bar-canvas-atom
  "Holds the bar chart Canvas ref after the :draw callback fires."
  (atom nil))

(def spec-canvas-atom
  "Holds the spectrogram Canvas ref after the :draw callback fires."
  (atom nil))

(def wave-canvas-atom
  "Holds the waveform Canvas ref after the :draw callback fires."
  (atom nil))

(def loudness-canvas-atom
  "Holds the loudness meter Canvas ref after the :draw callback fires."
  (atom nil))

;; --- Resize support ---

(defn- setup-canvas-resize!
  "Schedule canvas-to-parent size binding on the next FX pulse."
  [^Canvas canvas]
  (Platform/runLater
    (fn []
      (when-let [parent (.getParent canvas)]
        (let [^Region p parent]
          (.setWidth canvas (.getWidth p))
          (.setHeight canvas (.getHeight p))
          (.addListener (.widthProperty p)
            (reify ChangeListener
              (changed [_ _ _ new-w]
                (.setWidth canvas (double new-w)))))
          (.addListener (.heightProperty p)
            (reify ChangeListener
              (changed [_ _ _ new-h]
                (.setHeight canvas (double new-h))))))))))

;; --- Keyboard handling ---

(def ^:private colormap-cycle
  "Ordered list for cycling through colormaps with C key."
  [:viridis :magma :inferno :plasma :rocket :crest :m8])

(defn- next-colormap []
  (let [current @palette/active-colormap
        idx (.indexOf colormap-cycle current)
        next-idx (mod (inc (if (neg? idx) 0 idx)) (count colormap-cycle))]
    (palette/set-colormap! (nth colormap-cycle next-idx))
    (println (str "Colormap: " (name @palette/active-colormap)))))

(defn- handle-key [^KeyEvent event]
  (let [code (.getCode event)]
    (condp = code
      KeyCode/DIGIT1 (do (toggle-module! :spectrum)    (println (str "Spectrum: "    (if (:spectrum @module-visibility) "ON" "OFF"))))
      KeyCode/DIGIT2 (do (toggle-module! :waveform)    (println (str "Waveform: "    (if (:waveform @module-visibility) "ON" "OFF"))))
      KeyCode/DIGIT3 (do (toggle-module! :spectrogram) (println (str "Spectrogram: " (if (:spectrogram @module-visibility) "ON" "OFF"))))
      KeyCode/DIGIT4 (do (toggle-module! :loudness)    (println (str "Loudness: "    (if (:loudness @module-visibility) "ON" "OFF"))))
      KeyCode/C       (next-colormap)
      nil)))

;; --- cljfx component ---

(defn root-view
  "Root cljfx component: vertical box with title, spectrum bar chart,
  waveform display, scrolling spectrogram, and loudness meter.
  Keyboard: 1-4 toggle modules, C cycles colormap."
  [_]
  (let [vis @module-visibility]
    {:fx/type :v-box
     :spacing 4
     :padding {:top 8 :right 8 :bottom 8 :left 8}
     :style "-fx-background-color: black;"
     :children
     (into
       [{:fx/type :label
         :text "SPECTRUM ANALYSER"
         :style "-fx-text-fill: #00FF41; -fx-font-family: Monospaced; -fx-font-size: 12;"}]
       (concat
         ;; Spectrum bar chart
         (when (:spectrum vis)
           [{:fx/type :pane
             :v-box/vgrow :always
             :children
             [{:fx/type :canvas
               :width canvas-w
               :height canvas-h
               :draw (fn [^Canvas c]
                       (reset! bar-canvas-atom c)
                       (setup-canvas-resize! c))}]}])
         ;; Waveform display
         (when (:waveform vis)
           [{:fx/type :pane
             :v-box/vgrow :sometimes
             :min-height wave-h
             :pref-height wave-h
             :children
             [{:fx/type :canvas
               :width canvas-w
               :height wave-h
               :draw (fn [^Canvas c]
                       (reset! wave-canvas-atom c)
                       (setup-canvas-resize! c))}]}])
         ;; Scrolling spectrogram
         (when (:spectrogram vis)
           [{:fx/type :pane
             :v-box/vgrow :always
             :children
             [{:fx/type :canvas
               :width canvas-w
               :height canvas-h
               :draw (fn [^Canvas c]
                       (reset! spec-canvas-atom c)
                       (setup-canvas-resize! c))}]}])
         ;; Loudness meter
         (when (:loudness vis)
           [{:fx/type :pane
             :v-box/vgrow :never
             :min-height loudness-h
             :pref-height loudness-h
             :max-height loudness-h
             :children
             [{:fx/type :canvas
               :width canvas-w
               :height loudness-h
               :draw (fn [^Canvas c]
                       (reset! loudness-canvas-atom c)
                       (setup-canvas-resize! c))}]}])
         ;; Help hint at bottom
         [{:fx/type :label
           :text "[1-4] toggle modules  [C] cycle colormap"
           :style "-fx-text-fill: #505050; -fx-font-family: Monospaced; -fx-font-size: 9;"}]))}))

;; --- Window lifecycle ---

(defn open-window!
  "Create and mount the cljfx renderer to display the spectrum analyser window.
  Returns the renderer. Registers key handler for module toggling."
  []
  (let [state-atom (atom {:fx/type :stage
                          :showing true
                          :title "Spectrum Analyser"
                          :width (+ canvas-w 16)
                          :height (+ (* 2 canvas-h) wave-h loudness-h 100)
                          :scene {:fx/type :scene
                                  :on-key-pressed {:event/type :key-pressed}
                                  :root {:fx/type root-view}}})
        renderer (fx/create-renderer
                   :middleware (fx/wrap-map-desc
                                 (fn [state]
                                   state))
                   :opts {:fx.opt/type->lifecycle
                          #(or (fx/keyword->lifecycle %)
                               (fx/fn->lifecycle %))
                          :fx.opt/map-event-handler
                          (fn [event]
                            (when-let [^KeyEvent fx-event (:fx/event event)]
                              (handle-key fx-event)))})]
    (fx/mount-renderer state-atom renderer)
    renderer))
