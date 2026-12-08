package org.betterLostItems.salts_anti_aliasing.client.render.common;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import org.betterLostItems.salts_anti_aliasing.SaltsAntiAliasing;
import org.betterLostItems.salts_anti_aliasing.client.config.RenderTuning;
import org.betterLostItems.salts_anti_aliasing.mixin.client.PostChainAccessor;
import org.betterLostItems.salts_anti_aliasing.mixin.client.PostPassAccessor;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Writes the FXAA settings into the "FxaaConfig" uniform block of the FXAA post chain. The post chain
 * creates that block from the JSON values once; it is replaced here by a buffer that can be written, so
 * the sliders take effect without reloading resources. Works the same on OpenGL and Vulkan.
 */
public final class FxaaUniforms {
    private static final String FXAA_UNIFORM = "FxaaConfig";
    private static final int WRITABLE_UNIFORM_USAGE = GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST;
    private static final Map<GpuBuffer, Integer> LAST_UPLOADED_HASHES = new WeakHashMap<>();

    private static float loggedSubpixel = Float.NaN;
    private static float loggedEdge = Float.NaN;
    private static float loggedContrast = Float.NaN;

    private FxaaUniforms() {
    }

    public static void update(PostChain chain, RenderTuning tuning) {
        for (PostPass pass : ((PostChainAccessor) chain).saltsAntiAliasing$passes()) {
            Map<String, GpuBuffer> uniforms = ((PostPassAccessor) pass).saltsAntiAliasing$customUniforms();
            GpuBuffer previous = uniforms.get(FXAA_UNIFORM);
            if (previous == null) {
                continue;
            }
            log(tuning);
            write(uniforms, previous, tuning);
        }
    }

    /** One log line whenever other FXAA values are sent to the shader. */
    private static void log(RenderTuning t) {
        if (t.fxaaSubpixel == loggedSubpixel && t.fxaaEdgeThreshold == loggedEdge && t.fxaaMinContrast == loggedContrast) {
            return;
        }
        loggedSubpixel = t.fxaaSubpixel;
        loggedEdge = t.fxaaEdgeThreshold;
        loggedContrast = t.fxaaMinContrast;
        SaltsAntiAliasing.LOGGER.info("FXAA values sent to the shader: subpixel {}, edge threshold {}, minimum contrast {}",
                t.fxaaSubpixel, t.fxaaEdgeThreshold, t.fxaaMinContrast);
    }

    private static void write(Map<String, GpuBuffer> uniforms, GpuBuffer previous, RenderTuning t) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.malloc((int) previous.size()).order(ByteOrder.nativeOrder());
            data.putFloat(t.fxaaSubpixel);
            data.putFloat(t.fxaaEdgeThreshold);
            data.putFloat(t.fxaaMinContrast);
            while (data.hasRemaining()) {
                data.put((byte) 0);
            }
            data.flip();

            int hash = hash(data);
            GpuBuffer target = previous;
            if (previous.isClosed() || (previous.usage() & GpuBuffer.USAGE_COPY_DST) == 0) {
                target = RenderSystem.getDevice().createBuffer(() -> "Salt's Anti Aliasing " + FXAA_UNIFORM,
                        WRITABLE_UNIFORM_USAGE, data);
                GpuBuffer old = uniforms.put(FXAA_UNIFORM, target);
                if (old != null && !old.isClosed()) {
                    old.close();
                }
                LAST_UPLOADED_HASHES.remove(old);
                LAST_UPLOADED_HASHES.put(target, hash);
                return;
            }

            Integer last = LAST_UPLOADED_HASHES.get(target);
            if (last != null && last == hash) {
                return;
            }
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(target.slice(), data);
            LAST_UPLOADED_HASHES.put(target, hash);
        }
    }

    private static int hash(ByteBuffer data) {
        ByteBuffer copy = data.duplicate();
        int hash = 1;
        while (copy.hasRemaining()) {
            hash = 31 * hash + copy.get();
        }
        return hash;
    }
}
