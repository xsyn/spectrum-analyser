# Stack Research

**Domain:** Real-time audio spectrum analyser (Clojure/JVM desktop)
**Researched:** 2026-02-18
**Confidence:** MEDIUM (training data — verify versions before committing)

## Recommended Stack

### Core Technologies

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| Clojure | 1.12+ | Application language | User requirement. Excellent Java interop for audio/GUI. Immutable data model simplifies concurrent audio/GUI pipelines |
| Java (JDK) | 21+ LTS | Runtime | Long-term support, good macOS support, required for javax.sound and JavaFX |
| deps.edn / tools.build | — | Build system | Modern Clojure standard. Simpler than Leiningen for new projects |
| JavaFX | 21+ (via OpenJFX) | GUI framework | Best JVM GUI option for custom rendering. Canvas API for pixel graphics. Hardware-accelerated |

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| javax.sound.sampled | (JDK built-in) | Audio capture | Core audio input — TargetDataLine for real-time capture from USB audio devices |
| org.apache.commons/commons-math3 | 3.6.1 | FFT computation | FastFourierTransformer — well-tested, performant FFT. No native dependencies |
| cljfx | 1.9+ | Clojure wrapper for JavaFX | Declarative, React-like JavaFX wrapper. Functional approach fits Clojure idioms |
| org.jtransforms/jtransforms | 3.1 | Alternative FFT | Higher-performance FFT if commons-math3 is too slow. Optimized for JVM |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| nREPL + CIDER/Calva | Interactive development | REPL-driven development essential for iterating on visual/audio code |
| VisualVM / async-profiler | Performance profiling | Monitor GC pauses, thread contention in audio pipeline |
| deps.edn aliases | Dev/test profiles | Separate dev dependencies from production |

## Installation

```clojure
;; deps.edn
{:deps {org.clojure/clojure {:mvn/version "1.12.0"}
        cljfx/cljfx {:mvn/version "1.9.2"}
        org.openjfx/javafx-controls {:mvn/version "21.0.2"}
        org.openjfx/javafx-graphics {:mvn/version "21.0.2"}
        org.apache.commons/commons-math3 {:mvn/version "3.6.1"}}

 :aliases
 {:dev {:extra-deps {nrepl/nrepl {:mvn/version "1.1.1"}
                     cider/cider-nrepl {:mvn/version "0.47.1"}}}}}
```

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| cljfx (JavaFX) | Quil (Processing) | If you want simpler 2D graphics and don't need UI widgets. Quil is great for creative coding but lacks proper UI controls (device picker dropdown) |
| cljfx (JavaFX) | Swing (seesaw) | If you want maximum JVM compatibility. Swing is older but universal. Lacks hardware acceleration for smooth rendering |
| commons-math3 FFT | JTransforms | If FFT performance is a bottleneck. JTransforms is more optimized but larger dependency |
| commons-math3 FFT | Pure Clojure FFT | Never for real-time — too slow without JVM optimizations |
| JavaFX Canvas | OpenGL (LWJGL) | If pixel rendering performance is insufficient with Canvas. Much more complex setup |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| Leiningen | Slower startup, older build approach | deps.edn + tools.build |
| AWT directly | Low-level, no hardware acceleration, poor macOS rendering | JavaFX via cljfx |
| TarsosDSP | Audio processing library — heavyweight, pulls in more than needed | javax.sound.sampled directly (simpler, fewer dependencies) |
| Overtone | Full audio synthesis environment — massive overkill for analysis only | javax.sound.sampled for capture only |
| core.async for audio pipeline | Channel overhead adds latency in tight audio loops | Java arrays + atom/agent for audio buffer handoff |

## Stack Patterns by Variant

**If rendering performance is insufficient with JavaFX Canvas:**
- Use Quil (Processing wrapper) for the visualization layer only
- Because Processing is optimized for real-time 2D graphics

**If audio capture has issues on macOS:**
- Use JNI bindings to CoreAudio via a thin native wrapper
- Because javax.sound.sampled has occasional macOS quirks with USB audio devices

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| Clojure 1.12 | JDK 21+ | Requires Java 8+ but 21 LTS recommended |
| cljfx 1.9 | OpenJFX 21+ | Must match JavaFX version to JDK version |
| OpenJFX 21 | JDK 21 | JavaFX is modular since Java 11 — need explicit dependency |

## Sources

- Training data knowledge of Clojure ecosystem (MEDIUM confidence)
- javax.sound.sampled is stable JDK API (HIGH confidence)
- JavaFX/cljfx ecosystem knowledge (MEDIUM confidence)
- commons-math3 FFT API (HIGH confidence — well-established library)

---
*Stack research for: Clojure desktop audio spectrum analyser*
*Researched: 2026-02-18*
