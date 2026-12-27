package com.solarkatana.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.solarkatana.Timeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import static com.solarkatana.client.Geo.*;

/** อนิเมชั่นตัวละคร: คีย์เฟรมแบบ spline + หน่วงนุ่มทุกข้อต่อ */
final class Hero {
    // แขนขวา xyz, แขนซ้าย xyz, ขาขวา xyz, ขาซ้าย xyz, บิดลำตัว, ก้มหัว, เอนตัว(องศา)
    private static final float[] IDLE = {-0.3f, -0.2f, 0.35f, -0.2f, 0.1f, -0.3f, -0.1f, 0, 0.08f, 0.1f, 0, -0.08f, 0, 0, 0};
    private static final float[] PERCH = {-0.6f, -0.5f, 0.9f, -1.0f, 0.4f, -0.5f, -1.4f, 0.35f, 0.1f, 0.7f, -0.2f, -0.1f, -0.3f, -0.3f, 25};
    private static final float[] WIND = {-1.4f, 1.6f, 0.6f, -1.3f, 0.6f, 0, -0.8f, 0, 0.1f, 0.9f, 0, -0.1f, 0.9f, 0, -35};
    private static final float[] CUT = {-1.5f, -1.4f, 0.2f, 0.7f, -0.4f, -1.2f, 0.8f, 0, 0.1f, -0.9f, 0, -0.1f, -0.9f, -0.2f, -55};
    private static final float[] OVER = {-3.1f, 0.2f, 0.2f, -3.0f, -0.2f, -0.2f, 0.4f, 0, 0.2f, 0.7f, 0, -0.2f, 0, -0.5f, 20};
    private static final float[] DOWN = {-0.4f, -0.3f, 0.1f, -0.5f, 0.3f, -0.1f, -1.2f, 0, 0.1f, 0.6f, 0, -0.1f, 0, 0.3f, -65};
    private static final float[] LOW = {0.9f, 0.4f, 0.8f, -1.2f, -0.3f, -0.4f, -1.1f, 0, 0.1f, 0.5f, 0, -0.1f, 0.6f, -0.4f, -45};
    private static final float[] RISE = {-2.7f, -0.6f, 0.5f, 0.8f, 0, -0.9f, -0.2f, 0, 0.1f, 0.9f, 0, -0.1f, -0.6f, -0.4f, -10};
    private static final float[] SPREAD = {-0.2f, 0, 1.9f, -0.2f, 0, -1.9f, 0.5f, 0, 0.3f, -0.4f, 0, -0.3f, 0, -0.2f, -20};
    private static final float[] TUCK = {-1.8f, -0.5f, 0.1f, -1.8f, 0.5f, -0.1f, -1.9f, 0, 0.1f, -1.6f, 0, -0.1f, 0.3f, 0.5f, -30};
    private static final float[] KICK = {0.9f, 0.3f, 0.9f, -1.0f, -0.3f, -1.0f, -2.7f, 0.1f, 0.1f, 0.3f, 0, -0.1f, 0.3f, -0.3f, 30};
    private static final float[] RUN_A = {1.0f, 0, 0.3f, -1.0f, 0, -0.3f, -1.1f, 0, 0, 1.1f, 0, 0, 0.2f, -0.3f, -35};
    private static final float[] RUN_B = {-0.8f, -0.3f, 0.3f, 1.0f, 0, -0.3f, 1.1f, 0, 0, -1.1f, 0, 0, -0.2f, -0.3f, -35};
    private static final float[][][] STYLES = {
            {PERCH, OVER, TUCK, OVER, DOWN, SPREAD, PERCH},
            {PERCH, WIND, WIND, CUT, CUT, SPREAD, PERCH},
            {PERCH, LOW, LOW, RISE, RISE, SPREAD, PERCH},
            {PERCH, TUCK, WIND, CUT, DOWN, PERCH}};

    private static final float[] cur = IDLE.clone();
    private static float curYaw, lastT = 1e9f;

    private static float[] spline(float[][] keys, double k) {
        double x = Math.max(0, Math.min(1, k)) * (keys.length - 1);
        int i = Math.min((int) x, keys.length - 2);
        float u = (float) (x - i);
        float[] p0 = keys[Math.max(0, i - 1)], p1 = keys[i], p2 = keys[i + 1], p3 = keys[Math.min(keys.length - 1, i + 2)], out = new float[p1.length];
        for (int j = 0; j < out.length; j++)
            out[j] = 0.5f * (2 * p1[j] + (p2[j] - p0[j]) * u + (2 * p0[j] - 5 * p1[j] + 4 * p2[j] - p3[j]) * u * u + (3 * p1[j] - p0[j] - 3 * p2[j] + p3[j]) * u * u * u);
        return out;
    }

    private static float yawOf(Vec3 v) { return (float) Math.toDegrees(Math.atan2(-v.x, v.z)); }

