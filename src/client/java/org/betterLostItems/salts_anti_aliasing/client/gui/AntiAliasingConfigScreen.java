package org.betterLostItems.salts_anti_aliasing.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import org.betterLostItems.salts_anti_aliasing.client.SaltsAntiAliasingClient;
import org.betterLostItems.salts_anti_aliasing.client.config.AntiAliasingMode;
import org.betterLostItems.salts_anti_aliasing.client.render.common.RenderRuntime;

/**
 * Complete method-aware configuration, shared by Video Settings, Mod Menu and Sodium. The modal
 * picker and dependent controls stay synchronized with the live configuration.
 */
public final class AntiAliasingConfigScreen extends OptionsSubScreen {
    private static final String TITLE_KEY = "screen.salts_anti_aliasing.config";

    private final double initialScrollAmount;
    private AntiAliasingVideoSettingsSection.Controls sectionControls;
    private AntiAliasingModeDropdownOverlay dropdownOverlay;
    private AntiAliasingMode displayedMode = AntiAliasingMode.OFF;
    private boolean dropdownExpanded;
    private boolean advanced = rememberedAdvanced();

    /** Vanilla Finest: the Advanced switch keeps its state when the screen is closed and opened again. */
    private static boolean rememberedAdvanced() {
        RenderRuntime runtime = SaltsAntiAliasingClient.runtimeOrNull();
        return runtime != null && runtime.configSnapshot().advancedControls;
    }
    private Button statusButton;
    private int statusTicks;

    /**
     * Creates the Mod Menu configuration screen.
     *
     * @param lastScreen screen to restore when the player selects Done
     */
    public AntiAliasingConfigScreen(Screen lastScreen) {
        this(lastScreen, -1.0d);
    }

    private AntiAliasingConfigScreen(Screen lastScreen, double initialScrollAmount) {
        super(lastScreen, Minecraft.getInstance().options, Component.translatable(TITLE_KEY));
        this.initialScrollAmount = initialScrollAmount;
    }

    @Override
    protected void init() {
        layout.removeChildren();
        super.init();
    }

    @Override
    protected void addOptions() {
        RenderRuntime runtime = SaltsAntiAliasingClient.runtimeOrNull();
        if (runtime == null) {
            return;
        }

        sectionControls =
                AntiAliasingVideoSettingsSection.addControlsTo(
                        this.list,
                        runtime,
                        dropdownExpanded,
                        improvedTransparencyEnabled(),
                        this::toggleDropdown,
                        this);
        dropdownOverlay =
                new AntiAliasingModeDropdownOverlay(
                        sectionControls.dropdownButton(),
                        () -> dropdownExpanded,
                        this::improvedTransparencyEnabled,
                        SaltsAntiAliasingClient::runtimeOrNull,
                        this::selectMode,
                        this::dismissDropdown);
        displayedMode = runtime.activeMode();

        MethodTuningControls.add(this.list, runtime, advanced);
        this.list.addBig(
                Button.builder(
                                Component.translatable(
                                        "options.salts_anti_aliasing.advanced",
                                        Component.translatable(
                                                advanced ? "options.on" : "options.off")),
                                b -> {
                                    advanced = !advanced;
                                    boolean remembered = advanced;
                                    runtime.editSettingsLive(config -> config.advancedControls = remembered);
                                    rebuildPreservingScroll();
                                })
                        .width(this.list.getRowWidth())
                        .build());
        this.list.addHeader(Component.translatable("options.salts_anti_aliasing.diagnostics"));
        statusButton =
                Button.builder(Component.literal(runtime.renderStatusText()), b -> {})
                        .width(this.list.getRowWidth())
                        .build();
        statusButton.active = false;
        this.list.addBig(statusButton);
        this.list.addBig(
                Button.builder(
                                Component.translatable("options.salts_anti_aliasing.retry"),
                                b -> runtime.retryRendering())
                        .width(this.list.getRowWidth())
                        .tooltip(
                                Tooltip.create(
                                        Component.translatable(
                                                "options.salts_anti_aliasing.retry.tooltip")))
                        .build());
        this.list.addBig(
                Button.builder(
                                Component.translatable("options.salts_anti_aliasing.reset_method"),
                                b -> {
                                    runtime.resetMethodSettings();
                                    rebuildPreservingScroll();
                                })
                        .width(this.list.getRowWidth())
                        .build());
        this.list.addBig(
                Button.builder(
                                Component.translatable("options.salts_anti_aliasing.reset_all"),
                                b -> {
                                    runtime.resetAllSettings();
                                    rebuildPreservingScroll();
                                })
                        .width(this.list.getRowWidth())
                        .tooltip(
                                Tooltip.create(
                                        Component.translatable(
                                                "options.salts_anti_aliasing.reset_all.tooltip")))
                        .build());
        this.list.addBig(
                Button.builder(
                                Component.translatable("screen.salts_anti_aliasing.credits"),
                                b -> minecraft.setScreenAndShow(new CreditsAndLicensesScreen(this)))
                        .width(this.list.getRowWidth())
                        .build());

        if (initialScrollAmount >= 0.0d) {
            this.list.setScrollAmount(initialScrollAmount);
        }
    }

