package com.solarkatana.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** รูปทรง 3D ทั้งหมดสร้างจากโค้ด ไม่ใช้ภาพ 2D */
public final class Geo {
    private static final Vec3 LIGHT = new Vec3(0.4, 0.85, 0.3).normalize();

    public static Vec3 v(double x, double y, double z) { return new Vec3(x, y, z); }

    public static void quad(VertexConsumer c, Matrix4f m, Vec3 a, Vec3 b, Vec3 d, Vec3 e, int rgb, float alpha) {
        int al = (int) (Math.max(0, Math.min(1, alpha)) * 255);
        for (Vec3 p : new Vec3[]{a, b, d, e})
            c.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, al).endVertex();
    }

    private static int shade(int rgb, Vec3 a, Vec3 b, Vec3 c) {
        Vec3 n = b.subtract(a).cross(c.subtract(a)).normalize();
        double k = 0.45 + 0.55 * Math.abs(n.dot(LIGHT));
        return (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k);
    }

    public static void face(VertexConsumer c, Matrix4f m, Vec3 a, Vec3 b, Vec3 d, Vec3 e, int rgb) {
        quad(c, m, a, b, d, e, shade(rgb, a, b, e.equals(a) ? d : e), 1);
    }

    /** กล่องที่ปลายสองด้านขนาดต่างกันได้ */
    public static void beam(VertexConsumer c, Matrix4f m, Vec3 a, Vec3 b, double wa, double ha, double wb, double hb, int rgb) {
        Vec3 f = b.subtract(a).normalize();
        Vec3 s = f.cross(Math.abs(f.y) > 0.9 ? v(0, 0, 1) : v(0, 1, 0)).normalize();
        Vec3 u = s.cross(f);
        Vec3[] p = {a.add(s.scale(wa)).add(u.scale(ha)), a.add(s.scale(-wa)).add(u.scale(ha)), a.add(s.scale(-wa)).add(u.scale(-ha)), a.add(s.scale(wa)).add(u.scale(-ha))};
        Vec3[] q = {b.add(s.scale(wb)).add(u.scale(hb)), b.add(s.scale(-wb)).add(u.scale(hb)), b.add(s.scale(-wb)).add(u.scale(-hb)), b.add(s.scale(wb)).add(u.scale(-hb))};
        for (int i = 0; i < 4; i++) face(c, m, p[i], p[(i + 1) % 4], q[(i + 1) % 4], q[i], rgb);
        face(c, m, p[0], p[1], p[2], p[3], rgb);
        face(c, m, q[0], q[1], q[2], q[3], rgb);
    }

    public static Vec3 sph(Vec3 c, double r, double lat, double lon) {
        return c.add(Math.cos(lat) * Math.cos(lon) * r, Math.sin(lat) * r, Math.cos(lat) * Math.sin(lon) * r);
    }

    public static void sphere(VertexConsumer vc, Matrix4f m, Vec3 c, double r, int rgb, float a, double maxLatFrom) {
        int la = 12, lo = 24;
        for (int i = 0; i < la; i++) {
            double t0 = maxLatFrom + (Math.PI / 2 - maxLatFrom) * i / la, t1 = maxLatFrom + (Math.PI / 2 - maxLatFrom) * (i + 1) / la;
            for (int j = 0; j < lo; j++) {
                double p0 = Math.PI * 2 * j / lo, p1 = Math.PI * 2 * (j + 1) / lo;
                quad(vc, m, sph(c, r, t0, p0), sph(c, r, t0, p1), sph(c, r, t1, p1), sph(c, r, t1, p0), rgb, a);
            }
        }
    }

    /** วงแหวนทรงท่อ (คลื่นกระแทก) */
    public static void ring(VertexConsumer vc, Matrix4f m, Vec3 c, double r, double w, double h, int rgb, float a) {
        for (int j = 0; j < 48; j++) {
            double p0 = Math.PI * j / 24, p1 = Math.PI * (j + 1) / 24;
            Vec3 d0 = v(Math.cos(p0), 0, Math.sin(p0)), d1 = v(Math.cos(p1), 0, Math.sin(p1));
            Vec3 in0 = c.add(d0.scale(Math.max(0, r - w))), in1 = c.add(d1.scale(Math.max(0, r - w)));
            Vec3 out0 = c.add(d0.scale(r)), out1 = c.add(d1.scale(r));
            Vec3 top0 = c.add(d0.scale(r - w / 2)).add(0, h, 0), top1 = c.add(d1.scale(r - w / 2)).add(0, h, 0);
            quad(vc, m, in0, in1, top1, top0, rgb, a);
            quad(vc, m, out0, out1, top1, top0, rgb, a);
        }
    }

    /** เส้นแสงแหลมหัวท้าย (รอยฟัน) */
    public static void streak(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, double w, int rgb, float al) {
        Vec3 mid = a.add(b).scale(0.5), f = b.subtract(a).normalize();
        Vec3 s = f.cross(Math.abs(f.y) > 0.9 ? v(1, 0, 0) : v(0, 1, 0)).normalize().scale(w);
        Vec3 u = f.cross(s).normalize().scale(w);
        quad(vc, m, a, mid.add(s), b, mid.subtract(s), rgb, al);
        quad(vc, m, a, mid.add(u), b, mid.subtract(u), rgb, al);
    }

    private static double sori(double k) { return -0.17 * k * k; } // โค้งไปทางสันดาบ

    /** คาตานะ: ด้ามที่จุดกำเนิด ใบดาบชี้ +Y คมดาบหัน +X */
    public static void katana(MultiBufferSource buf, PoseStack pose, float pulse) {
        Matrix4f m = pose.last().pose();
        VertexConsumer c = buf.getBuffer(Types.SOLID);
        // ด้ามหุ้มหนังปลากระเบนสีขาว พันด้ายดำลายข้าวหลามตัด
        beam(c, m, v(0, -0.36, 0), v(0, 0, 0), 0.024, 0.017, 0.025, 0.018, 0xe9e2d0);
        for (int i = 0; i < 7; i++) {
            double y = -0.355 + i * 0.05;
            for (int z = -1; z <= 1; z += 2) {
                beam(c, m, v(-0.028, y, z * 0.019), v(0.028, y + 0.05, z * 0.019), 0.008, 0.003, 0.008, 0.003, 0x14101a);
                beam(c, m, v(0.028, y, z * 0.02), v(-0.028, y + 0.05, z * 0.02), 0.008, 0.003, 0.008, 0.003, 0x14101a);
            }
            for (int x = -1; x <= 1; x += 2) beam(c, m, v(x * 0.027, y + 0.018, 0), v(x * 0.027, y + 0.033, 0), 0.003, 0.02, 0.003, 0.02, 0x14101a);
        }
        beam(c, m, v(0, -0.395, 0), v(0, -0.36, 0), 0.02, 0.014, 0.031, 0.023, 0xd9a441);
        beam(c, m, v(0, -0.02, 0), v(0, 0, 0), 0.031, 0.023, 0.031, 0.023, 0xd9a441);
        // โกร่งกลมฉลุลายดวงอาทิตย์
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 16, b = (i + 1) * Math.PI / 16;
            Vec3 p = v(Math.cos(a) * 0.092, 0.012, Math.sin(a) * 0.078), q = v(Math.cos(b) * 0.092, 0.012, Math.sin(b) * 0.078);
            beam(c, m, p, q, 0.008, 0.012, 0.008, 0.012, 0xf4c55a);
            if (i % 2 == 0) beam(c, m, v(0, 0.012, 0), p, 0.012, 0.006, 0.003, 0.004, i % 4 == 0 ? 0x2a2230 : 0x9b1c31);
            if (i % 4 == 0) beam(c, m, p, p.add(p.x * 0.55, 0, p.z * 0.55), 0.008, 0.006, 0.001, 0.001, 0xf4c55a);
        }
        beam(c, m, v(0, 0.024, 0), v(0, 0.085, 0), 0.036, 0.016, 0.033, 0.013, 0xf0bc4e);
        // ใบดาบหน้าตัดจริง: สัน - เส้นชิโนงิ - ลายฮามอน - คม
        int n = 28;
        Vec3[][] sec = new Vec3[n + 1][];
        for (int i = 0; i <= n; i++) {
            double k = i / (double) n, y = 0.085 + 1.3 * k;
            double tip = k < 0.86 ? 1 : Math.sqrt(Math.max(0, 1 - Math.pow((k - 0.86) / 0.14, 2)));
            double spine = sori(k) - 0.026, w = (0.062 - 0.016 * k) * tip + 0.001;
            double wave = 0.006 * Math.sin(k * 55) + 0.002 * Math.sin(k * 131);
            double th = 0.011 * (1 - 0.5 * k);
            sec[i] = new Vec3[]{v(spine, y, 0), v(spine + w * 0.42, y, 0), v(spine + w * Math.min(0.9, 0.7 + wave * 8), y, 0), v(spine + w, y, 0), v(0, 0, th)};
        }
        for (int i = 0; i < n; i++) {
            Vec3[] a = sec[i], b = sec[i + 1];
            for (int z = -1; z <= 1; z += 2) {
                Vec3 ta = a[4].scale(z), tb = b[4].scale(z);
                face(c, m, a[0].add(ta.scale(0.6)), a[1].add(ta), b[1].add(tb), b[0].add(tb.scale(0.6)), 0x39404f);
                face(c, m, a[1].add(ta), a[2].add(ta.scale(0.55)), b[2].add(tb.scale(0.55)), b[1].add(tb), 0xaab6c9);
                face(c, m, a[2].add(ta.scale(0.55)), a[3], b[3], b[2].add(tb.scale(0.55)), 0xf5f9ff);
            }
            face(c, m, a[0].add(a[4].scale(0.6)), a[0].subtract(a[4].scale(0.6)), b[0].subtract(b[4].scale(0.6)), b[0].add(b[4].scale(0.6)), 0x1d2029);
        }
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        for (int i = 0; i < n; i++) { // เส้นแสงคมดาบบางๆ และอักขระบนสันดาบ
            float a = 0.55f + 0.35f * (float) Math.sin(pulse * 0.25 - i * 0.5);
            streak(g, m, sec[i][3], sec[i + 1][3].add(0, 0.012, 0), 0.006, 0xff8a1f, a);
            if (i % 3 == 1 && i < 22) for (int z = -1; z <= 1; z += 2)
                streak(g, m, sec[i][1].add(-0.008, 0, z * 0.013), sec[i + 1][1].add(-0.008, 0.02, z * 0.012), 0.004, 0xff3b30, a);
        }
        sphere(g, m, v(0, 0.012, 0), 0.026, 0xff5a1f, 0.6f, -Math.PI / 2);
    }
}