    /** ฉากสกิล V */
    static void cut(AbstractClientPlayer p, MultiBufferSource buf, PoseStack pose, Vec3 ground, Vec3 dir, long seed, float t) {
        Vec3 pos = Scenes.hero(ground, dir, seed, t), center = ground.add(0, Timeline.LIFT_HEIGHT, 0);
        float yaw = yawOf(ground.subtract(pos)), spin = 0, flip = 0, roll = 0;
        float[] target;
        if (t >= Timeline.SLASH && t < Timeline.DIVE) {
            int i = Timeline.hitAt(t);
            double k = Scenes.progress(i, t);
            double raw = (t - Timeline.hitStart(i)) / (Timeline.hitStart(i + 1) - Timeline.hitStart(i));
            float turn = (float) (360 * Scenes.smooth((k - 0.1) / 0.75));
            if (k <= 0 || k >= 1) { // เหยียบดาบ ย่อตัว หันกลับมาหาเป้าหมาย
                target = PERCH;
                yaw = yawOf(center.subtract(pos));
                if (pos.distanceToSqr(center) < 1) yaw = yawOf(dir);
            } else {
                yaw = yawOf(Scenes.hero(ground, dir, seed, t + 0.3f).subtract(Scenes.hero(ground, dir, seed, t - 0.3f)));
                if (i < Timeline.SLOW_HITS) {
                    target = spline(STYLES[i % 4], raw);
                    if (i % 4 == 0) flip = -turn;
                    if (i % 4 == 1) spin = turn;
                    if (i % 4 == 2) roll = turn;
                    if (i % 4 == 3) { spin = -turn; flip = turn; }
                } else {
                    float[][] swing = i % 2 == 0 ? new float[][]{TUCK, WIND, CUT, SPREAD} : new float[][]{TUCK, CUT, WIND, SPREAD};
                    target = spline(swing, k);
                    if (i % 5 == 0) spin = turn;
                    if (i % 7 == 0) roll = turn;
                }
            }
        } else if (t >= Timeline.LIFT - 14 && t < Timeline.LIFT - 4) {
            target = spline(new float[][]{RUN_A, RUN_B}, 0.5 + 0.5 * Math.sin(t * 0.9));
        } else if (t >= Timeline.LIFT - 4 && t < Timeline.LIFT + 14) { // เตะเสยตีลังกา
            target = t < Timeline.LIFT + 8 ? KICK : PERCH;
            flip = (float) (360 * Scenes.smooth((t - Timeline.LIFT + 2) / 15.0));
        } else if (t >= Timeline.LIFT && t < Timeline.SLASH) {
            target = t < Timeline.SLASH - 16 ? WIND : PERCH;
        } else if (t >= Timeline.DIVE) {
            double charge = (t - Timeline.DIVE) / 36.0;
            if (t < Timeline.STRIKE - 6) target = spline(new float[][]{SPREAD, TUCK, OVER, WIND, WIND}, charge);
            else if (t < Timeline.STRIKE + 8) target = CUT;
            else target = t < Timeline.LAND + 30 ? PERCH : IDLE;
            spin = (float) (720 * Scenes.smooth((t - Timeline.DIVE) / 28.0));
            yaw = yawOf(dir);
        } else {
            target = t < 20 ? IDLE : spline(new float[][]{IDLE, OVER, WIND, PERCH}, (t - 20) / 60.0);
        }
        draw(p, buf, pose, pos, yaw, target, spin, flip, roll, t, ground, dir, seed, true);
    }

    /** ฉากสกิล C: ชาร์จพลังแล้วฟันกวาด */
    static void sweep(AbstractClientPlayer p, MultiBufferSource buf, PoseStack pose, Vec3 o, Vec3 dir, float t) {
        float[] target;
        float spin = 0, aim = (float) Math.toDegrees(Math.asin(dir.y)) * 0.6f;
        double hover = 4 * Scenes.smooth((t - 12) / 24.0) * (1 - Scenes.smooth((t - Timeline.SWING - 30) / 20.0));
        if (t < Timeline.SWING - 14) target = spline(new float[][]{IDLE, PERCH, LOW, RISE, OVER, WIND}, t / (double) (Timeline.SWING - 14));
        else if (t < Timeline.SWING + 40) {
            target = spline(new float[][]{WIND, WIND, CUT, CUT}, (t - Timeline.SWING + 14) / 26.0);
            spin = (float) (360 * Scenes.smooth((t - Timeline.SWING + 10) / 18.0));
        } else target = IDLE;
        draw(p, buf, pose, o.add(0, hover, 0), yawOf(dir), target, spin, aim, 0, t, o, dir, 0, false);
    }

    private static void set(ModelPart part, int at) { part.setRotation(cur[at], cur[at + 1], cur[at + 2]); }

