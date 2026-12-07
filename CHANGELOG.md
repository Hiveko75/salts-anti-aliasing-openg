# Changelog

## 0.1.2+vf.1: FXAA only, no colour bands with cbbg, off with shader packs (Minecraft 26.1.2)

Based on Salt's 0.1.2 for Minecraft 26.1.2 (branch `fabric-26.1.2`, the source of the 0.1.2 jar on Modrinth: same
classes and the same asset files). The same three changes as 1.1+opengl.2 on 26.3 and 26.2:

- **FXAA only.** Off and FXAA are the only modes in the lists (`AntiAliasingMode.selectableModes`, Sodium's page);
  a saved mode of another kind runs as FXAA (`RenderRuntime.vanillaFinestMode`), and the mode key and the button in
  Video Settings switch between Off and FXAA. Sharpening and the debug views are always off; the sharpness, MSAA,
  SSAA and upscale sliders are not shown (Video Settings, the mod's own screen and Sodium's page). The scene
  controllers, the pass plan and the post effects all get the same effective settings
  (`RenderRuntime.effectiveConfigSnapshot`), so a saved MSAA, SSAA or TAA no longer replaces the scene target. The
  other modes stay in the code. The FXAA values are the ones in `fxaa.json`, as before.
- **Off while an Iris shader pack is in use** (`compat.IrisShaders`, Iris' public API by reflection; if Iris is
  installed but its API cannot be read, Salt stays off). The saved setting is kept and works again as soon as the
  shader pack is switched off; the pass plan is rebuilt and the log says so when that happens.
- **Rounding noise:** the last pass of FXAA, SMAA and sharpening (`fxaa.fsh`, `smaa_neighborhood_blend.fsh`,
  `nis_sharpen.fsh`) rounds its result into the 8-bit working copy with a noise of less than one brightness step
  instead of plain rounding, so cbbg's 16-bit main picture keeps its smooth gradients in dark places. A value
  already on an 8-bit step stays exactly as it is.
- MIT licence (see `README.md`), version `0.1.2+vf.1`, jar `salts-anti-aliasing-mc26.1.2-0.1.2+vf.1.jar`, build
  workflow.

## Current Features

### Anti-Aliasing And Image Modes

- Added `Off` as a clean vanilla baseline mode.
- Added `FXAA` as a lightweight post-process anti-aliasing option.
- Added `MSAA` with `2x`, `4x`, `8x`, and `16x` sample options.
- Added `SSAA` with `125%`, `150%`, `175%`, and `200%` render-scale options.
- Added `SMAA` as a higher-quality spatial anti-aliasing option.
- Added `TAA` as a temporal anti-aliasing option with history-based smoothing.
- Added `NIS Sharpen` with adjustable sharpness strength.
- Added `NIS Upscale` with `Quality`, `Balanced`, `Performance`, and `Ultra Performance` presets.
- Added `FSR1 Upscale` with `Quality`, `Balanced`, `Performance`, and `Ultra Performance` presets.
- Added `FSR1 + RCAS` with the same preset options plus sharpening control.

### Video Settings Integration

- Added an in-game anti-aliasing mode selector to the Video Settings screen.
- Added always-visible AA control bars that gray out when the selected mode does not use them.
- Added a `Sharpness` slider for sharpen-capable modes.
- Added an `MSAA Samples` slider for `MSAA`.
- Added an `SSAA Scale` slider for `SSAA`.
- Added an `Upscale Quality` slider for NIS and FSR1 upscale modes.
- Added live tooltips that explain what each option does and what each AA mode is best used for.
- Added automatic disabling of the AA selector while `Improved Transparency` is enabled.
- Updated the AA settings layout to fit the native two-column Video Settings style.

### Rendering Rules And Compatibility

- Kept all AA, sharpening, supersampling, and upscaling effects limited to the 3D scene.
- Kept HUD, menus, and other UI elements out of the AA and upscale passes so they stay crisp.
- Added scene-only render-target control for post-process and internal-resolution paths.
- Added OpenGL-side handling for multisample resolve, supersample resolve, spatial upscale resolve, and temporal history flow.
- Added backend-neutral render structure so the mod is organized for a future Vulkan port later.

### Debug Tools

- Added an edge-debug display that can be toggled with `F3 + K`.
- Added a black-and-white edge preview for checking edge detection coverage.
- Added on-screen edge-debug statistics for quick quality inspection.

### Config And Persistence

- Added a JSON config file for the mod's settings.
- Added persistence for AA mode, sharpness, sample level, upscale quality, SSAA scale, and debug toggles.
- Added `recordMetrics` to the config, disabled by default.

### Performance Metrics

- Added optional performance recording to JSON reports when `recordMetrics` is enabled.
- Added session-wide metrics such as average FPS, median FPS, 1% low FPS, 5% low FPS, frame-time stats, lag spikes, severe spikes, FPS drops, and low-FPS time.
- Added per-mode metrics so each AA mode records its own totals and per-minute rates.
- Added live metrics output to `logs/salts_anti_aliasing_metrics_latest.json`.
- Added archived per-session metrics files in the game `logs` folder on shutdown.

### General Polish

- Added scroll-position preservation when changing AA modes in Video Settings.
- Added mode-aware settings behavior so controls update live without restarting the game.
- Added multiple rounds of visual and performance tuning for FXAA, TAA, MSAA, SSAA, NIS, and FSR1 paths.
