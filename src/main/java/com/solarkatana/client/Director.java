package com.solarkatana.client;

import com.solarkatana.Timeline;
import net.minecraft.world.phys.Vec3;

/** ผู้กำกับกล้อง: ช็อตต่อช็อต มีดอลลี่ เครน วนรอบ และเอียงกล้อง */
final class Director {
    record Shot(int id, Vec3 pos, Vec3 look, float roll) {}

    private static Vec3 orbit(Vec3 c, double angle, double radius, double height) {
        return c.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
    }

    static Shot sweep(Vec3 o, Vec3 dir, float t) {
        Vec3 flat = new Vec3(dir.x, 0, dir.z).normalize(), side = new Vec3(-flat.z, 0, flat.x);
        double base = Math.atan2(flat.z, flat.x);
        Vec3 body = o.add(0, 2.5, 0);
        if (t < Timeline.SWING - 14) return new Shot(1, orbit(o, base + 0.3 + t * 0.03, 5 + t * 0.12, 2), body.add(0, 2, 0), -5);
        if (t < Timeline.SWING + 12) return new Shot(2, o.subtract(flat.scale(11)).add(side.scale(4)).add(0, 7, 0), o.add(dir.scale(25)).add(0, 3, 0), 4);
        if (t < 112) { // ตามดูคลื่นดาบวิ่งไปไกล
            double k = Scenes.smooth((t - Timeline.SWING - 12) / 50.0);
            return new Shot(3, o.subtract(flat.scale(12 + 70 * k)).add(0, 8 + 85 * k, 0), o.add(dir.scale(25 + 170 * k)), 0);
        }
        if (t < Timeline.SUN_END) { // พุ่งกล้องขึ้นฟ้าก่อนออกนอกโลก
            double k = Math.min(1, (t - 112) / (Timeline.SUN_SPACE - 112.0));
            return new Shot(4, o.subtract(flat.scale(82)).add(0, 93 + 260 * k * k, 0), o.add(dir.scale(195)), 0);
        }
        double k = (t - Timeline.SUN_END) / (Timeline.SUN_TOTAL - Timeline.SUN_END + 0.0);
        Vec3 mid = o.add(dir.scale(110));
        return new Shot(5, orbit(mid, base + Math.PI + 0.7 - k * 0.6, 170, 130), mid, 0);
    }

    /** ช็อตยาว เคลื่อนช้า เพื่อให้ดูรู้เรื่อง */
    static Shot cut(Vec3 o, Vec3 dir, long seed, float t) {
        Vec3 c = o.add(0, Timeline.LIFT_HEIGHT, 0), hp = Scenes.hero(o, dir, seed, t).add(0, 1.6, 0);
        double base = Math.atan2(-dir.z, -dir.x), front = base + Math.PI;
        Vec3 plane = Scenes.planePos(c, dir, t);
        if (t < 45) {
            double k = Scenes.smooth(t / 45.0);
            return new Shot(1, orbit(o, base + k * 1.2, 5 + 25 * k, 2 + 10 * k), o.add(0, 2 + 6 * k, 0), 0);
        }
        if (t < 100) return new Shot(2, o.add(-dir.z * 26, 3, dir.x * 26), plane, 5);
        if (t < Timeline.LIFT - 20) {
            double a = base + 1 + (t - 100) * 0.008;
            return new Shot(3, orbit(c, a, 160, 45), c, 0);
        }
        if (t < Timeline.LIFT + 6) return new Shot(4, orbit(o, base + 1.55, 11, 1.8), o.add(0, 1.8 + Math.max(0, t - Timeline.LIFT) * 0.6, 0), -4);
        if (t < Timeline.SLASH - 20) return new Shot(5, orbit(o, front + 0.8, 17, 4), o.add(0, Math.min(1, (t - Timeline.LIFT) / 30.0) * Timeline.LIFT_HEIGHT * 0.8, 0), 6);
        if (t < Timeline.SLASH + 4) return new Shot(6, orbit(o, base + 1.3, 30, 3), o.add(0, 16, 0), 0);
        if (t < Timeline.DIVE) {
            int i = Timeline.hitAt(t);
            double raw = (t - Timeline.hitStart(i)) / (Timeline.hitStart(i + 1) - Timeline.hitStart(i));
            if (i < Timeline.SLOW_HITS) { // หนึ่งช็อตต่อหนึ่งการฟัน ตามข้างตัวละคร
                Vec3 a = c.add(Timeline.sword(seed, i, t)), b = c.add(Timeline.sword(seed, i + 1, t));
                Vec3 lateral = b.subtract(a).cross(new Vec3(0, 1, 0)).normalize().scale(i % 2 == 0 ? 1 : -1);
                Vec3 pos = hp.lerp(c, 0.15).add(lateral.scale(17 - 4 * Math.sin(Math.PI * raw))).add(0, 5, 0);
                return new Shot(100 + i, pos, hp.lerp(c, 0.3 * Math.sin(Math.PI * raw)), i % 2 == 0 ? 6 : -6);
            }
            float from = Timeline.hitStart(Timeline.SLOW_HITS);
            int seg = (int) ((t - from) / 95);
            double k = ((t - from) % 95) / 95.0, a = base + (t - from) * 0.006;
            return switch (seg % 6) {
                case 0 -> new Shot(200 + seg, orbit(c, a, 150 - 30 * k, 45), c, 0);
                case 1 -> new Shot(200 + seg, orbit(c, a + 2, 38 - 8 * k, 8), c, -5);
                case 2 -> new Shot(200 + seg, orbit(c, a, 25, 165 - 30 * k), c, (float) (k * 40));
                case 3 -> new Shot(200 + seg, orbit(c, a + 1, 110, -30 + 20 * k), c, 5);
                case 4 -> new Shot(200 + seg, orbit(c, a + 3, 55, 14), c, 0);
                default -> new Shot(200 + seg, orbit(c, a, 185, 80 - 30 * k), c, 0);
            };
        }
        Vec3 way = o.add(dir.scale(8)).subtract(c).normalize(), flank = way.cross(new Vec3(0, 1, 0)).normalize();
        if (t < Timeline.DIVE + 40) return new Shot(400, orbit(hp, base + (t - Timeline.DIVE) * 0.05, 14, -2), hp, 6);
        if (t < Timeline.STRIKE - 14) // ซูมดาบในมือก่อนฟันปิดท้าย
            return new Shot(401, hp.add(way.scale(7 - (t - Timeline.DIVE - 40) * 0.07)).add(flank.scale(2.5)), hp, -8);
        if (t < Timeline.STRIKE + 22) return new Shot(402, c.add(flank.scale(62)).add(0, 4, 0), c, 0);
        if (t < Timeline.STRIKE + 80) { // ซูมดูร่างขาดครึ่ง
            double k = Scenes.smooth((t - Timeline.STRIKE - 22) / 50.0);
            return new Shot(403, orbit(c, base + 0.4 - k * 0.5, 16 - 10 * k, 1.4), c.add(0, 1, 0), (float) (6 * k));
        }
        if (t < Timeline.LAND) return new Shot(404, hp.add(dir.scale(7)).add(flank.scale(2)).add(0, -0.6, 0), c.lerp(hp, 0.35), 5);
        if (t < Timeline.LAND + 45) return new Shot(405, orbit(o, front + 0.2, 45 + (t - Timeline.LAND), 12), c, 0);
        double k = Scenes.smooth((t - Timeline.LAND - 45) / 70.0);
        return new Shot(406, orbit(o, front + 0.2 + k * 1.8, 90 + 140 * k, 30 + 90 * k), o.add(0, 20, 0), 0);
    }
}
