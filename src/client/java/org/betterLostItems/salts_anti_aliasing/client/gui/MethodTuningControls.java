package org.betterLostItems.salts_anti_aliasing.client.gui;

import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;

import org.betterLostItems.salts_anti_aliasing.client.config.*;
import org.betterLostItems.salts_anti_aliasing.client.render.common.RenderRuntime;

import java.util.*;
import java.util.function.*;

/** Controls are selected by the active method, including its chosen spatial pre-AA method. */
final class MethodTuningControls {
    private MethodTuningControls() {}

    static void add(OptionsList list, RenderRuntime runtime, boolean advanced) {
        AntiAliasingConfig config = runtime.configSnapshot();
        AntiAliasingMode mode = runtime.activeMode(); // Vanilla Finest: Off or FXAA only
        // Vanilla Finest build: Off or FXAA. FXAA's sliders: subpixel blend, and with Advanced also the
        // edge threshold and the minimum contrast.
        if (mode == AntiAliasingMode.FXAA) {
            for (var setting : NumericTuningSetting.forMode(mode, advanced))
                add(list, new TuningSliderWidget(runtime, setting));
        }
    }

    private static void smaa(OptionsList list, RenderRuntime runtime) {
        cycle(
                list,
                runtime,
                "smaa_quality",
                RenderTuning.SmaaQuality.values(),
                t -> t.smaaQuality,
                (t, v) -> t.smaaQuality = v);
    }

    private static void toggle(
            OptionsList l,
            RenderRuntime r,
            String k,
            Predicate<RenderTuning> get,
            BiConsumer<RenderTuning, Boolean> set) {
        choice(
                l,
                k,
                List.of(false, true),
                () -> get.test(r.configSnapshot().tuning),
                v -> r.editTuning(t -> set.accept(t, v)));
    }

    private static <E extends Enum<E>> void cycle(
            OptionsList l,
            RenderRuntime r,
            String k,
            E[] values,
            Function<RenderTuning, E> get,
            BiConsumer<RenderTuning, E> set) {
        choice(
                l,
                k,
                List.of(values),
                () -> get.apply(r.configSnapshot().tuning),
                v -> r.editTuning(t -> set.accept(t, v)));
    }

    private static <T> void choice(
            OptionsList l, String k, List<T> values, Supplier<T> get, Consumer<T> set) {
        Button b =
                Button.builder(
                                label(k, value(get.get())),
                                button -> {
                                    set.accept(
                                            values.get(
                                                    (values.indexOf(get.get()) + 1)
                                                            % values.size()));
                                    button.setMessage(label(k, value(get.get())));
                                })
                        .tooltip(tip(k))
                        .build();
        add(l, b);
    }

    private static Component value(Object v) {
        if (v instanceof Boolean b) return Component.translatable(b ? "options.on" : "options.off");
        if (v instanceof Enum<?> e)
            return Component.translatable(
                    "options.salts_anti_aliasing.value." + e.name().toLowerCase(Locale.ROOT));
        return Component.literal(v.toString());
    }

    private static Component label(String k, Component v) {
        return Component.translatable("options.salts_anti_aliasing.tuning." + k)
                .append(": ")
                .append(v);
    }

    private static Tooltip tip(String k) {
        return Tooltip.create(
                Component.translatable("options.salts_anti_aliasing.tuning." + k + ".tooltip"));
    }

    private static void add(OptionsList list, AbstractWidget widget) {
        widget.setWidth(list.getRowWidth());
        list.addBig(widget);
    }
}