    private static void draw(AbstractClientPlayer p, MultiBufferSource buf, PoseStack pose, Vec3 pos, float yaw, float[] target,
                             float spin, float flip, float roll, float t, Vec3 ground, Vec3 dir, long seed, boolean trail) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer r)) return;
        PlayerModel<AbstractClientPlayer> md = r.getModel();
        float dt = t - lastT;
        if (dt < 0 || dt > 10) { System.arraycopy(target, 0, cur, 0, cur.length); curYaw = yaw; dt = 0; }
        lastT = t;
        float ease = (float) (1 - Math.exp(-dt * 0.8));
        for (int i = 0; i < cur.length; i++) cur[i] += (target[i] - cur[i]) * ease;
        curYaw += Mth.wrapDegrees(yaw - curYaw) * ease;

        md.young = false;
        md.setAllVisible(true);
        set(md.rightArm, 0); set(md.leftArm, 3); set(md.rightLeg, 6); set(md.leftLeg, 9);
        md.rightArm.zRot += 0.05f * Mth.sin(t * 0.2f); // หายใจ
        md.leftArm.zRot -= 0.05f * Mth.sin(t * 0.2f);
        md.body.setRotation(0, cur[12], 0);
        md.head.setRotation(cur[13], -cur[12] * 0.5f, 0);
        ModelPart[][] layers = {{md.hat, md.head}, {md.jacket, md.body}, {md.rightSleeve, md.rightArm}, {md.leftSleeve, md.leftArm}, {md.rightPants, md.rightLeg}, {md.leftPants, md.leftLeg}};
        for (ModelPart[] l : layers) l[0].copyFrom(l[1]);

        RenderType skin = RenderType.entityTranslucent(p.getSkinTextureLocation());
        for (int ghost = trail && t > Timeline.LIFT && t < Timeline.LAND ? 4 : 0; ghost >= 0; ghost--) { // ภาพติดตา
            Vec3 at = ghost == 0 ? pos : Scenes.hero(ground, dir, seed, t - ghost * 0.45f);
            if (ghost > 0 && at.distanceToSqr(pos) < 2) continue;
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(Axis.YP.rotationDegrees(180 - curYaw - spin));
            pose.translate(0, 1.35, 0);
            pose.mulPose(Axis.XP.rotationDegrees(cur[14] + flip));
            pose.mulPose(Axis.ZP.rotationDegrees(roll));
            pose.translate(0, -1.35, 0);
            pose.scale(-1.5f, -1.5f, 1.5f);
            pose.translate(0, -1.501, 0);
            float a = ghost == 0 ? 1 : 0.4f - ghost * 0.08f;
            md.renderToBuffer(pose, buf.getBuffer(skin), 0xF000F0, OverlayTexture.NO_OVERLAY, ghost == 0 ? 1 : 0.25f, ghost == 0 ? 1 : 0.7f, 1, a);
            if (ghost == 0) {
                md.rightArm.translateAndRotate(pose);
                pose.translate(-1 / 16.0, 10 / 16.0, 0);
                pose.mulPose(Axis.XP.rotationDegrees(-90));
                pose.mulPose(Axis.YP.rotationDegrees(-90));
                pose.translate(0, 0.17, 0);
                pose.scale(1.4f, 1.4f, 1.4f);
                Geo.katana(buf, pose, t);
                streak(buf.getBuffer(Types.GLOW), pose.last().pose(), v(0, 0.1, 0), v(-0.25, 1.9, 0), 0.07, 0xff8a20, 0.7f);
            }
            pose.popPose();
        }

        VertexConsumer g = buf.getBuffer(Types.GLOW);
        Matrix4f m = pose.last().pose();
        if (trail) for (int i = 0; i < 24; i++) { // ผ้าพันคอพลังงานสองเส้นพลิ้วตาม
            float t0 = t - i * 0.22f, t1 = t0 - 0.22f;
            for (int side = -1; side <= 1; side += 2) {
                Vec3 a = Scenes.hero(ground, dir, seed, t0).add(side * 0.4, 2 + 0.35 * i / 6.0 * Math.sin(t * 0.5 - i * 0.6 + side), side * 0.2);
                Vec3 b = Scenes.hero(ground, dir, seed, t1).add(side * 0.4, 2 + 0.35 * (i + 1) / 6.0 * Math.sin(t * 0.5 - (i + 1) * 0.6 + side), side * 0.2);
                if (a.distanceToSqr(b) < 0.01) { // ตอนยืนนิ่งให้ผ้าปลิวไปด้านหลัง
                    Vec3 back = v(Math.sin(Math.toRadians(curYaw)), -0.05, -Math.cos(Math.toRadians(curYaw))).scale(0.18);
                    a = a.add(back.scale(i));
                    b = a.add(back).add(0, 0.12 * Math.sin(t * 0.5 - i), 0);
                }
                float al = 0.85f * (1 - i / 24f);
                quad(g, m, a, a.add(0, 0.28, 0), b.add(0, 0.25, 0), b, side > 0 ? 0xff2d55 : 0x3ac8ff, al);
            }
        }
        for (int i = 0; i < 24; i++) { // ประกายออร่า
            double a = i * 2.4 + t * 0.25, h = (i * 0.37 + t * 0.09) % 3.5;
            Vec3 s = pos.add(Math.cos(a) * 1.2, h, Math.sin(a) * 1.2);
            streak(g, m, s, s.add(0, 0.9, 0), 0.05, i % 2 == 0 ? 0xffc040 : 0x60d0ff, 0.8f);
        }
    }
}
