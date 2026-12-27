package com.solarkatana.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.solarkatana.Timeline;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.util.Random;

import static com.solarkatana.client.Geo.*;

/** ฉากอวกาศ 3D พร้อมเท็กซ์เจอร์ที่สร้างจาก noise */
final class Space {
    private static final int TW = 768, TH = 384, LA = 128, LO = 216;
    private static final int[] EARTH = new int[TW * TH], BURNT = new int[TW * TH];
    private static final float[] CLOUD = new float[TW * TH];
    private static boolean baked;
    private static Vec3 cam, pivot = Vec3.ZERO;
    private static double yaw, lean;
    private static double cx, cy, focal;

    private static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1440662683;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xffff) / 65535.0;
    }

    private static double lerp(double a, double b, double k) { return a + (b - a) * k; }

    private static double noise(double x, double y, double z) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y), k = (int) Math.floor(z);
        double u = x - i, v = y - j, w = z - k;
        u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v); w = w * w * (3 - 2 * w);
        return lerp(lerp(lerp(hash(i, j, k), hash(i + 1, j, k), u), lerp(hash(i, j + 1, k), hash(i + 1, j + 1, k), u), v),
                lerp(lerp(hash(i, j, k + 1), hash(i + 1, j, k + 1), u), lerp(hash(i, j + 1, k + 1), hash(i + 1, j + 1, k + 1), u), v), w);
    }

    private static double fbm(Vec3 p, double freq) {
        double sum = 0, amp = 0.5;
        for (int o = 0; o < 6; o++, freq *= 2.1, amp *= 0.5) sum += amp * noise(p.x * freq + 17, p.y * freq + 31, p.z * freq + 47);
        return sum;
    }

    private static int mix(int a, int b, double k) {
        k = Math.max(0, Math.min(1, k));
        int r = (int) ((a >> 16 & 255) * (1 - k) + (b >> 16 & 255) * k);
        int g = (int) ((a >> 8 & 255) * (1 - k) + (b >> 8 & 255) * k);
        return r << 16 | g << 8 | (int) ((a & 255) * (1 - k) + (b & 255) * k);
    }

    private static void bake() {
        for (int y = 0; y < TH; y++)
            for (int x = 0; x < TW; x++) {
                Vec3 p = sph(Vec3.ZERO, 1, -Math.PI / 2 + Math.PI * y / (TH - 1), Math.PI * 2 * x / TW);
                int i = y * TW + x;
                // โลก: มหาสมุทร ชายฝั่ง ป่า ทะเลทราย ภูเขา น้ำแข็ง
                double h = fbm(p, 1.7), dry = fbm(p.add(9, 9, 9), 2.6), detail = noise(p.x * 45, p.y * 45, p.z * 45);
                int col;
                if (h < 0.5) col = mix(mix(0x04123a, 0x0e4a9e, (h - 0.3) * 5), 0x2fb8c8, (h - 0.47) * 33);
                else {
                    col = mix(0x1f6a2a, 0xc9a866, (dry - 0.47) * 7);
                    col = mix(col, 0x6b5340, (h - 0.6) * 12);
                    col = mix(col, 0xf4f7fb, (h - 0.68) * 18);
                    if (h < 0.508) col = 0xd8c690;
                }
                col = mix(col, 0x000000, (detail - 0.5) * 0.35);
                double ice = Math.abs(p.y) + fbm(p, 6) * 0.2;
                EARTH[i] = mix(col, 0xeef6ff, (ice - 0.94) * 14);
                CLOUD[i] = (float) Math.max(0, Math.min(1, (fbm(p.add(fbm(p, 3) * 0.9, 0, 3), 3.2) - 0.5) * 4.5));
                double crack = Math.abs(fbm(p.add(3, 1, 4), 5) - 0.5);
                int burnt = mix(0x0b0706, 0x3a241a, (h - 0.35) * 2.5 + (detail - 0.5) * 0.5);
                BURNT[i] = crack < 0.018 ? mix(0xffd04a, 0xff3c00, crack * 55) : mix(burnt, 0x7a1800, (0.05 - crack) * 25);
            }
        baked = true;
    }

    private static int tex(Vec3 n, double spin) {
        double lon = Math.atan2(n.z, n.x) + spin, lat = Math.asin(Math.max(-1, Math.min(1, n.y)));
        int x = Math.floorMod((int) (lon / (Math.PI * 2) * TW), TW), y = (int) ((lat / Math.PI + 0.5) * (TH - 1));
        return y * TW + x;
    }

    /** ฉายลงจอ: หมุนรอบ pivot (yaw) แล้วเอียงจอ (lean) */
    private static void vert(VertexConsumer vc, Matrix4f m, Vec3 p, int rgb, int a) {
        Vec3 r = spinY(p.subtract(pivot), yaw).add(pivot).subtract(cam);
        double z = Math.max(1, r.z), x = r.x / z * focal, y = -r.y / z * focal, c = Math.cos(lean), s = Math.sin(lean);
        vc.vertex(m, (float) (cx + x * c - y * s), (float) (cy + x * s + y * c), 0).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a).endVertex();
    }

    private static Vec3 spinY(Vec3 r, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        return new Vec3(r.x * cos - r.z * sin, r.y, r.x * sin + r.z * cos);
    }

    private static void quad3(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float al) {
        int alpha = (int) (Math.max(0, Math.min(1, al)) * 255);
        vert(vc, m, a, rgb, alpha); vert(vc, m, b, rgb, alpha); vert(vc, m, c, rgb, alpha); vert(vc, m, d, rgb, alpha);
    }

    private static Vec3 around(Vec3 v, Vec3 axis, double a) {
        return v.scale(Math.cos(a)).add(axis.cross(v).scale(Math.sin(a))).add(axis.scale(axis.dot(v) * (1 - Math.cos(a))));
    }

    private static final double R = 80, D = 0.56; // รัศมีโลก และระยะระนาบตัดจากแกนกลาง
    private static final Vec3 N = new Vec3(0.5, 0.62, -0.6).normalize();
    private static final Vec3 AXIS = N.cross(new Vec3(0, 0, 1)).normalize();

    /** จุดบนชิ้นที่หลุด: หมุนรอบจุดกลางหน้าตัดแล้วลอยออก */
    private static Vec3 cap(Vec3 p, double drift, double turn) {
        Vec3 hinge = N.scale(R * D);
        return hinge.add(around(p.subtract(hinge), AXIS, turn)).add(N.scale(drift)).add(0, drift * 0.25, 0);
    }

    /** side 0 = ลูกเต็ม, -1 = ตัวโลกหลังโดนตัด, 1 = เปลือกที่ขาดออก */
    private static void globe(VertexConsumer vc, Matrix4f m, double r, boolean clouds, int side, double drift, double turn, float t, float since) {
        Vec3[][] pos = new Vec3[LA + 1][LO + 1], nor = new Vec3[LA + 1][LO + 1];
        int[][] col = new int[LA + 1][LO + 1], al = new int[LA + 1][LO + 1];
        Vec3 light = v(-0.55, 0.3, -0.78).normalize();
        Vec3 eye = spinY(cam.subtract(pivot), -yaw).add(pivot);
        double ring = Math.sqrt(1 - D * D);
        for (int i = 0; i <= LA; i++)
            for (int j = 0; j <= LO; j++) {
                Vec3 n = sph(Vec3.ZERO, 1, -Math.PI / 2 + Math.PI * i / LA, Math.PI * 2 * j / LO);
                double h = n.dot(N);
                if (side != 0 && (h - D) * side < 0) // ดันจุดที่อยู่ผิดฝั่งมาชิดขอบรอยตัด
                    n = N.scale(D).add(n.subtract(N.scale(h)).normalize().scale(ring));
                Vec3 w = n, p = n.scale(r);
                if (side > 0) { p = cap(p, drift, turn); w = around(n, AXIS, turn); }
                nor[i][j] = w;
                pos[i][j] = p;
                double lit = Math.max(0, w.dot(light)), facing = Math.max(0, w.dot(eye.subtract(p).normalize()));
                int id = tex(n, t * 0.0015), color, alpha = 255;
                if (clouds) {
                    color = mix(0x10141f, 0xffffff, 0.2 + 0.8 * lit);
                    alpha = (int) (CLOUD[tex(n, t * 0.003)] * 210);
                    if (since > 0 && Math.abs(n.dot(N) - D) < 0.12) alpha = 0;
                } else {
                    color = mix(0x000000, EARTH[id], 0.14 + 0.86 * lit);
                    double heat = since > 0 ? 1 - Math.abs(n.dot(N) - D) / 0.1 : 0; // ขอบแผลลุกแดง
                    if (heat > 0) color = mix(color, mix(0xff3a00, 0xfff0a0, heat - 0.4), heat * 1.5);
                    color = mix(color, 0x6fc3ff, Math.pow(1 - facing, 3) * 0.8);
                }
                col[i][j] = color;
                al[i][j] = alpha;
            }
        for (int i = 0; i < LA; i++)
            for (int j = 0; j < LO; j++) {
                if (nor[i][j].add(nor[i + 1][j + 1]).dot(eye.subtract(pos[i][j])) <= 0) continue;
                vert(vc, m, pos[i][j], col[i][j], al[i][j]);
                vert(vc, m, pos[i][j + 1], col[i][j + 1], al[i][j + 1]);
                vert(vc, m, pos[i + 1][j + 1], col[i + 1][j + 1], al[i + 1][j + 1]);
                vert(vc, m, pos[i + 1][j], col[i + 1][j], al[i + 1][j]);
            }
    }

    /** หน้าตัด: เปลือกโลก แมนเทิล และแกนร้อน */
    private static void face(VertexConsumer vc, Matrix4f m, int side, double drift, double turn, float t) {
        Vec3 normal = side < 0 ? N : around(N.scale(-1), AXIS, turn);
        Vec3 mid = side < 0 ? N.scale(R * D) : cap(N.scale(R * D), drift, turn);
        if (normal.dot(spinY(cam.subtract(pivot), -yaw).add(pivot).subtract(mid)) <= 0) return;
        Vec3 u = AXIS, w = N.cross(u).normalize();
        double radius = R * Math.sqrt(1 - D * D);
        for (int k = 0; k < 24; k++)
            for (int j = 0; j < 120; j++) {
                Vec3[] p = new Vec3[4];
                for (int c = 0; c < 4; c++) {
                    double rr = radius * (k + (c > 1 ? 1 : 0)) / 24, a = Math.PI * (j + (c == 1 || c == 2 ? 1 : 0)) / 60;
                    p[c] = N.scale(R * D).add(u.scale(Math.cos(a) * rr)).add(w.scale(Math.sin(a) * rr));
                    if (side > 0) p[c] = cap(p[c], drift, turn);
                }
                double depth = k / 23.0, grain = noise(j * 0.35, k * 0.7, t * 0.05);
                int color = depth > 0.93 ? 0x4a2e1c : depth > 0.85 ? 0x8a3a18 : mix(mix(0xfff6c0, 0xff9a10, depth * 1.7), 0x9a1500, (depth - 0.4) * 2);
                color = mix(color, 0x3a0800, (grain - 0.45) * 1.3 * depth);
                quad3(vc, m, p[0], p[1], p[2], p[3], color, 1);
            }
    }

    private static void halo(VertexConsumer g, Matrix4f m, double r0, double r1, int rgb, float al) {
        for (int i = 0; i < 120; i++) {
            double p0 = Math.PI * i / 60, p1 = Math.PI * (i + 1) / 60;
            Vec3 d0 = spinY(v(Math.cos(p0), Math.sin(p0), 0), -yaw), d1 = spinY(v(Math.cos(p1), Math.sin(p1), 0), -yaw);
            int a = (int) (Math.max(0, Math.min(1, al)) * 255);
            vert(g, m, d0.scale(r0), rgb, a); vert(g, m, d1.scale(r0), rgb, a);
            vert(g, m, d1.scale(r1), rgb, 0); vert(g, m, d0.scale(r1), rgb, 0);
        }
    }

    private static void needle(VertexConsumer g, Matrix4f m, Vec3 a, Vec3 b, double w, int rgb, float al) {
        Vec3 s = b.subtract(a).cross(v(0, 0, 1)).normalize().scale(w), mid = a.lerp(b, 0.6);
        quad3(g, m, a, mid.add(s), b, mid.subtract(s), rgb, al);
    }

    static void draw(GuiGraphics gg, int w, int h, float t, long seed) {
        if (!baked) bake();
        gg.fill(0, 0, w, h, 0xFF01010A);
        cx = w / 2.0; cy = h / 2.0; focal = h * 1.2;
        float since = t - Timeline.SUN_SLASH;
        double out = Scenes.smooth((t - Timeline.SUN_SPACE) / 45.0), after = Scenes.smooth((since - 10) / 90.0);
        double shake = since > 0 && since < 30 ? (30 - since) / 5 : 0;
        cam = v(Math.sin(t * 7) * shake, Math.cos(t * 9) * shake, -(100 + 250 * out) - 60 * after);
        yaw = -0.5 + 0.5 * out + 0.55 * after; // กล้องโคจรรอบโลก
        lean = 0.3 * (1 - out) - 0.12 * after;

        Matrix4f m = gg.pose().last().pose();
        VertexConsumer g = gg.bufferSource().getBuffer(Types.FLAT_GLOW);
        Random r = new Random(seed);
        for (int i = 0; i < 1800; i++) {
            Vec3 s = v(r.nextDouble() * 2800 - 1400, r.nextDouble() * 1900 - 950, 250 + r.nextDouble() * 900);
            double z = 0.3 + Math.pow(r.nextDouble(), 4) * 3;
            int color = i % 7 == 0 ? 0xffc9a0 : i % 5 == 0 ? 0x9fc0ff : 0xffffff;
            quad3(g, m, s.add(-z, 0, 0), s.add(0, z, 0), s.add(z, 0, 0), s.add(0, -z, 0), color, 0.5f + 0.5f * (float) Math.abs(Math.sin(t * 0.07 + i)));
        }
        halo(g, m, R, R * 1.25, since > 0 ? 0xff6a30 : 0x3a9bff, 0.45f);

        boolean split = since > 0;
        double drift = split ? 55 * (1 - Math.exp(-since / 45.0)) : 0, turn = split ? 0.95 * Scenes.smooth(since / 80.0) : 0;
        VertexConsumer solid = gg.bufferSource().getBuffer(Types.FLAT);
        globe(solid, m, R, false, split ? -1 : 0, 0, 0, t, since);
        globe(solid, m, R * 1.015, true, split ? -1 : 0, 0, 0, t, since);
        if (split) {
            face(solid, m, -1, 0, 0, t);
            face(solid, m, 1, drift, turn, t);
            globe(solid, m, R, false, 1, drift, turn, t, since);
            globe(solid, m, R * 1.015, true, 1, drift, turn, t, since);
        }

        g = gg.bufferSource().getBuffer(Types.FLAT_GLOW);
        Vec3 u = AXIS, side = N.cross(u).normalize(), hinge = N.scale(R * D);
        if (since > -12 && since < 22) { // คมดาบผ่าโลก
            Vec3 a = hinge.subtract(u.scale(220)), b = a.add(u.scale(460 * Scenes.smooth((since + 12) / 12.0)));
            float al = (float) Math.min(1, (22 - since) / 10);
            needle(g, m, a, b, 6, 0x39a8ff, al * 0.8f);
            needle(g, m, a, b, 1.8, 0xffffff, al);
            for (int i = -2; i <= 2; i++)
                if (i != 0) needle(g, m, a.add(side.scale(i * 13)), b.add(side.scale(i * 13)).subtract(u.scale(60 + Math.abs(i) * 20)), 0.7, 0x9fe0ff, al * 0.6f);
        }
        if (since > 0) {
            double radius = R * Math.sqrt(1 - D * D);
            for (int i = 0; i < 420; i++) { // ลาวาและเศษเปลือกโลกพุ่งจากขอบแผล
                double a = r.nextDouble() * Math.PI * 2, speed = 0.15 + r.nextDouble() * 1.3, dist = since * speed;
                Vec3 rim = hinge.add(u.scale(Math.cos(a) * radius)).add(side.scale(Math.sin(a) * radius));
                Vec3 go = rim.subtract(hinge).normalize().scale(0.7).add(N.scale(r.nextDouble()));
                Vec3 p = rim.add(go.scale(dist));
                float al = (float) Math.max(0, 1 - since / (60 + 60 * r.nextDouble()));
                needle(g, m, p, p.add(go.scale(3 + speed * 6)), 0.5 + r.nextDouble(), i % 3 == 0 ? 0xfff0a0 : 0xff5a10, al);
            }
            for (int wave = 0; wave < 3; wave++) {
                double grow = R + (since - wave * 9) * 4.5;
                if (since > wave * 9) halo(g, m, grow, grow + 14, wave == 1 ? 0xff4a10 : 0xffe0a0, (float) Math.max(0, 1 - (grow - R) / 260));
            }
        }
        gg.flush();
        lean = 0;
        float flash = 0;
        if (since > 0 && since < 14) flash = 1 - since / 14;
        if (t > Timeline.SUN_END - 10) flash = (t - Timeline.SUN_END + 10) / 10f;
        if (t < Timeline.SUN_SPACE + 8) flash = 1 - (t - Timeline.SUN_SPACE) / 8f;
        if (flash > 0) gg.fill(0, 0, w, h, (int) (Math.min(1, flash) * 255) << 24 | 0xFFF4DC);
    }
}
