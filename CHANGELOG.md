# Changelog

## 1.1+opengl.5: FXAA in one pass (branch mc26.4)

First built as a test under its own version, beside 1.1+opengl.4. Hiveko tested it on 26.4.1 with Vulkan and it
worked, so it was released without "test" in its name on 20 Dec (same code as the second test build) and the 26.4
pack uses it from then on.

- **FXAA in one pass, and its 8-bit result is the picture for the rest of the frame.** Before, FXAA wrote into
  an 8-bit working copy and a second pass copied that back into the main picture, which is 16 bit when cbbg is
  installed; the HUD, the menu blur and the copy to the window then all worked on the 16-bit picture. Now there is
  no copy back:
  - `fxaa.json` has one pass, from `minecraft:main` into `salts_anti_aliasing:fxaa_result`. That target belongs to
    the mod (`render.common.ResolvedScene`, RGBA8, no depth) and is handed to the post chain as an external target.
  - After the pass the main render target and the result trade their colour textures. The main target stays the
    same object and keeps its depth, so the HUD, menus, the blur, Gnetum's HUD cache, screenshots and the copy to
    the window use the 8-bit result without knowing about it.
  - The trade is undone at the start of the next `GameRenderer.render`, and before the main target destroys its
    textures (`RenderTargetMixin` on `RenderTarget.destroyBuffers`: window resize, cbbg changing the format,
    shutdown), so the main target always destroys and recreates its own texture.
  - Unchanged when FXAA is off, when an Iris shader pack is in use, and outside a world.
  - With cbbg: its final dither pass is no longer needed for these frames; Hiveko's cbbg 26.4 build skips it when
    the picture it is given is 8 bit and not a main texture it allocated itself. The author's cbbg still runs its
    pass over the 8-bit picture.
  - The blur behind menus now works on the 8-bit picture, as in the game without cbbg.
  - New mixins: `RenderTargetAccessor` (colour texture and view setters), `RenderTargetMixin`; `GameRendererMixin`
    has a second injection at the head of `render`.
  - Not run in game before the first build of this version (20 Dec, 00:10).
- **Second build of 1.1+opengl.5 (20 Dec, 01:30), after a code review; the first one is replaced.** Hiveko ran the
  first build on Vulkan in two short sessions without errors in the log.
  - If the FXAA post effect in use does not write `salts_anti_aliasing:fxaa_result` (a resource pack that replaces
    `fxaa.json`, for example with the older two-pass file), nothing is traded and the main picture stays as that
    effect leaves it; one warning in the log. Before, the HUD would have been drawn over a picture nobody wrote.
  - The result picture is released when there is no world, and when the game's renderer closes
    (`GameRendererMixin`, head of `close`).
  - FXAA is skipped on frames that have a world but do not draw it (`GameRenderState.shouldRenderLevel`).
  - Iris is asked once per frame for its shader pack state, not twice.

## 1.1+opengl.4: every 26.4.x version (branch mc26.4)

- The jar now loads on every Minecraft 26.4.x version (`"minecraft": "~26.4"`); 1.1+opengl.3 asked for exactly 26.4
  and would not have loaded on 26.4.1. No code change.

## 1.1+opengl.3: Minecraft 26.4, FXAA only (branch mc26.4)

