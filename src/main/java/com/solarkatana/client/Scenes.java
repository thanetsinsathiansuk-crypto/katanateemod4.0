package com.solarkatana.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.solarkatana.Timeline;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import java.util.Random;

import static com.solarkatana.client.Geo.*;

/** ฉากในโลก: คลื่นดาบ เครื่องบิน ดาบ 100 เล่ม ตัวละคร และระเบิด */
final class Scenes {

    /** คลื่นฟันเสี้ยวจันทร์บาง ปลายแหลม */
    static void wave(MultiBufferSource buf, PoseStack pose, Vec3 origin, Vec3 f, long seed, float t) {
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        Matrix4f m = pose.last().pose();
        Vec3 s = f.cross(Math.abs(f.y) > 0.98 ? v(1, 0, 0) : v(0, 1, 0)).normalize();
        Vec3 up = s.cross(f).normalize();
        double roll = new Random(seed).nextDouble() * 0.5 - 0.25; // เอียงเฉพาะภาพเล็กน้อย
        float fade = Math.min(1, (Timeline.WAVE_LIFE - t) / 7f);
        int[] colors = {0xffffff, 0xffb327, 0xff2d2d};
        for (int layer = 0; layer < 3; layer++) {
            double front = t * Timeline.WAVE_SPEED - layer * 0.55;
            Vec3 lastA = null, lastB = null;
            for (int i = 0; i <= 32; i++) {
                double u = -1 + i / 16.0, thick = (1.5 + layer * 0.2) * Math.pow(Math.max(0, 1 - u * u), 1.6);
                Vec3 a = origin.add(s.scale(u * Timeline.WAVE_HALF)).add(up.scale(u * Timeline.WAVE_HALF * roll))
                        .add(f.scale(front - 4.5 * u * u));
                Vec3 b = a.subtract(f.scale(thick));
                if (lastA != null) quad(g, m, lastA, a, b, lastB, colors[layer], fade * (0.95f - layer * 0.3f));
                lastA = a;
                lastB = b;
            }
        }
        for (int side = -1; side <= 1; side += 2) { // ปลายแหลมลากหาง
            Vec3 tip = origin.add(s.scale(side * Timeline.WAVE_HALF)).add(up.scale(side * Timeline.WAVE_HALF * roll))
                    .add(f.scale(t * Timeline.WAVE_SPEED - 4.5));
            streak(g, m, tip, tip.subtract(f.scale(7)), 0.07, 0xffd27a, fade);
        }
    }

    static Vec3 planePos(Vec3 center, Vec3 dir, float t) {
        return center.add(dir.scale(-260 + 520 * (t - 5) / 125.0)).add(0, 75, 0);
    }

