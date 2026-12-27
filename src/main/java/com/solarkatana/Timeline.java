package com.solarkatana;

import net.minecraft.world.phys.Vec3;
import java.util.Random;

/** เวลาและตำแหน่งที่เซิร์ฟเวอร์กับไคลเอนต์ใช้ร่วมกัน (หน่วย: tick) */
public final class Timeline {
    public static final int WAVE_LIFE = 24;
    public static final double WAVE_SPEED = 2.2, WAVE_HALF = 6;

    public static final int SWING = 50, SUN_SPACE = 130, SUN_SLASH = 180, SUN_END = 310, SUN_TOTAL = 360;
    public static final double SWEEP_HALF = 150, SWEEP_LENGTH = 300, SWEEP_SPEED = 5;

    // ความเร็วคัตซีน: ปรับเลขใน hitStart ให้มากขึ้น = ช้าลง
    public static final int LIFT = 165, SLASH = 220, SLOW_HITS = 8, MID_HITS = 24, HITS = 100,
            DIVE = 1058, STRIKE = 1136, LAND = 1240, CUT_END = 1370;
    public static final double LIFT_HEIGHT = 40, BLAST = 150;

    /** เวลาเริ่มของการฟันครั้งที่ i: 8 ครั้งสโลว์ 16 ครั้งกลาง ที่เหลือรัว */
    public static float hitStart(int i) {
        if (i <= SLOW_HITS) return SLASH + i * 34f;
        if (i <= MID_HITS) return SLASH + 272 + (i - SLOW_HITS) * 14f;
        return SLASH + 496 + (i - MID_HITS) * 4.5f;
    }

    public static int hitAt(float t) {
        int i = 0;
        while (i < HITS - 1 && t >= hitStart(i + 1)) i++;
        return i;
    }

    private static long cachedSeed;
    private static Vec3[] cached;

    /** ตำแหน่งดาบ (สัมพัทธ์จุดศูนย์กลาง) สุ่มแต่เว้นระยะกันอย่างน้อย 16 บล็อก */
    public static synchronized Vec3 node(long seed, int i) {
        if (cached == null || cachedSeed != seed) {
            Random r = new Random(seed);
            cached = new Vec3[100];
            for (int n = 0; n < 100; n++) {
                Vec3 p = Vec3.ZERO;
                for (int attempt = 0; attempt < 300; attempt++) {
                    double a = Math.toRadians(n * 163.0 + r.nextDouble() * 30 - 15), rad = 72 + r.nextDouble() * 36;
                    p = new Vec3(Math.cos(a) * rad, 2 + r.nextDouble() * 52, Math.sin(a) * rad);
                    boolean free = true;
                    for (int k = 0; k < n && free; k++) free = cached[k].distanceToSqr(p) >= 256;
                    if (free) break;
                }
                cached[n] = p;
            }
            cachedSeed = seed;
        }
        return cached[i % 100];
    }

    /** ดาบกำลังร่วงแบบสโลว์ ไม่ได้ลอยนิ่ง */
    public static Vec3 sword(long seed, int i, float t) {
        return node(seed, i).subtract(0, Math.max(0, t - 130) * 0.033, 0);
    }
}
