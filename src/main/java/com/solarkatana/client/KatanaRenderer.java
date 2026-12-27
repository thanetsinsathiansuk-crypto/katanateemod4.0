package com.solarkatana.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class KatanaRenderer extends BlockEntityWithoutLevelRenderer {
    private static KatanaRenderer instance;

    private KatanaRenderer(Minecraft mc) { super(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()); }

    public static KatanaRenderer get() {
        if (instance == null) instance = new KatanaRenderer(Minecraft.getInstance());
        return instance;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5, 0.45, 0.5);
        Geo.katana(buf, pose, (System.currentTimeMillis() % 100000) / 50f);
        pose.popPose();
    }
}
