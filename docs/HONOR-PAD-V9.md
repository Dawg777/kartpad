# Honor Pad V9 / Dimensity 8350 performance plan

This fork contains a host-tested hardware profile for the Honor Pad V9 with Dimensity 8350 and Mali-G615-class graphics. The profile is deliberately conservative: it targets repeatable 60 FPS and good 1% lows before optional visual extras.

## Recommended baseline

| Setting | Baseline | Why |
| --- | --- | --- |
| Graphics engine | Classic (Vulkan) | It is the mature engine and carries all current KartPad fixes. |
| Speed | Best Quality | Start at native 60 FPS gameplay; switch only after measuring a race. |
| Render Resolution | 1× | KartPad remains fullscreen. Higher internal scales increase GPU work and usually do not repair CPU-limited frame times. |
| 120 FPS Races | Off | This is interpolation in the Beta engine, not 120 Hz game simulation. It can worsen frame pacing. |
| GPU Driver | Phone's Driver | Turnip packages are for Qualcomm/Adreno and do not apply to MediaTek/Mali. |
| Tablet display | 60 Hz for baseline | Establishes clean 16.67 ms pacing. Test higher display modes only after the 60 Hz run is stable. |
| Honor battery profile | Performance mode | Reduces frequency ramp delay and throttling from battery-saving policy, at the cost of heat and battery life. |

## What the hardware can and cannot do

Mario Kart Wii's game simulation is 60 Hz. A 120 or 144 Hz tablet panel can reduce display scan-out and touch sampling delay, but it cannot create a native 120 or 180 Hz simulation. KartPad's 120 FPS option inserts visual frames in the WiiCompiled Beta renderer. It does not halve network latency or input-to-simulation latency.

Zero latency is physically impossible. A realistic local target is stable 16.67 ms frame delivery at 60 FPS. End-to-end latency also includes controller polling, Android scheduling, rendering, panel scan-out and online network delay. A claimed 6 ms total latency would require device measurements and cannot be guaranteed by source settings.

The Honor Pad V9 panel is not treated as a reason to render Mario Kart Wii at the tablet's physical pixel count. “Native resolution” in Android means the app surface is composited fullscreen; the internal Wii render scale is separate. Starting at 1× protects frame consistency and heat. Raise it only after a ten-minute race holds 60 FPS without bad 1% lows.

## Test order on the tablet

1. Reboot the tablet, enable Honor Performance mode, set the display to 60 Hz and close overlays/recorders.
2. Use Classic (Vulkan), Best Quality, 1×, phone GPU driver and 120 FPS Races off.
3. Run Luigi Circuit with 12 karts for ten minutes. Export KartPad diagnostics immediately afterward.
4. Record average FPS, p95 frame time, p99 frame time, 1% low FPS, thermal status and the worst five stalls.
5. Repeat with WiiCompiled 0.9 Beta. Keep it only if p95/p99 improve and there are no graphics or online regressions.
6. If both engines miss 60 FPS, use Balanced before Smoothest. Balanced keeps 60 FPS races but simplifies computer karts.
7. Test the tablet's higher refresh mode last. Reject it if pacing or thermals are worse even when average FPS appears unchanged.

## Retro Rewind compatibility updates

The app already checks the official Retro Rewind version manifest, validates downloads, installs through a foreground worker and keeps rollback storage. The repository also runs `.github/workflows/retro-rewind-version-watch.yml` every day. When the official feed is newer than the pinned pack, the workflow opens one compatibility issue instead of silently shipping an untested pack.

That safety boundary is intentional. Fully silent replacement of translated game code would risk mismatched hashes, broken online compatibility and an unrecoverable install. The correct automatic path is:

1. detect the official version;
2. validate its version, URLs, byte bounds and hashes;
3. build and test a matching KartPad pack/runtime;
4. publish a signed KartPad update;
5. let KartPad's existing updater install it after player confirmation, preserving saves.

Do not bypass the “pack version is old” check. It protects online compatibility. Keep the watcher enabled and release a matching signed APK promptly when Retro Rewind changes.

## Acceptance gates

A Pad V9 build is accepted only when all are true:

- 60 FPS race average over ten minutes;
- p95 at or below 20 ms and no repeating multi-frame stalls;
- materially better 1% lows than the current build;
- no thermal decline in the second half of the run;
- one complete online race plus the between-race menu;
- controller, audio, save, ghost and Retro Rewind checks pass;
- no custom driver dependency;
- install-over-old-version preserves data.

120 FPS interpolation is a separate optional gate. It is not allowed to block or weaken the stable 60 FPS release.
