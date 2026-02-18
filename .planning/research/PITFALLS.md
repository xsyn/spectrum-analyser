# Pitfalls Research

**Domain:** Real-time audio spectrum analyser (Clojure/JVM desktop)
**Researched:** 2026-02-18
**Confidence:** HIGH

## Critical Pitfalls

### Pitfall 1: Low-Frequency Resolution with Small FFT Windows

**What goes wrong:**
The lowest piano keys (A0=27.5Hz, B0=30.9Hz) are only ~1.6Hz apart, but an FFT size of 2048 at 44.1kHz gives ~21.5Hz bin resolution. Multiple keys map to the same bin, making the bottom octave useless.

**Why it happens:**
Developers pick a "standard" FFT size (1024 or 2048) without calculating whether it resolves their target frequencies.

**How to avoid:**
Use FFT size of at least 4096 (bin width ~10.8Hz). For the lowest octave, consider 8192 or overlap-add techniques. Accept the tradeoff: larger FFT = better frequency resolution but more latency.

**Warning signs:**
Bottom octave bars all move together as one blob instead of showing individual notes.

**Phase to address:**
Phase 1 (FFT/analysis setup) — get the math right before building views on top.

---

### Pitfall 2: GC Pauses Causing Audio Dropouts

**What goes wrong:**
JVM garbage collection pauses the audio capture thread for 10-50ms, causing audible clicks or missed samples. Visual display stutters.

**Why it happens:**
Idiomatic Clojure creates many small immutable objects. In a tight audio loop running at 44.1kHz, this creates significant GC pressure.

**How to avoid:**
- Use pre-allocated Java arrays (float[], byte[]) for audio buffers and FFT computation
- Keep Clojure's immutable data structures for state management (atoms), but use mutable arrays for the hot path
- Set JVM flags: `-XX:+UseG1GC -XX:MaxGCPauseMillis=5`
- Audio buffer should be large enough to survive a GC pause (4096+ samples = ~93ms at 44.1kHz)

**Warning signs:**
Periodic stuttering in visualization, audio monitoring glitches, VisualVM showing GC pauses > 10ms.

**Phase to address:**
Phase 1 (audio capture) — establish mutable-array hot path from the start. Retrofitting is painful.

---

### Pitfall 3: Spectral Leakage from Missing Window Function

**What goes wrong:**
FFT assumes the input signal is periodic over the window. Raw audio segments have discontinuities at edges, causing energy to "leak" across frequency bins. Piano key amplitudes appear smeared and inaccurate.

**Why it happens:**
Developers apply FFT directly to raw samples without a window function, or use the wrong window type.

**How to avoid:**
Apply a Hann (Hanning) window before FFT. Hann is the standard choice for spectrum analysis — good frequency resolution with acceptable spectral leakage.

**Warning signs:**
Single tones appear to activate multiple adjacent piano keys with diminishing amplitude (skirt effect). A pure sine wave should light up one key strongly, not spread across several.

**Phase to address:**
Phase 1 (FFT analysis) — windowing must be part of the initial FFT pipeline.

---

### Pitfall 4: javax.sound.sampled Device Enumeration Quirks on macOS

**What goes wrong:**
Java's audio system doesn't always enumerate USB audio devices correctly on macOS. Devices may not appear, or may appear with generic names making M8 auto-detection unreliable.

**Why it happens:**
javax.sound.sampled's macOS implementation has known gaps. USB devices sometimes appear only after being connected post-JVM-startup.

