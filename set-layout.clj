#!/usr/bin/env bb

(require '[babashka.process :refer [shell sh]])

(def models {:wide "DELL U3419W"
             :laptop "0x573D"
             :vert "LG HDR 4K"})

(defn right [layout]
  (+ (:left layout) (/ (:res-x layout) (:scale layout))))

(defn bottom [layout]
  (+ (:top layout) (/ (:res-y layout) (:scale layout))))

(def vert-layout {:model (:vert models)
                  :left 0 :top 0
                  :res-x 2560
                  :res-y 1440
                  :scale 1.5})

(def wide-pad 100)
(def wide-res-y 1440)
(def wide-layout {:model (:wide models)
                  :left (bottom vert-layout) ;; vert is rotated 90!
                  :top (/ (right vert-layout) 3) ;; vert is rotated 90!
                  :res-x 3440
                  :res-y wide-res-y
                  :scale 1.0})

(def laptop-res-y 1080)
(def laptop-layout {:model (:laptop models)
                    :left (right wide-layout)
                    :top (/ (right vert-layout) 2) ;; vert is rotated 90!
                    :res-x 1920
                    :res-y laptop-res-y
                    :scale 1.1})

(defn num-to-arg [num]
  (-> num
      clojure.math/round
      str))

(defn sway-output [display arg-str]
  ;; Set sway output
  (println (str/join " " ["swaymsg" "output" display arg-str]))
  (shell (str/join " " ["swaymsg" "output" display arg-str])))

;; DO THE CONFIGURING
(let [displays (-> (sh ["swaymsg" "-t" "get_outputs"]) :out json/parse-string)
      get-name (fn [model] (get (->> displays
                                     (filter #(= model (get % "model")))
                                     first)
                                "name"))]
  (if (= (set (map #(get % "model") displays)) (set (vals models)))
    (do
      (println "Home desk setup found -- setting default orientations")
      ;; reset rotation
      (sway-output (get-name (:vert models)) "transform normal")
      (sway-output (get-name (:vert models)) "transform 90 anticlockwise")
      (doseq [conf [vert-layout wide-layout laptop-layout]]
        (println "handling " conf)
        (if (:disabled conf)
          (sway-output (-> conf :model get-name) "disable")
          (sway-output (-> conf :model get-name)
                       (str/join ["pos " (-> conf :left num-to-arg) " " (-> conf :top num-to-arg) " "
                                  "res " (-> conf :res-x num-to-arg) "x" (-> conf :res-y num-to-arg) " "
                                  "scale " (-> conf :scale str)])))))
    (do
      (println "Not on home desk setup -- resetting scale and position of laptopoop")
      (sway-output (:laptop models) "enable")
      (sway-output (:laptop models)
                   (str/join ["pos 0 0 "
                              "res "
                              (-> laptop-layout :res-x num-to-arg)
                              "x"
                              (-> laptop-layout :res-y num-to-arg)
                              " scale 1"])))))
