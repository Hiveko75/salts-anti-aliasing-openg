package org.betterLostItems.salts_anti_aliasing.client.gui;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import org.betterLostItems.salts_anti_aliasing.client.config.AntiAliasingMode;
import org.betterLostItems.salts_anti_aliasing.client.render.common.RenderRuntime;

import java.util.ArrayList;
import java.util.List;

/** Builds the common mode picker and basic controls inside the dedicated settings screen. */
public final class AntiAliasingVideoSettingsSection {
    private static final int MIN_WIDE_ROW_WIDTH = 150;
    private static final int ROW_HEIGHT = 20;
    private static final String SECTION_HEADER_KEY = "options.salts_anti_aliasing.section";
    private static final String DROPDOWN_LABEL_KEY = "options.salts_anti_aliasing.dropdown";
    private static final String DROPDOWN_TOOLTIP_KEY =
            "options.salts_anti_aliasing.dropdown.tooltip";

    private AntiAliasingVideoSettingsSection() {}

    public static Controls addTo(
            OptionsList list,
            RenderRuntime runtime,
            boolean dropdownExpanded,
            boolean improvedTransparencyEnabled,
            Runnable onDropdownToggled,
            Screen parent) {
        list.addHeader(Component.translatable(SECTION_HEADER_KEY));

        return addControlsTo(
                list,
                runtime,
                dropdownExpanded,
                improvedTransparencyEnabled,
                onDropdownToggled,
                parent);
    }

    /**
     * Adds the shared mode picker and its current mode-specific controls without a section header.
     * Mod Menu uses this form because the containing screen already carries the mod title.
     */
    public static Controls addControlsTo(
            OptionsList list,
            RenderRuntime runtime,
            boolean dropdownExpanded,
            boolean improvedTransparencyEnabled,
            Runnable onDropdownToggled,
            Screen parent) {
        int wideRowWidth = Math.max(MIN_WIDE_ROW_WIDTH, list.getRowWidth());
        Button dropdownButton =
                Button.builder(
                                dropdownLabel(runtime.activeMode()),
                                button -> onDropdownToggled.run())
                        .size(wideRowWidth, ROW_HEIGHT)
                        .tooltip(dropdownTooltip(runtime.activeMode(), dropdownExpanded))
                        .build();
        list.addBig(dropdownButton);

        List<AbstractWidget> secondaryControls = secondaryControls(runtime, runtime.activeMode());
        for (AbstractWidget secondaryControl : secondaryControls) {
            secondaryControl.setWidth(wideRowWidth);
            list.addBig(secondaryControl);
        }

        Controls controls = new Controls(dropdownButton, List.copyOf(secondaryControls));
        refresh(controls, runtime, improvedTransparencyEnabled, dropdownExpanded);
        return controls;
    }

    public static void refresh(
            Controls controls,
            RenderRuntime runtime,
            boolean improvedTransparencyEnabled,
            boolean dropdownExpanded) {
        if (controls == null) {
            return;
        }

        AntiAliasingMode activeMode = runtime.activeMode();
        controls.dropdownButton().setMessage(dropdownLabel(activeMode));
        controls.dropdownButton().setTooltip(dropdownTooltip(activeMode, dropdownExpanded));
        controls.dropdownButton().active = true;

        boolean controlsActive = runtime.canConfigureMode(activeMode);
        for (AbstractWidget secondaryControl : controls.secondaryControls()) {
            secondaryControl.active = controlsActive;
        }
    }

    /** Vanilla Finest build: Off or FXAA, whose sliders are on the settings screen; nothing else here. */
    private static List<AbstractWidget> secondaryControls(
            RenderRuntime runtime, AntiAliasingMode activeMode) {
        return new ArrayList<>();
    }

    private static Component dropdownLabel(AntiAliasingMode activeMode) {
        return Component.translatable(DROPDOWN_LABEL_KEY, ClientText.label(activeMode));
    }

    private static Tooltip dropdownTooltip(AntiAliasingMode activeMode, boolean dropdownExpanded) {
        return Tooltip.create(
                Component.translatable(
                        DROPDOWN_TOOLTIP_KEY,
                        ClientText.label(activeMode),
                        ClientText.summary(activeMode)));
    }

    public record Controls(Button dropdownButton, List<AbstractWidget> secondaryControls) {}
}