    @Override
    public void tick() {
        super.tick();

        RenderRuntime runtime = SaltsAntiAliasingClient.runtimeOrNull();
        if (runtime == null) {
            return;
        }
        if (runtime.activeMode() != displayedMode) {
            rebuildPreservingScroll();
            return;
        }
        if (statusButton != null && ++statusTicks % 10 == 0) {
            statusButton.setMessage(Component.literal(runtime.renderStatusText()));
        }

        AntiAliasingVideoSettingsSection.refresh(
                sectionControls, runtime, improvedTransparencyEnabled(), dropdownExpanded);
        if (dropdownOverlay != null) {
            dropdownOverlay.refresh();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (!dropdownExpanded || dropdownOverlay == null) {
            return;
        }

        if (this.getFocused() != null) {
            this.clearFocus();
        }
        dropdownOverlay.extractRenderState(graphics);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (dropdownOverlay != null && dropdownOverlay.mouseClicked(event, doubleClick)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(
            double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (dropdownOverlay != null
                && dropdownOverlay.mouseScrolled(
                        mouseX, mouseY, horizontalAmount, verticalAmount)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dropdownOverlay != null && dropdownOverlay.mouseDragged(event, dragX, dragY)) {
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        boolean overlayHandled = dropdownOverlay != null && dropdownOverlay.mouseReleased(event);
        boolean screenHandled = super.mouseReleased(event);
        return overlayHandled || screenHandled;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (dropdownOverlay != null && dropdownOverlay.keyPressed(event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    private boolean improvedTransparencyEnabled() {
        return this.minecraft != null
                && (Boolean) this.minecraft.options.improvedTransparency().get();
    }

    private void toggleDropdown() {
        dropdownExpanded = !dropdownExpanded;
        refreshDropdownState();
    }

    private void dismissDropdown() {
        dropdownExpanded = false;
        refreshDropdownState();
    }

    private void refreshDropdownState() {
        if (dropdownOverlay != null) {
            dropdownOverlay.refresh();
        }

        RenderRuntime runtime = SaltsAntiAliasingClient.runtimeOrNull();
        if (runtime != null) {
            AntiAliasingVideoSettingsSection.refresh(
                    sectionControls, runtime, improvedTransparencyEnabled(), dropdownExpanded);
        }
    }

    private void selectMode(AntiAliasingMode mode) {
        RenderRuntime runtime = SaltsAntiAliasingClient.runtimeOrNull();
        if (runtime == null) {
            return;
        }
        if (mode != AntiAliasingMode.OFF && !runtime.canSelectMode(mode)) {
            return;
        }

        runtime.setMode(mode);
        dropdownExpanded = false;
        rebuildPreservingScroll();
    }

    private void rebuildPreservingScroll() {
        if (this.minecraft == null) {
            return;
        }

        AntiAliasingConfigScreen next =
                new AntiAliasingConfigScreen(this.lastScreen, this.list.scrollAmount());
        next.advanced = this.advanced;
        this.minecraft.setScreenAndShow(next);
    }

    @Override
    public void removed() {
        RenderRuntime runtime = SaltsAntiAliasingClient.runtimeOrNull();
        if (runtime != null) runtime.saveSettings();
        super.removed();
    }
}
