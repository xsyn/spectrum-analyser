(ns spectrum.ui.window
  (:require [cljfx.api :as fx])
  (:import [javafx.scene.canvas Canvas]))

;; --- Canvas dimension constants ---

(def canvas-w
  "Width of each canvas: 88 keys * 10px per bar."
  880)

(def canvas-h
  "Height of each canvas."
  200)

;; --- Canvas reference atoms ---
;; Populated by :draw callbacks once the Canvas nodes are added to the scene.
;; The AnimationTimer (Plan 02-02) reads these to get canvas refs for drawing.

(def bar-canvas-atom
  "Holds the bar chart Canvas ref after the :draw callback fires."
  (atom nil))

(def spec-canvas-atom
  "Holds the spectrogram Canvas ref after the :draw callback fires."
  (atom nil))

;; --- cljfx component ---

(defn root-view
  "Root cljfx component: a vertical box with M8-style title and two stacked canvases.
  The :draw callbacks capture canvas refs into atoms for the renderer to use."
  [_]
  {:fx/type :v-box
   :spacing 4
   :padding {:top 8 :right 8 :bottom 8 :left 8}
   :style "-fx-background-color: black;"
   :children
   [{:fx/type :label
     :text "SPECTRUM ANALYSER"
     :style "-fx-text-fill: #00FF41; -fx-font-family: Monospaced; -fx-font-size: 12;"}
    {:fx/type :canvas
     :width canvas-w
     :height canvas-h
     :draw (fn [^Canvas c] (reset! bar-canvas-atom c))}
    {:fx/type :canvas
     :width canvas-w
     :height canvas-h
     :draw (fn [^Canvas c] (reset! spec-canvas-atom c))}]})

;; --- Window lifecycle ---

(defn open-window!
  "Create and mount the cljfx renderer to display the spectrum analyser window.
  Returns the renderer — callers should retain it for cleanup (Phase 3).
  Do NOT call from a non-JavaFX thread without initialising the platform first."
  []
  (let [renderer (fx/create-renderer
                   :opts {:fx.opt/type->lifecycle
                          #(or (fx/keyword->lifecycle %)
                               (fx/fn->lifecycle %))})]
    (fx/mount-renderer
      (atom {:fx/type :stage
             :showing true
             :title "Spectrum Analyser"
             :width (+ canvas-w 16)           ; account for padding
             :height (+ (* 2 canvas-h) 60)    ; two canvases + label + padding + spacing
             :scene {:fx/type :scene
                     :root {:fx/type root-view}}})
      renderer)
    renderer))
