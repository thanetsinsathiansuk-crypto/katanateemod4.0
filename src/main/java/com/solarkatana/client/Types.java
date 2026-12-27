package com.solarkatana.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;

public final class Types extends RenderType {
    private Types(String n, VertexFormat f, VertexFormat.Mode m, int s, boolean c, boolean o, Runnable a, Runnable b) {
        super(n, f, m, s, c, o, a, b);
    }

    public static final RenderType SOLID = make("sk_solid", false, true);
    public static final RenderType GLOW = make("sk_glow", true, true);
    public static final RenderType FLAT = make("sk_flat", false, false);
    public static final RenderType FLAT_GLOW = make("sk_flat_glow", true, false);

    private static RenderType make(String name, boolean glow, boolean depth) {
        return create(name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1 << 18, false, false,
                CompositeState.builder()
                        .setShaderState(POSITION_COLOR_SHADER)
                        .setCullState(NO_CULL)
                        .setTransparencyState(glow ? LIGHTNING_TRANSPARENCY : TRANSLUCENT_TRANSPARENCY)
                        .setDepthTestState(depth ? LEQUAL_DEPTH_TEST : NO_DEPTH_TEST)
                        .setWriteMaskState(depth && !glow ? COLOR_DEPTH_WRITE : COLOR_WRITE)
                        .createCompositeState(false));
    }
}
