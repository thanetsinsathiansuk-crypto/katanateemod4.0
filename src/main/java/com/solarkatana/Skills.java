package com.solarkatana;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid = SolarKatana.ID)
public final class Skills {
    private static final float DAMAGE = 1000f;
    private static final String FROZEN = "sk_frozen";

    private interface Task { boolean tick(); default void abort() {} }
    private static final List<Task> TASKS = new ArrayList<>();
    private static final Set<UUID> BUSY = new HashSet<>();
    private static final Set<UUID> HELD = new HashSet<>();

    static void use(ServerPlayer p, int type) {
        if (!p.isAlive() || p.isSpectator() || !p.getMainHandItem().is(SolarKatana.KATANA.get()) || BUSY.contains(p.getUUID())) return;
        if (type == Net.WAVE) wave(p);
        else if (type == Net.SUN) sun(p);
        else if (type == Net.CUT) cut(p);
    }

    private static void hurt(ServerPlayer p, LivingEntity e) {
        e.invulnerableTime = 0;
        e.hurt(p.damageSources().playerAttack(p), DAMAGE);
    }

    private static void area(ServerPlayer p, ServerLevel level, Vec3 c, double radius) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius),
                e -> e != p && e.isAlive() && e.position().distanceTo(c) <= radius)) hurt(p, e);
    }

    private static boolean breakable(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        // เว้นอากาศ ของเหลว กล่องเก็บของ และบล็อกที่ทุบไม่ได้
        return !s.isAir() && !s.hasBlockEntity() && s.getFluidState().isEmpty() && s.getDestroySpeed(level, pos) >= 0;
    }

    private static void wave(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 f = p.getLookAngle().normalize();
        Vec3 origin = p.getEyePosition().add(0, -0.35, 0);
        Vec3 side = f.cross(Math.abs(f.y) > 0.98 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Net.fx(level, new Net.Fx(Net.WAVE, p.getId(), 0, origin, f, level.random.nextLong()));
        Set<Integer> hit = new HashSet<>();
        int[] t = {0};
        TASKS.add(() -> {
            double front = ++t[0] * Timeline.WAVE_SPEED;
            for (double s = -Timeline.WAVE_HALF; s <= Timeline.WAVE_HALF; s += 0.5) {
                double u = s / Timeline.WAVE_HALF;
                for (double back = 0; back < Timeline.WAVE_SPEED; back += 0.5) {
                    double d = front - back - 4.5 * u * u;
                    if (d < 1.5) continue;
                    Vec3 at = origin.add(f.scale(d)).add(side.scale(s));
                    BlockPos pos = BlockPos.containing(at);
                    if (level.hasChunkAt(pos) && breakable(level, pos)) level.destroyBlock(pos, false, p);
                    AABB box = new AABB(at, at).inflate(0.6, 1.2, 0.6);
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive()))
                        if (hit.add(e.getId())) hurt(p, e);
                }
            }
            return t[0] >= Timeline.WAVE_LIFE;
        });
    }

    /** หลุมระเบิด: ไล่จากกลางออกไป จำกัดเวลา 25ms ต่อ tick กันเกมค้าง */
    private static Task crater(ServerLevel level, BlockPos c) {
        int r = (int) Timeline.BLAST;
        List<BlockPos> columns = new ArrayList<>();
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++)
                if (x * x + z * z <= r * r) columns.add(c.offset(x, 0, z));
        columns.sort(Comparator.comparingDouble(b -> b.distSqr(c)));
        Iterator<BlockPos> it = columns.iterator();
        return () -> {
            long stop = System.nanoTime() + 25_000_000L;
            while (it.hasNext() && System.nanoTime() < stop) {
                BlockPos col = it.next();
                if (!level.hasChunkAt(col)) continue;
                double k = 1 - Math.min(1, Math.sqrt(col.distSqr(c)) / r);
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, col.getX(), col.getZ()) - 1;
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col.getX(), col.getZ()) - 1;
                int bottom = Math.max(level.getMinBuildHeight() + 1,
                        Math.min(ground, c.getY() + 4) - (int) (2 + 26 * k * k + level.random.nextInt(3)));
                BlockPos.MutableBlockPos pos = col.mutable();
                for (int y = top; y > bottom; y--) {
                    pos.setY(y);
                    if (breakable(level, pos)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
                pos.setY(bottom);
                if (breakable(level, pos)) {
                    int n = level.random.nextInt(24);
                    level.setBlock(pos, (n == 0 ? Blocks.MAGMA_BLOCK : n < 10 ? Blocks.BLACKSTONE : n < 16 ? Blocks.BASALT : Blocks.COBBLED_DEEPSLATE).defaultBlockState(), 2 | 16);
                }
            }
            return !it.hasNext();
        };
    }

    private static final List<Task> TASKS_LATER = new ArrayList<>();

    private static void sun(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        // ฟันตามทิศที่เมาส์ชี้ (เกือบแนวราบให้นับเป็นราบ พื้นจะได้ไม่เป็นร่อง)
        float pitch = Math.max(-60, Math.min(60, p.getXRot()));
        Vec3 look = Vec3.directionFromRotation(Math.abs(pitch) < 6 ? 0 : pitch, p.getYRot()).normalize();
        BUSY.add(p.getUUID());
        boolean wasInv = p.isInvulnerable();
        p.setInvulnerable(true);
        Vec3 start = p.position();
        Net.fx(level, new Net.Fx(Net.SUN, p.getId(), 0, start, look, level.random.nextLong()));
        int[] t = {0};
        TASKS.add(new Task() {
            public boolean tick() {
                if (p.isRemoved() || !p.isAlive()) { abort(); return true; }
                p.setDeltaMovement(Vec3.ZERO);
                p.fallDistance = 0;
                int now = ++t[0];
                if (now == Timeline.SWING) {
                    TASKS_LATER.add(erase(level, start, look));
                    area(p, level, start, 300);
                }
                if (now < Timeline.SUN_TOTAL) return false;
                abort();
                return true;
            }
            public void abort() { p.setInvulnerable(wasInv); BUSY.remove(p.getUUID()); }
        });
    }

    /** ลบบล็อกเป็นแผ่น กว้าง 300 หนา 8 ยาว 300 ตามทิศที่เล็ง */
    private static Task erase(ServerLevel level, Vec3 o, Vec3 f) {
        Vec3 flat = new Vec3(f.x, 0, f.z).normalize();
        Vec3 side = new Vec3(-flat.z, 0, flat.x), up = side.cross(f).normalize();
        Vec3 center = o.add(0, 4, 0);
        int reach = (int) (Timeline.SWEEP_LENGTH + Timeline.SWEEP_HALF);
        List<double[]> columns = new ArrayList<>();
        for (int x = -reach; x <= reach; x++)
            for (int z = -reach; z <= reach; z++) {
                int bx = (int) Math.floor(o.x) + x, bz = (int) Math.floor(o.z) + z;
                double dx = bx + 0.5 - center.x, dz = bz + 0.5 - center.z;
                if (Math.abs(dx * side.x + dz * side.z) > Timeline.SWEEP_HALF) continue;
                double along = dx * flat.x + dz * flat.z, run = Math.sqrt(f.x * f.x + f.z * f.z);
                double dist = along / run;
                if (dist >= 0.5 && dist <= Timeline.SWEEP_LENGTH) columns.add(new double[]{dist, bx, bz, dx, dz});
            }
        columns.sort(Comparator.comparingDouble((double[] a) -> a[0]));
        int[] index = {0}, age = {0};
        return () -> {
            double front = ++age[0] * Timeline.SWEEP_SPEED;
            long stop = System.nanoTime() + 35_000_000L;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            while (index[0] < columns.size() && columns.get(index[0])[0] <= front && System.nanoTime() < stop) {
                double[] col = columns.get(index[0]++);
                int bx = (int) col[1], bz = (int) col[2];
                level.getChunk(bx >> 4, bz >> 4); // โหลด chunk ที่อยู่ไกล
                double base = col[3] * up.x + col[4] * up.z;
                int low = (int) Math.ceil(center.y + (-4 - base) / up.y - 0.5);
                int high = (int) Math.ceil(center.y + (4 - base) / up.y - 0.5) - 1;
                low = Math.max(low, level.getMinBuildHeight());
                high = Math.min(high, level.getMaxBuildHeight() - 1);
                for (int y = high; y >= low; y--) {
                    pos.set(bx, y, bz);
                    if (breakable(level, pos)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
            return index[0] >= columns.size();
        };
    }

    private static void cut(ServerPlayer p) {
        if (p.getCooldowns().isOnCooldown(SolarKatana.KATANA.get())) return;
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(64));
        EntityHitResult res = ProjectileUtil.getEntityHitResult(p, eye, end, new AABB(eye, end).inflate(2),
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator(), 64 * 64);
        if (res == null) {
            p.displayClientMessage(Component.literal("§bเล็งไปที่สิ่งมีชีวิตก่อน"), true);
            return;
        }
        LivingEntity target = (LivingEntity) res.getEntity();
        if (BUSY.contains(target.getUUID()) || target.getPersistentData().getBoolean(FROZEN)) return;

        BUSY.add(p.getUUID()); BUSY.add(target.getUUID()); HELD.add(target.getUUID());
        Vec3 ground = target.position();
        Vec3 flat = ground.subtract(p.position()).multiply(1, 0, 1);
        Vec3 dir = flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize();
        boolean pInv = p.isInvulnerable(), tInv = target.isInvulnerable(), grav = target.isNoGravity();
        boolean ai = target instanceof Mob m && m.isNoAi();
        p.setInvulnerable(true);
        target.getPersistentData().putBoolean(FROZEN, true);
        target.getPersistentData().putBoolean("sk_ai", ai);
        target.getPersistentData().putBoolean("sk_grav", grav);
        target.getPersistentData().putBoolean("sk_inv", tInv);
        target.setInvulnerable(true);
        target.setNoGravity(true);
        if (target instanceof Mob m) m.setNoAi(true);
        Net.fx(level, new Net.Fx(Net.CUT, p.getId(), target.getId(), ground, dir, level.random.nextLong()));

        Vec3 land = ground.add(dir.scale(8));
        int[] t = {0};
        TASKS.add(new Task() {
            public boolean tick() {
                if (p.isRemoved() || !p.isAlive() || target.isRemoved() || !target.isAlive()) {
                    Net.fx(level, new Net.Fx(Net.STOP, p.getId(), 0, ground, dir, 0));
                    abort();
                    return true;
                }
                int now = ++t[0];
                double rise = Math.max(0, Math.min(1, (now - Timeline.LIFT) / 30.0));
                double lift = 1 - Math.pow(1 - rise, 3);
                if (now == Timeline.SLASH) crack(level, p, BlockPos.containing(ground.subtract(dir.scale(3))));
                if (now == Timeline.LAND) TASKS_LATER.add(crater(level, BlockPos.containing(ground)));
                target.teleportTo(ground.x, ground.y + lift * Timeline.LIFT_HEIGHT, ground.z);
                target.setDeltaMovement(Vec3.ZERO);
                target.fallDistance = 0;
                p.setDeltaMovement(Vec3.ZERO);
                p.fallDistance = 0;
                if (now < Timeline.CUT_END) return false;
                abort();
                BlockPos col = BlockPos.containing(land);
                Vec3 spot = new Vec3(land.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, col.getX(), col.getZ()), land.z);
                p.teleportTo(spot.x, spot.y, spot.z);
                hurt(p, target);
                area(p, level, ground, Timeline.BLAST);
                p.getCooldowns().addCooldown(SolarKatana.KATANA.get(), 100);
                return true;
            }
            public void abort() {
                p.setInvulnerable(pInv);
                release(target);
                BUSY.remove(p.getUUID()); BUSY.remove(target.getUUID());
            }
        });
    }

    /** พื้นแตกตอนกระโดดครั้งแรก */
    private static void crack(ServerLevel level, ServerPlayer p, BlockPos c) {
        for (int x = -7; x <= 7; x++)
            for (int z = -7; z <= 7; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > 7) continue;
                int depth = d < 3 ? 2 : level.random.nextFloat() < 0.65f ? 1 : 0;
                for (int y = 1; y > -1 - depth; y--) {
                    BlockPos pos = c.offset(x, y, z);
                    if (!breakable(level, pos)) continue;
                    if (level.random.nextInt(12) == 0) level.destroyBlock(pos, false, p);
                    else level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
    }

    private static void release(Entity e) {
        var d = e.getPersistentData();
        if (!d.getBoolean(FROZEN)) return;
        e.setInvulnerable(d.getBoolean("sk_inv"));
        e.setNoGravity(d.getBoolean("sk_grav"));
        if (e instanceof Mob m) m.setNoAi(d.getBoolean("sk_ai"));
        d.remove(FROZEN);
        HELD.remove(e.getUUID());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        // ใช้สำเนา เพราะดาเมจอาจทำให้เกิด task ใหม่ระหว่างวนลูป
        for (Task task : new ArrayList<>(TASKS)) if (task.tick()) TASKS.remove(task);
        TASKS.addAll(TASKS_LATER);
        TASKS_LATER.clear();
    }

    /** กันม็อบค้างแข็งถ้าเกมปิดหรือเด้งกลาง cut screen */
    @SubscribeEvent
    public static void join(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide && !HELD.contains(e.getEntity().getUUID())) release(e.getEntity());
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent e) {
        TASKS.forEach(Task::abort);
        TASKS.clear(); BUSY.clear(); HELD.clear();
    }
}
