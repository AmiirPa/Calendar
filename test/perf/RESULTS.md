# UI lightening — measurements (JVM harness, /workspace/work/njperf, copy in repo test/perf/)

Harness: builds NojumApp (home screen, default settings, Tehran), lays it out at 412×892 dp and draws through a counting no-op G2
(cached layers modelled like AndroidG2: first use = raster, later = blit). The host frame policy of UiHostView is emulated
(vsync for Ui.frame, ambient ≤30 fps stopped after 10 s idle / lite / reduce-motion, 1 Hz for Ui.second). JVM wall times are noisy
(JIT) and are NOT device numbers; frame counts and primitive counts are deterministic.

| scenario | before (v12.3 code + phase 1/2, default = full graphics) | after (v12.4 default = lite) |
|---|---|---|
| frames drawn in 30 s idle on home | 426 | 16 (then 0: nothing redraws until a touch / minute tick) |
| primitives drawn in those 30 s | 96 684 | 3 320 |
| blurred shadows in those 30 s | 5 766 | 32 (first frames only, before cards are cached) |
| per-frame ops while scrolling (700 dp fling + settle) | 145 avg, 208 frames | 97 avg, 87 frames |
| shadows / radial glows while scrolling | 2 496 / 1 611 | 0 / 13 |
| backdrop render thread (TextureView) | yes, full-screen layer behind UI | none (flat background painted by the UI view; window background removed) |
| feat9 page index at cold start | class-initialised on a raw startup thread | lazy on first feature open |
| full graphics (lite off) after this phase, 30 s idle | — | 219 frames, 32 826 ops (old full: 426 / 96 684) |