- **Minecraft 26.4** (Fabric Loader 0.20.1, Fabric API 0.169.2+26.4, Mod Menu 22.0.0-beta.2, Sodium 0.9.4; Loom
  1.19.7 and Gradle 9.8, which 26.4's LWJGL version needs). Vulkan is the game's default graphics API on 26.4.
- **Only Off and FXAA, on OpenGL and Vulkan alike.** FXAA already ran through Minecraft's own post chain on both
  APIs (`OpenGlScenePostProcessor` and `VulkanScenePostProcessor` both called `getPostChain`), so this build keeps
  just that path (`render.common.FxaaPostEffect`, `FxaaUniforms`, a new short `RenderRuntime`). Salt's own Vulkan
  renderer (MSAA, SSAA, SMAA, TAA, NIS and FSR1 upscaling, FSR2/3, frame generation, DLSS, the hand and motion
  passes) is left out: 26.4 changed how render passes and their targets are described, and the pack does not use
  these modes. Their native bridges, shaders and settings widgets are gone from this branch; the config file keeps
  every field, so a config from 26.3 loads unchanged and a saved mode of another kind runs as FXAA.
- Unchanged from 1.1+opengl.2: FXAA's rounding noise for cbbg, off while an Iris shader pack is in use, the
  remembered Advanced switch, the log line with the FXAA values.
- 26.4: the post effect uses `minecraft:core/screentriangle` (26.4 has no `screenquad` vertex shader any more);
  screens and the mode picker draw with 26.4's `extractRenderState(GuiGraphicsExtractor)`.
- Mixins left: `GameRendererMixin` (FXAA after `FogRenderer.endFrame`, before the HUD), `MinecraftMixin` (try again
  after a resource reload), `VideoSettingsScreenMixin`, and three accessors. The edge debug key and HUD, the metrics
  recorder and the tests of the removed parts are not in this branch.

## 1.1+opengl.2: FXAA only, no colour bands with cbbg, off with shader packs (Minecraft 26.3)

- **FXAA only.** Off and FXAA are the only modes that can be chosen (`AntiAliasingMode.selectableModes`); a saved
  mode of another kind runs as FXAA (`RenderRuntime.vanillaFinestMode`), and sharpening and the debug views are always
  off. The sharpness slider in Video Settings and the sharpener choices are gone; FXAA's own settings stay (subpixel,
  and with Advanced on also edge threshold and minimum contrast). The other modes stay in the code. Found with cbbg:
  MSAA stopped with "Vulkan MSAA resolve source and destination formats differ" (cbbg's 16-bit main picture).
- A log line "FXAA values sent to the shader: ..." each time the FXAA values change, to check that the sliders reach
  the shader.
- The settings screen remembers its Advanced switch (`advancedControls` in the config file). Before, it was off again
  each time the screen was opened, so the edge threshold and minimum contrast sliders seemed to have gone.
- While an Iris shader pack is in use, nothing runs: the effective mode is Off, sharpening 0 and the debug views
  off (`compat.IrisShaders`, Iris' public API by reflection; `RenderRuntime.effectiveConfigSnapshot` and
  `applyScenePostProcessing`). Shader packs draw the whole scene and most bring their own anti-aliasing, so FXAA or
  SMAA only ran a second time on the pack's finished picture. The saved settings are kept and work again as soon as
  the shader pack is switched off; the pass plan is rebuilt when that happens. The settings screen's status line
  says "Off while a shader pack is in use" (`screen.salts_anti_aliasing.status.shader_pack`). If Iris is installed
  but its API cannot be read, Salt stays off. Works on OpenGL and on Vulkan (Iris 1.12 runs shader packs on both).
- FXAA, SMAA and the sharpening write their result into an 8-bit working copy (the post chain's internal target)
  before it is copied back into the main picture. With cbbg, whose main picture has 16-bit colour, plain rounding
  there brought back the colour bands in dark places. The last pass of each (`fxaa.fsh`,
  `smaa_neighborhood_blend.fsh`, `nis_sharpen.fsh`) now rounds with a small noise of less than one brightness step
  (interleaved gradient noise, no texture). A value already on an 8-bit step stays exactly as it is, so cbbg's
  own dither leaves these pixels unchanged, and with an 8-bit main picture only the pixels a pass changed can
  differ, by one step. The working copy stays 8-bit, so there is no extra memory traffic.

## 1.1+opengl.1: OpenGL post-effect modes (Minecraft 26.3)

- FXAA, SMAA, SMAA + sharpening and the sharpening slider also work on Minecraft's OpenGL graphics API. They run
  through Minecraft's post chain on the finished scene (`client.render.opengl.OpenGlRenderBackend` and
  `OpenGlScenePostProcessor`), use no Vulkan controller and no native library, and leave the main render target
  alone, so mods that draw into it (for example Voxy's distant terrain) keep working.
- MSAA, SSAA, the upscalers, TAA, FSR and DLSS still need Vulkan; on OpenGL they are shown as unavailable and a
  saved mode of that kind is treated as Off, as before.
- `ActiveRenderBackend` / `ActiveScenePostProcessor` pick the backend of the graphics API Minecraft is running on.
  On OpenGL the Vulkan scene controllers see the mode as Off (`RenderRuntime.vulkanConfigSnapshot()`), which is what
  they saw there before.

## 1.1 — Minecraft 26.2

These are the changes introduced on the `fabric-26.2` branch since `fabric-26.1.2`.

### Platform And Compatibility

- Updated the mod from Minecraft 26.1.2 to Minecraft 26.2, including the matching Fabric Loader, Fabric API, Mod Menu, and Sodium API versions.
- Replaced the OpenGL rendering paths with native Vulkan implementations for anti-aliasing, supersampling, upscaling, temporal history, and multisample resolve.
- Anti-aliasing modes now require Minecraft's Vulkan renderer. Saved settings remain intact when Vulkan is unavailable.
- Restored MSAA availability when Sodium is installed.
- Improved Vulkan capability checks, supported-sample clamping, failure recovery, image-layout synchronization, and color-blit completion.

### New Upscaling Modes

- Added optional NVIDIA DLSS Super Resolution support with dedicated quality presets and a native bridge.
- Added AMD FSR2 Super Resolution.
- Added AMD FSR3 Super Resolution.
- Added a separate FSR3 Super Resolution + Frame Generation mode.
- Bundled the AMD FidelityFX Vulkan runtime and bridge for Windows x64, while retaining advanced path overrides.
- FSR3 Frame Generation can be selected only when its Vulkan swapchain path initializes successfully.
- Completed the end-to-end FSR3 Frame Generation implementation: FidelityFX now creates and presents real interpolated frames through its replacement swapchain, preserves a HUD-less world image for UI composition, survives resizing and mode switches, and shuts down cleanly instead of silently falling back to regular FSR3.

### Image Quality

- Reworked TAA history reprojection to remove heavy blur and reduce ghosting while retaining temporal edge stability.
- Corrected FSR2 and FSR3 render dimensions, jitter, depth data, motion vectors, exposure, and temporal inputs.
- Added proper linear-color processing around FidelityFX evaluation.
- Removed false sky and cloud parallax from FSR motion reconstruction.
- Added temporal masks to stabilize translucent boundaries such as water, foliage, and block edges.
- Corrected FSR3 Frame Generation reset behavior and HUDless-frame state handling.
- Moved the HUD-less frame capture after scene post effects so generated frames retain the complete world image without duplicating the GUI.
- Replaced the old wide, depth-weighted FXAA blur with the NVIDIA FXAA 3.11 Quality endpoint-search algorithm and high-quality preset-28 schedule, reducing softness and halos while preserving subpixel cleanup.
- Replaced the custom SMAA-like heuristic with the official SMAA 1x Ultra pipeline, including color-edge detection, horizontal/vertical/diagonal searches, crossing-edge classification, Area/Search lookup textures, corner handling, and the reference coverage resolve.
- Propagated internal render resolution correctly to shaders used by scaled rendering modes.
- Kept MSAA cutout textures binary by default, preventing distant transparent blocks and foliage from fading or stippling.
- Added an optional MSAA-only `Alpha to Coverage` toggle for players who prefer smoother cutout edges. It defaults to `Off` and applies live without requiring a restart.

### Settings And User Interface

- Rebuilt the Video Settings integration for Minecraft 26.2.
- Updated the Mod Menu configuration screen to use the same modal mode picker and dynamic mode-specific controls as Video Settings, including universal sharpness, MSAA alpha-to-coverage, SSAA through 800% with warnings, and DLSS/FSR quality controls.
- Fixed the crash that prevented the Video Settings screen from opening.
- Added a scrollable anti-aliasing mode popup that always renders above the settings buttons.
- Added wrapped, multi-line mode tooltips so descriptions remain readable near screen edges.
- Made the popup modal so controls behind it no longer highlight, change the cursor, scroll, or receive clicks.
- Added click-and-drag support for the popup scrollbar.
- Added mode-specific DLSS and FSR quality controls.
- Expanded the SSAA scale choices from 200% up to 800% per axis, with a localized performance and GPU-memory warning for values above 400% in the built-in, Mod Menu, and Sodium settings interfaces.
- SSAA targets beyond the GPU's texture or allocation limits now fall back to native resolution and can recover after lowering the scale or resizing the window instead of disabling scaled rendering for the rest of the session.
- Replaced combined sharpening modes with one independent `Sharpness` slider available for every mode, including `Off`.
- Sharpness now defaults to `0%`; existing `NIS Sharpen` and `FSR1 + RCAS` configurations migrate to their corresponding base modes.
- Added the MSAA `Alpha to Coverage` option to the integrated Video Settings section, Mod Menu screen, and Sodium settings API.
- Removed the default `O` binding from `Cycle AA Mode` to avoid conflicts with shader-pack controls. Existing custom bindings remain unchanged.

### Documentation And Testing

- Expanded optional metrics reports to version 2 with bounded structured diagnostics covering environment, configuration, Vulkan capabilities, render-resource lifecycles, fallback reasons, native DLSS/FSR state, temporal resets, performance anomalies, and complete exception stack traces.
- Clarified that SSAA percentages apply per axis: `200%` is conventional 4x SSAA, while the new `800%` maximum renders 64x as many scene pixels as native resolution.
- Added setup and build documentation for the optional DLSS bridge and bundled FidelityFX bridge.
- Updated renderer architecture and compatibility documentation for Minecraft 26.2.
- Added regression tests for configuration migration, mode planning, dropdown scrolling, NIS resources, FSR temporal masks, Vulkan MSAA compatibility, and alpha-to-coverage policy.
- Added regression coverage for FidelityFX queue allocation and proxy-swapchain image state.
- Added dedicated FidelityFX queue reservation, per-present stale-frame protection, generated-present telemetry, resize/mode-switch recovery, and ordered proxy shutdown for FSR3 Frame Generation.