**How to avoid:**
- Enumerate devices at app start AND provide a "refresh" button
- Match M8 by partial name match (case-insensitive "m8" or "dirtywave")
- Fall back gracefully to manual device picker
- Test with actual M8 hardware early (don't defer device testing)

**Warning signs:**
Device list is empty or shows only "default" on macOS. M8 not found despite being connected.

**Phase to address:**
Phase 1 (audio capture + device selection) — test with real hardware immediately.

---

### Pitfall 5: Piano Key Bin Mapping Using Linear Instead of Log Distribution

**What goes wrong:**
Developer maps FFT bins to piano keys linearly. Since piano keys are logarithmically spaced in frequency, the upper keys get hundreds of bins each while the lower keys get fractions of a bin.

**Why it happens:**
Forgetting that musical pitch is logarithmic. Each octave doubles in frequency, so upper octaves span far more FFT bins than lower ones.

**How to avoid:**
For each piano key, calculate its lower and upper frequency bounds on a log scale:
- `f_low = f(n) × 2^(-1/24)` (half a semitone below)
- `f_high = f(n) × 2^(1/24)` (half a semitone above)
- Sum/average all FFT bins within that range

**Warning signs:**
High notes show extreme detail while low notes are crude blocks. Overall display looks unbalanced.

**Phase to address:**
Phase 1 (analysis/mapping) — core math that everything else depends on.

---

### Pitfall 6: Blocking the JavaFX Application Thread

**What goes wrong:**
Audio capture or FFT runs on the JavaFX thread, freezing the UI. Or UI event handlers block waiting for audio operations.

**Why it happens:**
Simpler to prototype everything on one thread. Threading complexity deferred "until later."

**How to avoid:**
From day one: audio capture runs on its own thread, communicates via atom. GUI only reads the atom and renders. Never call blocking audio APIs from the FX thread.

**Warning signs:**
UI becomes unresponsive when audio starts. Window can't be moved/resized during playback.

**Phase to address:**
Phase 1 — threading model must be correct from the start. Retrofitting threading is extremely error-prone.

---

### Pitfall 7: Canvas Rendering Too Slow for Real-Time

**What goes wrong:**
Redrawing 88 bars + a scrolling spectrogram every frame is too slow, causing dropped frames and laggy visualization.

**Why it happens:**
Naive rendering: clear canvas, redraw everything from scratch each frame. For the scrolling view, redrawing the entire history each frame is O(width × height).

**How to avoid:**
- Bar view: Only redraw bars that changed (or accept full redraw — 88 rects is fast)
- Scroll view: Use WritableImage or PixelWriter to shift pixels left by one column, then draw only the new column. Never redraw the full image.
- Consider double-buffering if tearing is visible
- Target 30fps, not 60fps — spectrum analysis doesn't need 60fps for readability

**Warning signs:**
Frame rate drops below 20fps. CPU usage spikes during rendering.

**Phase to address:**
Phase 2 (visualization) — but architect for efficiency from the start.

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| All computation in Clojure (no Java arrays) | Idiomatic, clean code | GC pressure in audio loop | Never for audio hot path |
| Single FFT size (no adjustment) | Simpler implementation | Users can't tune resolution vs latency | MVP only — add control in v1.x |
| Hardcoded color palette | Fast to implement | Can't adapt to user preferences | MVP — fine until users request themes |
| No error recovery on audio disconnect | Simpler flow | App crashes if M8 is unplugged | MVP — add graceful handling in v1.x |

## Performance Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| Creating new arrays each FFT cycle | GC pauses, stuttering | Pre-allocate and reuse buffers | Immediately with real-time audio |
| Rendering full spectrogram each frame | CPU spike, frame drops | Pixel-shift + draw new column only | When scroll view is added |
| Using Clojure sequences in audio loop | Latency spikes, boxing overhead | Use Java primitive arrays | From first audio buffer |
| Large FFT without overlap | Jerky visual updates | Use 50% overlap for smoother updates | Immediately visible |

## UX Pitfalls

| Pitfall | User Impact | Better Approach |
|---------|-------------|-----------------|
| No visual feedback during device detection | User thinks app is frozen | Show "Scanning for audio devices..." with activity indicator |
| Bars too thin for 88 keys | Unreadable on small screens | Group by octave with visual separation; ensure minimum bar width |
| Linear amplitude scale | Quiet sounds invisible | Use dB scale (logarithmic) — matches how humans perceive loudness |
| No key labels | User can't identify notes | Label at least C notes (C1, C2, C3...) and A4 |
| Scrolling too fast/slow | Hard to read patterns | Adjustable scroll speed, or speed matched to musical tempo |

## "Looks Done But Isn't" Checklist

- [ ] **Audio capture:** Works with M8 specifically, not just built-in mic — test with real hardware
- [ ] **FFT accuracy:** A pure sine wave at 440Hz shows A4 as the dominant key, not a spread of keys
- [ ] **Low notes:** A0-B1 show distinct, separate bars (not merged blobs)
- [ ] **dB scaling:** Quiet harmonics are visible, not drowned by the fundamental
- [ ] **Thread safety:** No crashes or visual glitches after running for 10+ minutes
- [ ] **Device disconnect:** Unplugging M8 doesn't crash the app

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| Wrong FFT size | LOW | Change constant, retest |
| No window function | LOW | Add Hann window to pipeline, retest |
| GC issues from Clojure in hot path | HIGH | Rewrite audio loop to use Java arrays — significant refactor |
| Linear bin mapping | MEDIUM | Replace mapping function, adjust rendering |
| Thread safety issues | HIGH | May require architectural restructuring |

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| Low-frequency resolution | Phase 1 (Analysis) | Pure tones at A0, A1 show as distinct keys |
| GC pauses | Phase 1 (Audio capture) | No stutter after 5 min continuous use |
| Spectral leakage | Phase 1 (Analysis) | Sine wave at 440Hz lights primarily A4 |
| macOS device quirks | Phase 1 (Audio capture) | M8 detected and captured successfully |
| Log vs linear mapping | Phase 1 (Analysis) | All 88 keys show balanced sensitivity |
| FX thread blocking | Phase 1 (Architecture) | UI responsive during audio capture |
| Canvas rendering speed | Phase 2 (Visualization) | 30+ fps sustained with both views |

## Sources

- JVM real-time audio programming patterns (HIGH confidence)
- FFT theory — windowing, resolution, bin mapping (HIGH confidence)
- javax.sound.sampled macOS known issues (MEDIUM confidence)
- JavaFX Canvas rendering optimization (HIGH confidence)
- Clojure performance optimization patterns (HIGH confidence)

---
*Pitfalls research for: Clojure desktop audio spectrum analyser*
*Researched: 2026-02-18*
