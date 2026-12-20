package org.betterLostItems.salts_anti_aliasing.client.render.common;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.GpuDevice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.language.I18n;
import org.betterLostItems.salts_anti_aliasing.SaltsAntiAliasing;
import org.betterLostItems.salts_anti_aliasing.client.compat.IrisShaders;
import org.betterLostItems.salts_anti_aliasing.client.config.AntiAliasingConfig;
import org.betterLostItems.salts_anti_aliasing.client.config.AntiAliasingMode;
import org.betterLostItems.salts_anti_aliasing.client.config.ConfigManager;
import org.betterLostItems.salts_anti_aliasing.client.config.NumericTuningSetting;
import org.betterLostItems.salts_anti_aliasing.client.config.RenderTuning;

import java.util.function.Consumer;

/**
 * Vanilla Finest build for Minecraft 26.4: FXAA (or Off) on the finished scene, on OpenGL and on Vulkan,
 * through the game's own post chain. The FXAA result is 8 bit and becomes the main picture for the rest of
 * the frame (see FxaaPostEffect). The other modes of Salt's Anti Aliasing (MSAA, SSAA, SMAA, TAA,
 * the upscalers, FSR and DLSS) are not part of this build; a saved mode of another kind is treated as
 * FXAA. Nothing runs while an Iris shader pack is in use.
 */
public final class RenderRuntime {
    private final ConfigManager configManager;
    private final FxaaPostEffect fxaa = new FxaaPostEffect();
    private boolean shaderPackInUse;

    private RenderRuntime(ConfigManager configManager) {
        this.configManager = configManager;
    }

    public static RenderRuntime bootstrap() {
        ConfigManager configManager = ConfigManager.createDefault();
        configManager.load();
        return new RenderRuntime(configManager);
    }

    /** The saved mode as this build runs it: Off or FXAA. */
    public AntiAliasingMode activeMode() {
        return vanillaFinestMode(configManager.mode());
    }

    public static AntiAliasingMode vanillaFinestMode(AntiAliasingMode mode) {
        return mode == null || mode == AntiAliasingMode.OFF ? AntiAliasingMode.OFF : AntiAliasingMode.FXAA;
    }

    public AntiAliasingConfig configSnapshot() {
        return configManager.snapshot();
    }

    /** The settings the frame is drawn with: FXAA or Off, no sharpening, no debug views. */
    public AntiAliasingConfig effectiveConfigSnapshot() {
        return effectiveConfigSnapshot(IrisShaders.packInUse());
    }

    private AntiAliasingConfig effectiveConfigSnapshot(boolean shaderPack) {
        AntiAliasingConfig config = configManager.snapshot();
        config.mode = shaderPack || !canUseAntiAliasing() ? AntiAliasingMode.OFF : vanillaFinestMode(config.mode);
        config.sharpenStrength = 0.0f;
        config.debugViewsEnabled = false;
        config.tuning.debugView = RenderTuning.DebugView.NONE;
        return config;
    }

    /** Sliders preview live; the containing screen commits once on close. */
    public void editTuning(Consumer<RenderTuning> editor) {
        configManager.editLive(config -> editor.accept(config.tuning));
    }

    public void saveSettings() {
        configManager.save();
    }

    public void editSettings(Consumer<AntiAliasingConfig> editor) {
        configManager.edit(editor);
        fxaa.retry();
    }

    public void editSettingsLive(Consumer<AntiAliasingConfig> editor) {
        configManager.editLive(editor);
    }

    public void retryRendering() {
        fxaa.retry();
    }

    /** A device exists: OpenGL or Vulkan, both run FXAA. */
    public boolean canUseAntiAliasing() {
        return RenderSystem.tryGetDevice() != null;
    }

    public boolean canSelectMode(AntiAliasingMode mode) {
        return mode == AntiAliasingMode.OFF || mode == AntiAliasingMode.FXAA && canUseAntiAliasing();
    }

    public boolean canConfigureMode(AntiAliasingMode mode) {
        return canSelectMode(mode);
    }

    public String modeUnavailableReason(AntiAliasingMode mode) {
        return canSelectMode(mode) ? "" : "Not part of the Vanilla Finest build for this Minecraft version.";
    }

    public AntiAliasingMode cycleMode() {
        return setMode(activeMode() == AntiAliasingMode.OFF ? AntiAliasingMode.FXAA : AntiAliasingMode.OFF);
    }

    public AntiAliasingMode setMode(AntiAliasingMode mode) {
        AntiAliasingMode resolved = vanillaFinestMode(mode);
        configManager.edit(config -> {
            config.mode = resolved;
            config.tuning.debugView = RenderTuning.DebugView.NONE;
            config.debugViewsEnabled = false;
        });
        if (resolved == AntiAliasingMode.OFF) {
            fxaa.releaseResources();
        }
        fxaa.retry();
        return activeMode();
    }

    /** Puts the FXAA values back to their defaults. */
    public void resetMethodSettings() {
        configManager.edit(config -> {
            AntiAliasingConfig defaults = new AntiAliasingConfig();
            for (NumericTuningSetting setting : NumericTuningSetting.forMode(AntiAliasingMode.FXAA, true)) {
                setting.reset(config.tuning, defaults.tuning);
            }
        });
        fxaa.retry();
    }

    public void resetAllSettings() {
        configManager.resetControls();
        fxaa.retry();
    }

    public String backendName() {
        return graphicsApiName();
    }

    /** "OpenGL", "Vulkan" or the name the device reports. */
    public static String graphicsApiName() {
        GpuDevice device = RenderSystem.tryGetDevice();
        String name = device != null && device.getDeviceInfo() != null
                ? device.getDeviceInfo().backendName()
                : RenderSystem.getBackendDescription();
        if (name == null) {
            return "no device";
        }
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("vulkan")) {
            return "Vulkan";
        }
        if (lower.contains("opengl")) {
            return "OpenGL";
        }
        return name;
    }

    public String renderStatusText() {
        if (!canUseAntiAliasing()) {
            return "Waiting for the graphics device";
        }
        if (IrisShaders.packInUse()) {
            return I18n.get("screen.salts_anti_aliasing.status.shader_pack");
        }
        if (Minecraft.getInstance().level == null) {
            return "Ready - enter a world to preview";
        }
        return RenderingHealth.describe(activeMode()) + " (" + graphicsApiName() + ")";
    }

    /** Called by GameRendererMixin before a frame is drawn: the main target holds its own colour texture again. */
    public void beginFrame() {
        fxaa.beginFrame();
    }

    /** Called by GameRendererMixin when the game's renderer closes. */
    public void close() {
        fxaa.releaseResources();
    }

    /** Called by RenderTargetMixin before any render target destroys its textures. */
    public void beforeTargetDestroyed(RenderTarget target) {
        fxaa.beforeTargetDestroyed(target);
    }

    /** Called by GameRendererMixin after the world is drawn and before the HUD. */
    public void applyScenePostProcessing(GameRenderer gameRenderer) {
        boolean packInUse = IrisShaders.packInUse();
        if (packInUse != shaderPackInUse) {
            shaderPackInUse = packInUse;
            SaltsAntiAliasing.LOGGER.info(packInUse
                    ? "Shader pack in use: anti-aliasing is off until it is switched off"
                    : "No shader pack in use: anti-aliasing runs again");
            if (packInUse) {
                fxaa.releaseResources();
            }
        }
        if (packInUse || !canUseAntiAliasing()) {
            return;
        }
        fxaa.apply(gameRenderer, effectiveConfigSnapshot(false));
    }
}
