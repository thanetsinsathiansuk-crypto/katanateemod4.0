package com.solarkatana.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** วาดสิ่งมีชีวิตครึ่งตัว: บีบ vertex ที่อยู่ผิดฝั่งให้ไปอยู่บนระนาบตัด */
final class Slicer implements VertexConsumer {
    static boolean drawing;
    static final Vector3f NORMAL = new Vector3f(0.35f, 1, 0).normalize();

    private final VertexConsumer out;
    private final Matrix4f view;
    private final Vector3f point, shift;
    private final int side;

    private Slicer(VertexConsumer out, Matrix4f view, Vector3f point, Vector3f shift, int side) {
        this.out = out; this.view = view; this.point = point; this.shift = shift; this.side = side;
    }

    @Override
    public VertexConsumer vertex(double x, double y, double z) {
        Vector3f p = new Vector3f((float) x, (float) y, (float) z);
        float d = new Vector3f(p).sub(point).dot(NORMAL);
        if (d * side < 0) p.sub(new Vector3f(NORMAL).mul(d));
        p.add(shift);
        Vector4f r = view.transform(new Vector4f(p, 1));
        out.vertex(r.x(), r.y(), r.z());
        return this;
    }

    @Override public VertexConsumer color(int r, int g, int b, int a) { out.color(r, g, b, a); return this; }
    @Override public VertexConsumer uv(float u, float v) { out.uv(u, v); return this; }
    @Override public VertexConsumer overlayCoords(int u, int v) { out.overlayCoords(u, v); return this; }
    @Override public VertexConsumer uv2(int u, int v) { out.uv2(u, v); return this; }
    @Override public VertexConsumer normal(float x, float y, float z) {
        Vector4f n = view.transform(new Vector4f(x, y, z, 0));
        out.normal(n.x(), n.y(), n.z());
        return this;
    }
    @Override public void endVertex() { out.endVertex(); }
    @Override public void defaultColor(int r, int g, int b, int a) { out.defaultColor(r, g, b, a); }
    @Override public void unsetDefaultColor() { out.unsetDefaultColor(); }

    /** pose ที่รับเข้ามาคือมุมมองกล้อง (ก่อนเลื่อนตำแหน่งโลก) */
    static void halves(Entity e, MultiBufferSource buf, PoseStack view, Vec3 eye, float partial, float age) {
        float open = (float) Scenes.smooth(age / 45.0);
        Vec3 pos = e.getPosition(partial).subtract(eye);
        Vector3f point = new Vector3f((float) pos.x, (float) pos.y + e.getBbHeight() / 2, (float) pos.z);
        float gap = (0.15f + e.getBbWidth() * 0.55f) * open;
        @SuppressWarnings("unchecked")
        EntityRenderer<Entity> renderer = (EntityRenderer<Entity>) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
        drawing = true;
        for (int side = -1; side <= 1; side += 2) {
            Vector3f shift = new Vector3f(NORMAL).mul(side * gap).add(side * gap * 0.5f, 0, 0);
            Matrix4f matrix = view.last().pose();
            int sliceSide = side; // ค่าคงที่ของรอบนี้ ให้ lambda ใช้ได้
            MultiBufferSource sliced = type -> new Slicer(buf.getBuffer(type), matrix, point, shift, sliceSide);
            PoseStack world = new PoseStack();
            world.translate(pos.x, pos.y, pos.z);
            renderer.render(e, e.getViewYRot(partial), partial, world, sliced, 0xF000F0);
        }
        drawing = false;
    }
}