    static void plane(MultiBufferSource buf, PoseStack pose, Vec3 pos, Vec3 f, float t) {
        VertexConsumer c = buf.getBuffer(Types.SOLID);
        pose.pushPose();
        pose.translate(pos.x, pos.y, pos.z);
        pose.scale(1.6f, 1.6f, 1.6f);
        pos = Vec3.ZERO;
        Matrix4f m = pose.last().pose();
        Vec3 s = v(-f.z, 0, f.x), up = v(0, 1, 0);
        double[][] hull = {{62, 0.3}, {55, 4}, {44, 6.5}, {20, 7.5}, {-20, 7}, {-45, 4}, {-60, 1}};
        for (int i = 0; i < hull.length - 1; i++)
            beam(c, m, pos.add(f.scale(hull[i][0])), pos.add(f.scale(hull[i + 1][0])), hull[i][1], hull[i][1], hull[i + 1][1], hull[i + 1][1], 0x39404f);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 sd = s.scale(side);
            Vec3 root = pos.add(f.scale(8)).add(sd.scale(5)), tip = pos.add(f.scale(-28)).add(sd.scale(66)).add(0, 4, 0);
            beam(c, m, root, tip, 14, 1.6, 4, 0.5, 0x4a5366);
            beam(c, m, tip, tip.add(f.scale(-4)).add(0, 9, 0), 2.5, 0.5, 1, 0.3, 0xb3122e);
            beam(c, m, pos.add(f.scale(-46)).add(sd.scale(3)), pos.add(f.scale(-60)).add(sd.scale(26)).add(0, 2, 0), 7, 0.8, 2.5, 0.3, 0x4a5366);
            beam(c, m, pos.add(f.scale(-44)).add(sd.scale(3)), pos.add(f.scale(-60)).add(sd.scale(10)).add(up.scale(22)), 0.6, 8, 0.4, 3, 0xb3122e);
            for (double off : new double[]{22, 40}) {
                Vec3 e = pos.add(sd.scale(off)).add(f.scale(6 - off * 0.55)).add(0, -3.5 + off * 0.05, 0);
                beam(c, m, e.add(f.scale(9)), e.add(f.scale(-9)), 3.2, 3.2, 2.2, 2.2, 0x20242e);
                beam(c, m, e.add(f.scale(9.2)), e.add(f.scale(8.6)), 2.4, 2.4, 2.4, 2.4, 0x0a0c10);
            }
            beam(c, m, pos.add(f.scale(40)).add(sd.scale(6.6)).add(0, 1, 0), pos.add(f.scale(-25)).add(sd.scale(7.2)).add(0, 1, 0), 0.25, 0.6, 0.25, 0.6, 0x7fe9ff);
        }
        beam(c, m, pos.add(f.scale(52)).add(0, 3.5, 0), pos.add(f.scale(42)).add(0, 6.6, 0), 2.6, 0.8, 4, 1, 0x7fe9ff);
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        for (int side = -1; side <= 1; side += 2)
            for (double off : new double[]{22, 40}) {
                Vec3 e = pos.add(s.scale(side * off)).add(f.scale(-3 - off * 0.55)).add(0, -3.5 + off * 0.05, 0);
                double len = 24 + 5 * Math.sin(t * 2 + off);
                streak(g, m, e.add(f.scale(3)), e.add(f.scale(-len)), 2.4, 0x2f8cff, 0.7f);
                streak(g, m, e.add(f.scale(2)), e.add(f.scale(-len * 0.6)), 1.0, 0xffffff, 0.9f);
                streak(g, m, e, e.add(f.scale(-130)), 0.6, 0xbfd8ff, 0.25f);
            }
        pose.popPose();
    }

    static void swords(MultiBufferSource buf, PoseStack pose, Vec3 center, Vec3 dir, long seed, float t) {
        for (int i = 0; i < 100; i++) {
            float drop = 30 + i * 0.8f;
            if (t < drop) continue;
            double k = Math.min(1, (t - drop) / 34.0), e = k * (2 - k);
            Vec3 from = planePos(center, dir, drop), to = center.add(Timeline.sword(seed, i, t));
            Vec3 p = from.lerp(to, e);
            Random r = new Random(seed + i * 131L);
            // มุมเอียงสุ่มของแต่ละเล่ม หมุนช้าๆ ระหว่างร่วง
            float rx = r.nextFloat() * 360, ry = r.nextFloat() * 360, rz = r.nextFloat() * 360;
            float tumble = t * (r.nextFloat() - 0.5f) * 0.5f + (float) (1 - e) * 720;
            pose.pushPose();
            pose.translate(p.x, p.y - 0.5, p.z);
            pose.mulPose(Axis.YP.rotationDegrees(ry));
            pose.mulPose(Axis.XP.rotationDegrees(rx + tumble));
            pose.mulPose(Axis.ZP.rotationDegrees(rz));
            pose.scale(6, 6, 6);
            pose.translate(0, -0.49, 0);
            Geo.katana(buf, pose, t + i);
            pose.popPose();
            VertexConsumer g = buf.getBuffer(Types.GLOW);
            for (int s = -1; s <= 1; s++) { // เส้นลมด้านบน บอกว่ากำลังร่วง
                Vec3 top = p.add(s * 1.4, 4 + (s == 0 ? 1.5 : 0), s * 0.7);
                streak(g, pose.last().pose(), top, top.add(0, 3.5, 0), 0.07, 0xbfe4ff, 0.5f);
            }
            if (k < 1) streak(g, pose.last().pose(), p, p.lerp(from, 0.15), 0.35, 0xffa624, 0.7f);
        }
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        Random r = new Random(seed + 9);
        if (t > Timeline.SLASH && t < Timeline.DIVE) // ฝุ่นละอองร่วงช้าในอากาศ
            for (int i = 0; i < 500; i++) {
                Vec3 p = center.add(r.nextDouble() * 220 - 110, 60 - (r.nextDouble() * 90 + t * 0.06) % 90, r.nextDouble() * 220 - 110);
                streak(g, pose.last().pose(), p, p.add(0, 0.7, 0), 0.09, 0xd8ecff, 0.7f);
            }
    }

    static double smooth(double k) {
        k = Math.max(0, Math.min(1, k));
        return k * k * k * (k * (k * 6 - 15) + 10);
    }

    /** สัดส่วนเวลาที่ยืนบนดาบก่อน/หลังพุ่ง */
    static double perch(int i) { return i < Timeline.SLOW_HITS ? 0.24 : i < Timeline.MID_HITS ? 0.18 : 0.08; }

    static float launch(int i) {
        return i == 0 ? Timeline.SLASH : (float) (Timeline.hitStart(i) + perch(i) * (Timeline.hitStart(i + 1) - Timeline.hitStart(i)));
    }

    /** ความคืบหน้าการพุ่งครั้งที่ i (0 = ยังยืนบนดาบต้นทาง, 0.5 = ฟัน, 1 = ถึงดาบปลายทาง) */
    static double progress(int i, float t) {
        float a = Timeline.hitStart(i), b = Timeline.hitStart(i + 1);
        double raw = (t - a) / (b - a), p = i == 0 ? 0 : perch(i);
        double k = Math.max(0, Math.min(1, (raw - p) / (1 - 2 * p)));
        return i < Timeline.SLOW_HITS ? k + 0.72 * Math.sin(2 * Math.PI * k) / (2 * Math.PI) : k;
    }

    static Vec3 stand(Vec3 ground, Vec3 dir) { return ground.subtract(dir.scale(3)); }

    static Vec3 hero(Vec3 ground, Vec3 dir, long seed, float t) {
        Vec3 center = ground.add(0, Timeline.LIFT_HEIGHT, 0), stand = stand(ground, dir);
        if (t < Timeline.LIFT - 14) return ground.subtract(dir.scale(9));
        if (t < Timeline.LIFT + 14) { // วิ่งเข้าไปเตะเสยแล้วลงยืน
            double in = smooth((t - Timeline.LIFT + 14) / 14.0), out = smooth((t - Timeline.LIFT) / 14.0);
            Vec3 hit = ground.subtract(dir.scale(1.2)).add(0, 0.6, 0);
            return t < Timeline.LIFT ? ground.subtract(dir.scale(9)).lerp(hit, in) : hit.lerp(stand, out);
        }
        if (t < Timeline.SLASH) return stand;
        if (t < Timeline.DIVE) {
            int i = Timeline.hitAt(t);
            Vec3 from = i == 0 ? stand : center.add(Timeline.sword(seed, i, t));
            return bezier(from, center, center.add(Timeline.sword(seed, i + 1, t)), progress(i, t));
        }
        Vec3 land = ground.add(dir.scale(8)), high = center.scale(2).subtract(land);
        if (t < Timeline.DIVE + 30)
            return center.add(Timeline.sword(seed, Timeline.HITS, Timeline.DIVE)).lerp(high, smooth((t - Timeline.DIVE) / 30.0));
        return high.lerp(land, smooth((t - Timeline.STRIKE + 6) / 12.0));
    }

    /** โค้งที่ผ่านจุด mid ตอน k = 0.5 */
    private static Vec3 bezier(Vec3 a, Vec3 mid, Vec3 b, double k) {
        Vec3 ctrl = mid.scale(2).subtract(a.add(b).scale(0.5));
        return a.scale((1 - k) * (1 - k)).add(ctrl.scale(2 * k * (1 - k))).add(b.scale(k * k));
    }

    /** วงแหวน sonic boom ตั้งฉากกับทิศพุ่ง พร้อมกรวยไอน้ำ */
    static void sonic(VertexConsumer g, Matrix4f m, Vec3 c, Vec3 n, float age, double size) {
        if (age < 0 || age > 12) return;
        Vec3 u = n.cross(Math.abs(n.y) > 0.9 ? v(1, 0, 0) : v(0, 1, 0)).normalize(), w = n.cross(u).normalize();
        float al = 1 - age / 12;
        for (int layer = 0; layer < 3; layer++) {
            double r = size * (0.4 + age * (0.55 - layer * 0.13)), thick = size * 0.18 * al + 0.05;
            Vec3 o = c.subtract(n.scale(layer * size * 0.9));
            for (int i = 0; i < 40; i++) {
                double a = Math.PI * i / 20, b = Math.PI * (i + 1) / 20;
                Vec3 da = u.scale(Math.cos(a)).add(w.scale(Math.sin(a))), db = u.scale(Math.cos(b)).add(w.scale(Math.sin(b)));
                quad(g, m, o.add(da.scale(r)), o.add(db.scale(r)), o.add(db.scale(r + thick)), o.add(da.scale(r + thick)), 0xffffff, al * 0.85f);
                quad(g, m, o.add(da.scale(r + thick)), o.add(db.scale(r + thick)), o.add(db.scale(r + thick * 3)), o.add(da.scale(r + thick * 3)), 0x70c0ff, al * 0.35f);
                if (layer == 0 && i % 2 == 0) quad(g, m, o.add(da.scale(r * 0.2)).add(n.scale(size * 2)), o.add(db.scale(r * 0.2)).add(n.scale(size * 2)), o.add(db.scale(r)), o.add(da.scale(r)), 0xcfe8ff, al * 0.25f);
            }
        }
    }

    /** sonic boom ทุกครั้งที่ถีบตัวออกจากดาบ, รอยแตกพื้น, เส้นตอนเตะ และอากาศช่วงสโลว์ */
    static void impacts(MultiBufferSource buf, PoseStack pose, Vec3 ground, Vec3 dir, long seed, float t) {
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        Matrix4f m = pose.last().pose();
        Vec3 center = ground.add(0, Timeline.LIFT_HEIGHT, 0);
        if (t >= Timeline.SLASH && t < Timeline.DIVE + 12) {
            int now = Timeline.hitAt(Math.min(t, Timeline.DIVE - 0.01f));
            for (int i = Math.max(0, now - 3); i <= now; i++) {
                float at = launch(i);
                if (t < at) continue;
                Vec3 p = hero(ground, dir, seed, at), n = hero(ground, dir, seed, at + 0.6f).subtract(p);
                if (n.lengthSqr() < 0.001) n = center.subtract(p);
                sonic(g, m, p.add(0, 1, 0), n.normalize(), t - at, i == 0 ? 7 : 3.5);
                float mid = (Timeline.hitStart(i) + Timeline.hitStart(i + 1)) / 2;
                if (i < Timeline.MID_HITS) sonic(g, m, center, center.subtract(p).normalize(), t - mid, 4);
            }
        }
        sonic(g, m, ground.add(0, 1, 0), v(0, 1, 0), t - Timeline.LIFT, 4); // แรงเตะ
        sonic(g, m, center, v(0, 1, 0), t - Timeline.LIFT - 28, 3);
        Vec3 high = center.scale(2).subtract(ground.add(dir.scale(8)));
        sonic(g, m, center, center.subtract(high).normalize(), (t - Timeline.STRIKE) * 0.6f, 9);
        if (t > Timeline.LIFT && t < Timeline.LIFT + 30)
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                Vec3 p = ground.add(Math.cos(a) * 1.5, (t - Timeline.LIFT) * 0.5, Math.sin(a) * 1.5);
                streak(g, m, p, p.add(0, 14, 0), 0.12, 0xfff0c0, 1 - (t - Timeline.LIFT) / 30);
            }
        float since = t - Timeline.SLASH;
        if (since >= 0 && t < Timeline.LAND) { // พื้นแตกร้าว + เศษหินกระเด็น
            VertexConsumer solid = buf.getBuffer(Types.SOLID);
            Vec3 c = stand(ground, dir).add(0, -0.8, 0);
            Random r = new Random(seed);
            for (int i = 0; i < 18; i++) {
                double a = i * Math.PI / 9;
                Vec3 last = c;
                for (int k = 1; k <= 7; k++) {
                    a += r.nextDouble() * 0.7 - 0.35;
                    Vec3 next = last.add(Math.cos(a) * 2.2 * Math.min(1, since / 5), 0, Math.sin(a) * 2.2 * Math.min(1, since / 5));
                    beam(solid, m, last, next, 0.45 - k * 0.05, 0.08, 0.4 - k * 0.05, 0.08, 0x0c0908);
                    streak(buf.getBuffer(Types.GLOW), m, last.add(0, 0.15, 0), next.add(0, 0.15, 0), 0.08, 0xff6a10, Math.max(0, 1 - since / 120));
                    solid = buf.getBuffer(Types.SOLID);
                    last = next;
                }
            }
            for (int i = 0; i < 70; i++) {
                double a = r.nextDouble() * Math.PI * 2, sp = 0.1 + r.nextDouble() * 0.5, vy = 0.3 + r.nextDouble() * 0.8, size = 0.2 + r.nextDouble();
                double time = Math.min(since, 14) + Math.max(0, since - 14) * 0.08; // ช้าลงตอนสโลว์
                Vec3 p = c.add(Math.cos(a) * sp * time * 2, vy * time - 0.025 * time * time, Math.sin(a) * sp * time * 2);
                if (p.y > c.y - 1 && since < 140) beam(solid, m, p, p.add(size * Math.cos(time * 0.3 + i), size, size * Math.sin(time * 0.2)), size / 2, size / 2, size / 3, size / 3, 0x54402e);
            }
        }
    }

    static void slashes(MultiBufferSource buf, PoseStack pose, Vec3 ground, long seed, float t) {
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        Matrix4f m = pose.last().pose();
        Vec3 center = ground.add(0, Timeline.LIFT_HEIGHT + 1, 0);
        for (int i = 0; i < Timeline.HITS; i++) {
            float age = t - (Timeline.hitStart(i) + Timeline.hitStart(i + 1)) / 2;
            if (age < 0) break;
            Random r = new Random(seed + i);
            Vec3 d = v(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
            double len = 14 + r.nextDouble() * 20;
            if (age < 9) {
                float a = 1 - age / 9;
                streak(g, m, center.subtract(d.scale(len)), center.add(d.scale(len)), 0.4 * a, i % 2 == 0 ? 0x66d9ff : 0xff3df0, a);
                streak(g, m, center.subtract(d.scale(len * 0.8)), center.add(d.scale(len * 0.8)), 0.14, 0xffffff, a);
                ring(g, m, center, age * 0.8, 0.4, 0.3, 0xffffff, a * 0.5f);
            } else if (t < Timeline.DIVE + 14) { // รอยฟันค้างกลางอากาศ
                streak(g, m, center.subtract(d.scale(len * 0.5)), center.add(d.scale(len * 0.5)), 0.04, 0x9fdcff, 0.45f);
            }
        }
    }

    static void explosion(MultiBufferSource buf, PoseStack pose, Vec3 c, float age, float life, double radius, long seed) {
        if (age < 0 || age > life) return;
        double k = 1 - Math.pow(1 - age / life, 3);
        float a = 1 - age / life;
        Matrix4f m = pose.last().pose();
        VertexConsumer solid = buf.getBuffer(Types.SOLID);
        Random r = new Random(seed);
        for (int i = 0; i < 160; i++) { // เศษหินปลิว
            double ang = r.nextDouble() * Math.PI * 2, sp = 0.3 + r.nextDouble() * 1.4, vy = 0.4 + r.nextDouble() * 1.8;
            Vec3 p = c.add(Math.cos(ang) * sp * age, vy * age - 0.03 * age * age, Math.sin(ang) * sp * age);
            double size = 0.3 + r.nextDouble() * 1.2;
            if (p.y > c.y - 2) beam(solid, m, p, p.add(size * Math.cos(age * 0.4 + i), size, size * Math.sin(age * 0.4 + i)), size / 2, size / 2, size / 2, size / 2, i % 4 == 0 ? 0xff6a00 : 0x2b211d);
        }
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        sphere(g, m, c, radius * k * 0.25, 0xffffff, a, 0);
        sphere(g, m, c, radius * k * 0.5, 0xffb020, a * 0.6f, 0);
        sphere(g, m, c, radius * k * 0.75, 0xff4a10, a * 0.4f, 0);
        sphere(g, m, c, radius * k, 0x8a1cff, a * 0.25f, 0);
        for (int i = 0; i < 4; i++)
            ring(g, m, c.add(0, 0.5 + i * 9 * k, 0), radius * Math.min(1, k * (1.15 - i * 0.18)), 7, 4 - i * 0.5, i % 2 == 0 ? 0xffe39a : 0xff5a1f, a);
        streak(g, m, c.add(0, -10, 0), c.add(0, 40 + 180 * k, 0), 12 * a + 0.5, 0xffd27a, a);
        streak(g, m, c.add(0, -10, 0), c.add(0, 40 + 220 * k, 0), 4 * a + 0.2, 0xffffff, a);
        for (int i = 0; i < 40; i++) {
            Vec3 d = v(r.nextGaussian(), Math.abs(r.nextGaussian()), r.nextGaussian()).normalize();
            streak(g, m, c.add(d.scale(radius * k * 0.2)), c.add(d.scale(radius * k * (0.6 + r.nextDouble() * 0.5))), 1.2 * a, 0xffc060, a * 0.8f);
        }
    }

    /** วงเวทย์ โซ่ตรึงเป้า ลำแสง สายฟ้า และดาบยักษ์ของสกิล V */
    static void arena(MultiBufferSource buf, PoseStack pose, Vec3 o, Vec3 dir, long seed, float t) {
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        Matrix4f m = pose.last().pose();
        Vec3 c = o.add(0, Timeline.LIFT_HEIGHT, 0);
        if (t < Timeline.STRIKE) {
            double grow = smooth(t / 30.0);
            for (int i = 1; i <= 4; i++)
                ring(g, m, o.add(0, 0.15 * i, 0), grow * i * 11, 0.6, 0.6, i % 2 == 0 ? 0xff3060 : 0xffb830, 0.8f);
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8 + t * 0.03, b = a + Math.PI * 0.75;
                streak(g, m, o.add(Math.cos(a) * 44 * grow, 0.3, Math.sin(a) * 44 * grow), o.add(Math.cos(b) * 44 * grow, 0.3, Math.sin(b) * 44 * grow), 0.2, 0xff8030, 0.7f);
            }
            Vec3 at = o.add(0, (1 - Math.pow(1 - Math.max(0, Math.min(1, (t - Timeline.LIFT) / 30.0)), 3)) * Timeline.LIFT_HEIGHT + 1, 0);
            for (int i = 0; i < 6; i++) { // โซ่พลังงาน
                double a = i * Math.PI / 3 + t * 0.02;
                Vec3 from = o.add(Math.cos(a) * 11, 0, Math.sin(a) * 11);
                for (int k = 0; k < 14; k++)
                    streak(g, m, from.lerp(at, k / 14.0), from.lerp(at, (k + 0.8) / 14.0), k % 2 == 0 ? 0.25 : 0.12, 0x9a50ff, 0.9f);
            }
            for (int i = 0; i < 3; i++) ring(g, m, at.add(0, Math.sin(t * 0.15 + i * 2) * 1.5, 0), 2.5 + i, 0.25, 0.25, 0x60e0ff, 0.9f);
        }
        if (t > 60 && t < Timeline.LIFT) // สายฟ้าจากท้องฟ้าลงดาบ
            for (int i = 0; i < 5; i++) {
                Random r = new Random(seed + i + (int) (t / 2) * 97L);
                Vec3 end = c.add(Timeline.node(seed, r.nextInt(100))), last = end.add(0, 90, 0);
                for (int k = 1; k <= 8; k++) {
                    Vec3 next = end.add(k < 8 ? r.nextGaussian() * 4 : 0, 90 - k * 90 / 8.0, k < 8 ? r.nextGaussian() * 4 : 0);
                    streak(g, m, last, next, 0.45, 0x80c0ff, 0.9f);
                    streak(g, m, last, next, 0.12, 0xffffff, 1);
                    last = next;
                }
            }
        for (int i = 0; i < Timeline.SLOW_HITS; i++) { // คลื่นกระแทกทุกจังหวะสโลว์
            float age = t - (Timeline.hitStart(i) + Timeline.hitStart(i + 1)) / 2;
            if (age > 0 && age < 16) {
                ring(g, m, c, age * 4, 1.5, 0.8, 0xffffff, 1 - age / 16);
                sphere(g, m, c, age * 1.2, i % 2 == 0 ? 0x40b0ff : 0xff40c0, 0.25f * (1 - age / 16), -Math.PI / 2);
            }
        }
        if (t > Timeline.STRIKE - 10 && t < Timeline.STRIKE + 40) { // รอยคมจากดาบในมือ
            float al = 1 - Math.max(0, t - Timeline.STRIKE - 10) / 30f;
            for (int i = 0; i < 40; i++) {
                float t0 = Math.min(t, Timeline.STRIKE + 10) - i * 0.5f, t1 = t0 - 0.5f;
                if (t1 < Timeline.STRIKE - 10) break;
                Vec3 a = hero(o, dir, seed, t0).add(0, 1.4, 0), b = hero(o, dir, seed, t1).add(0, 1.4, 0);
                double wa = 4.5 * (1 - i / 40.0), wb = 4.5 * (1 - (i + 1) / 40.0);
                quad(g, m, a.add(0, wa, 0), b.add(0, wb, 0), b, a, 0xffa030, al * 0.8f);
                quad(g, m, a, b, b.add(0, -wb * 0.5, 0), a.add(0, -wa * 0.5, 0), 0xff2050, al * 0.7f);
                streak(g, m, a, b, 0.35, 0xffffff, al);
            }
        }
        if (t > Timeline.STRIKE + 30 && t < Timeline.LAND) { // พลังจากดาบทุกเล่มไหลเข้ารอยผ่า
            double k = (t - Timeline.STRIKE - 30) / (Timeline.LAND - Timeline.STRIKE - 30);
            for (int i = 0; i < 100; i += 2) {
                Vec3 from = c.add(Timeline.sword(seed, i, t));
                double at = (k * 3 + i * 0.037) % 1;
                streak(g, m, from.lerp(c, at), from.lerp(c, Math.min(1, at + 0.12)), 0.3, i % 4 == 0 ? 0xffffff : 0xff5030, (float) k);
                streak(g, m, from.add(0, -4, 0), from.add(0, 4 + 40 * k, 0), 0.25, 0xffc040, (float) k * 0.6f);
            }
            sphere(g, m, c, 2 + 6 * k + Math.sin(t * 0.9), 0xff6020, 0.25f, -Math.PI / 2);
        }
        float cut = t - Timeline.STRIKE;
        if (cut >= 0 && t < Timeline.LAND + 4) { // รอยผ่าครึ่งเรืองแสง
            Vec3 n = v(0.35, 1, 0).normalize(), along = v(n.y, -n.x, 0), mid = c.add(0, 1, 0);
            double len = 26 * smooth(cut / 5.0);
            VertexConsumer glow = buf.getBuffer(Types.GLOW);
            streak(glow, m, mid.subtract(along.scale(len)), mid.add(along.scale(len)), 0.12 + 0.6 * Math.max(0, 1 - cut / 14), 0xffffff, 1);
            streak(glow, m, mid.subtract(along.scale(len * 0.8)), mid.add(along.scale(len * 0.8)), 0.45, 0xff2040, 0.55f);
            Random r = new Random(seed + 3);
            for (int i = 0; i < 80; i++) {
                Vec3 d = along.scale(r.nextGaussian()).add(v(0, 0, r.nextGaussian())).normalize();
                Vec3 p = mid.add(d.scale(1 + Math.min(cut, 12) * r.nextDouble() * 0.7 + cut * 0.04));
                streak(glow, m, p, p.add(d.scale(0.8)), 0.08, i % 3 == 0 ? 0xffffff : 0xff4060, 0.9f);
            }
        }
    }

    /** สกิล C: ออร่าชาร์จ ใบดาบยักษ์ และคลื่นฟันกว้าง 200 */
    static void sweep(MultiBufferSource buf, PoseStack pose, Vec3 o, Vec3 f, long seed, float t) {
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        Matrix4f m = pose.last().pose();
        Vec3 flat = v(f.x, 0, f.z).normalize(), side = v(-flat.z, 0, flat.x), up = side.cross(f).normalize();
        Random r = new Random(seed);
        boolean charging = t < Timeline.SWING;
        if (charging) {
            for (int i = 0; i < 90; i++) {
                double a = r.nextDouble() * Math.PI * 2, rad = 2 + r.nextDouble() * 22, h = (r.nextDouble() * 30 + t * 0.9) % 30;
                Vec3 p = o.add(Math.cos(a) * rad, h, Math.sin(a) * rad);
                streak(g, m, p, p.add(0, 2 + r.nextDouble() * 4, 0), 0.08, i % 2 == 0 ? 0xffa030 : 0xff3050, 0.9f);
            }
            for (int i = 0; i < 4; i++) ring(g, m, o.add(0, 0.2, 0), 22 - (t * 0.8 + i * 5.5) % 22, 0.5, 0.5, 0xffc040, 0.8f);
            double len = 70 * smooth((t - 14) / 24.0);
            Vec3 base = o.add(0, 6, 0);
            streak(g, m, base, base.add(0, len, 0), 3.2, 0xff6a10, 0.7f);
            streak(g, m, base, base.add(0, len, 0), 0.9, 0xffffff, 1);
        }
        float age = t - Timeline.SWING;
        if (age < -2 || age > 90) return;
        double front = Math.max(1, age * Timeline.SWEEP_SPEED);
        if (front <= Timeline.SWEEP_LENGTH) {
            int[] colors = {0xffffff, 0xffc030, 0xff3a20, 0x8a20ff};
            for (int layer = 0; layer < 4; layer++) {
                Vec3 lastA = null, lastB = null;
                for (int i = 0; i <= 80; i++) {
                    double u = -1 + i / 40.0, thin = Math.pow(Math.max(0, 1 - u * u), 1.3);
                    Vec3 a = o.add(side.scale(u * Timeline.SWEEP_HALF)).add(f.scale(front - layer * 2.5 - 18 * u * u)).add(0, 4, 0);
                    // แผ่นคลื่นเอียงตามทิศเล็ง
                    Vec3 b = a.subtract(f.scale(9 * thin));
                    if (lastA != null) {
                        quad(g, m, lastA.add(up.scale(-0.3)), a.add(up.scale(-0.3)), b, lastB, colors[layer], 0.85f - layer * 0.17f);
                        quad(g, m, lastA.add(up.scale(4 * thin)), a.add(up.scale(4 * thin)), a.add(up.scale(-4 * thin)), lastA.add(up.scale(-4 * thin)), colors[layer], 0.6f - layer * 0.12f);
                    }
                    lastA = a;
                    lastB = b;
                }
            }
        }
        VertexConsumer solid = buf.getBuffer(Types.SOLID);
        for (int i = 0; i < 350; i++) { // เศษบล็อกกระเด็น
            double s = (r.nextDouble() * 2 - 1) * Timeline.SWEEP_HALF, d = r.nextDouble() * Timeline.SWEEP_LENGTH;
            double life = age - d / Timeline.SWEEP_SPEED, vy = 0.5 + r.nextDouble(), size = 0.4 + r.nextDouble();
            if (life < 0 || life > 30) continue;
            Vec3 p = o.add(0, 4, 0).add(side.scale(s)).add(f.scale(d + life * 0.7)).add(0, vy * life - 0.04 * life * life, 0);
            beam(solid, m, p, p.add(size * Math.cos(life * 0.4), size, size * Math.sin(life * 0.4)), size / 2, size / 2, size / 2, size / 2, i % 3 == 0 ? 0x6b4a2f : 0x4a4a50);
        }
        g = buf.getBuffer(Types.GLOW);
        for (int i = 0; i < 90; i++) { // เสาพลังงานปะทุตามหลังคลื่น
            double d = 10 + r.nextDouble() * (Timeline.SWEEP_LENGTH - 10), s = (r.nextDouble() * 2 - 1) * Timeline.SWEEP_HALF;
            double life = age - d / Timeline.SWEEP_SPEED;
            if (life < 0 || life > 24) continue;
            Vec3 base = o.add(0, 4, 0).add(f.scale(d)).add(side.scale(s));
            float al = (float) (1 - life / 24);
            streak(g, m, base.add(0, -5, 0), base.add(0, 20 + life * 2.5, 0), 1.6 * al, 0xff7020, al);
            streak(g, m, base.add(0, -5, 0), base.add(0, 14 + life * 2, 0), 0.4 * al, 0xffffff, al);
            ring(g, m, base, life * 0.7, 0.6, 0.4, 0xffc050, al);
        }
        double fade = Math.max(0, 1 - age / 90);
        for (int i = 0; i <= 20; i++) {
            Vec3 a = o.add(0, 4, 0).add(side.scale((i - 10) * Timeline.SWEEP_HALF / 10));
            streak(g, m, a, a.add(f.scale(Math.min(front, Timeline.SWEEP_LENGTH))), 0.35, 0xff7a18, (float) fade);
        }
    }
}
