package com.solarkatana.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.solarkatana.*;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import java.util.*;

@Mod.EventBusSubscriber(modid = SolarKatana.ID, value = Dist.CLIENT)
public final class ClientFx {
    private static final class Effect {
        final Net.Fx fx;
        final long start = ticks;
        Effect(Net.Fx fx) { this.fx = fx; }
        float age(float partial) { return ticks - start + partial; }
        int life() {
            return fx.type() == Net.WAVE ? Timeline.WAVE_LIFE : fx.type() == Net.SUN ? Timeline.SUN_TOTAL : Timeline.CUT_END;
        }
    }

    private static final List<Effect> EFFECTS = new ArrayList<>();
    private static long ticks, lastWave;
    private static ArmorStand camera;
    private static CameraType savedView;
    private static Vec3 smoothPos, smoothLook, fromPos, fromLook;
    private static float blendStart, fromRoll;
    private static int lastShot = -1;
    private static float roll;

    public static void receive(Net.Fx fx) {
        if (fx.type() == Net.STOP) EFFECTS.removeIf(e -> e.fx.type() == Net.CUT && e.fx.caster() == fx.caster());
        else EFFECTS.add(new Effect(fx));
        while (EFFECTS.size() > 40) EFFECTS.remove(0);
    }

    /** ฉากคัตซีนที่ผู้เล่นคนนี้เป็นคนใช้ */
    private static Effect mine(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        for (Effect e : EFFECTS) {
            if (e.fx.caster() != mc.player.getId() || e.fx.type() == Net.WAVE) continue;
            if (e.age(partial) < (e.fx.type() == Net.SUN ? Timeline.SUN_TOTAL : Timeline.CUT_END)) return e;
        }
        return null;
    }

    @Mod.EventBusSubscriber(modid = SolarKatana.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Keys {
        static final KeyMapping SUN = key("sun", GLFW.GLFW_KEY_C), CUT = key("cut", GLFW.GLFW_KEY_V);

        private static KeyMapping key(String n, int code) {
            return new KeyMapping("key.solarkatana." + n, InputConstants.Type.KEYSYM, code, "key.categories.solarkatana");
        }

        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent e) { e.register(SUN); e.register(CUT); }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END) return;
        if (mc.level == null) { EFFECTS.clear(); restore(); return; }
        if (mc.isPaused()) return;
        ticks++;
        EFFECTS.removeIf(x -> x.age(0) > x.life());
        while (Keys.SUN.consumeClick()) Net.send(Net.SUN);
        while (Keys.CUT.consumeClick()) Net.send(Net.CUT);
        if (mine(0) == null) restore();
        for (Effect x : EFFECTS) sounds(mc, x);
    }

    private static void play(Minecraft mc, net.minecraft.sounds.SoundEvent s, float pitch, float volume) {
        mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(s, pitch, volume));
    }

    private static void sounds(Minecraft mc, Effect x) {
        if (mc.player == null || x.fx.caster() != mc.player.getId() || x.fx.type() == Net.WAVE) return;
        int t = (int) (ticks - x.start);
        if (x.fx.type() == Net.SUN) {
            if (t == 1 || t == Timeline.SUN_END) play(mc, net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, 0.6f, 1);
            if (t == Timeline.SUN_SLASH || t == Timeline.SWING) {
                play(mc, net.minecraft.sounds.SoundEvents.TRIDENT_THUNDER, 0.7f, 1);
                play(mc, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, 0.5f, 1);
            }
        } else {
            if (t == 5) play(mc, net.minecraft.sounds.SoundEvents.ELYTRA_FLYING, 0.6f, 1);
            if (t == Timeline.LIFT) play(mc, net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.6f, 1);
            if (t == Timeline.SLASH) play(mc, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, 1.4f, 1);
            if (t >= Timeline.SLASH && t < Timeline.DIVE) {
                int i = Timeline.hitAt(t);
                if (t == (int) Math.ceil(Scenes.launch(i)) && (i < Timeline.MID_HITS || i % 4 == 0))
                    play(mc, net.minecraft.sounds.SoundEvents.WARDEN_SONIC_BOOM, 1.3f, 0.45f);
                if (t == (int) ((Timeline.hitStart(i) + Timeline.hitStart(i + 1)) / 2))
                    play(mc, net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f + mc.level.random.nextFloat() * 0.8f, 1);
            }
            if (t == Timeline.DIVE || t == Timeline.STRIKE) play(mc, net.minecraft.sounds.SoundEvents.TRIDENT_THUNDER, 1, 1);
            if (t == Timeline.LAND) {
                play(mc, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, 0.5f, 1);
                play(mc, net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, 0.6f, 1);
            }
        }
    }

    private static void restore() {
        if (camera == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.setCameraEntity(mc.player);
        if (savedView != null) mc.options.setCameraType(savedView);
        camera = null;
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.START || mc.level == null || mc.player == null) return;
        Effect x = mine(e.renderTickTime);
        if (x == null) return;
        float t = x.age(e.renderTickTime);
        Vec3 o = x.fx.pos(), dir = x.fx.dir();
        Director.Shot s = x.fx.type() == Net.SUN ? Director.sweep(o, dir, t) : Director.cut(o, dir, x.fx.seed(), t);
        // เปลี่ยนช็อตแบบเลื่อนกล้องต่อเนื่อง ไม่ตัดฉับ
        if (camera == null) {
            fromPos = s.pos(); fromLook = s.look(); fromRoll = s.roll(); blendStart = t;
        } else if (s.id() != lastShot) {
            fromPos = smoothPos; fromLook = smoothLook; fromRoll = roll; blendStart = t;
        }
        double u = Scenes.smooth((t - blendStart) / 18.0);
        smoothPos = fromPos.lerp(s.pos(), u);
        smoothLook = fromLook.lerp(s.look(), u);
        roll = fromRoll + net.minecraft.util.Mth.wrapDegrees(s.roll() - fromRoll) * (float) u;
        lastShot = s.id();
        Vec3 pos = smoothPos, look = smoothLook;
        if (camera == null) {
            camera = new ArmorStand(mc.level, pos.x, pos.y, pos.z);
            savedView = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        Vec3 d = look.subtract(pos);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        double y = pos.y - camera.getEyeHeight();
        camera.setPos(pos.x, y, pos.z);
        camera.xo = camera.xOld = pos.x;
        camera.yo = camera.yOld = y;
        camera.zo = camera.zOld = pos.z;
        camera.setYRot(yaw); camera.setXRot(pitch);
        camera.yRotO = camera.yHeadRot = camera.yHeadRotO = yaw;
        camera.xRotO = pitch;
        if (mc.getCameraEntity() != camera) mc.setCameraEntity(camera);
    }

    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles e) {
        for (Effect x : EFFECTS) {
            float t = x.age((float) e.getPartialTick());
            if (x.fx.type() == Net.CUT && camera != null && x == mine((float) e.getPartialTick())) e.setRoll(e.getRoll() + roll);
            float since = x.fx.type() == Net.CUT ? t - Timeline.LAND : x.fx.type() == Net.SUN ? t - Timeline.SWING : -1;
            if (since >= 0 && since < 45) {
                float a = (45 - since) / 45 * 3.5f;
                e.setRoll(e.getRoll() + a * (float) Math.sin(since * 3.1));
                e.setPitch(e.getPitch() + a * (float) Math.sin(since * 4.3));
            }
        }
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        Effect x = mine((float) e.getPartialTick());
        if (x == null || x.fx.type() != Net.CUT) return;
        float t = x.age((float) e.getPartialTick());
        if (t < Timeline.SLASH || t > Timeline.DIVE) return;
        int i = Timeline.hitAt(t);
        double d = Scenes.progress(i, t) - 0.5;
        e.setFOV(e.getFOV() * (1 - 0.08 * Math.exp(-d * d * 40))); // ซูมกระแทกจังหวะฟัน
    }

    @SubscribeEvent
    public static void world(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || mc.level == null || EFFECTS.isEmpty()) return;
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        Vec3 eye = e.getCamera().getPosition();
        pose.pushPose();
        pose.translate(-eye.x, -eye.y, -eye.z);
        for (Effect x : EFFECTS) {
            float t = x.age(e.getPartialTick());
            Vec3 o = x.fx.pos(), dir = x.fx.dir();
            long seed = x.fx.seed();
            if (x.fx.type() == Net.WAVE) {
                Scenes.wave(buf, pose, o, dir, seed, t);
            } else if (x.fx.type() == Net.SUN) {
                Scenes.sweep(buf, pose, o, dir, seed, t);
                if (mc.level.getEntity(x.fx.caster()) instanceof AbstractClientPlayer p)
                    Hero.sweep(p, buf, pose, o, dir, t);
            } else {
                Vec3 center = o.add(0, Timeline.LIFT_HEIGHT, 0);
                if (t > 5 && t < 170) Scenes.plane(buf, pose, Scenes.planePos(center, dir, t), dir, t);
                if (t < Timeline.LAND) Scenes.swords(buf, pose, center, dir, seed, t);
                Scenes.impacts(buf, pose, o, dir, seed, t);
                if (mc.level.getEntity(x.fx.caster()) instanceof AbstractClientPlayer p)
                    Hero.cut(p, buf, pose, o, dir, seed, t);
                Scenes.arena(buf, pose, o, dir, seed, t);
                if (t > Timeline.SLASH) Scenes.slashes(buf, pose, o, seed, t);
                Scenes.explosion(buf, pose, center, t - Timeline.LAND, Timeline.CUT_END - Timeline.LAND, Timeline.BLAST, seed);
                Scenes.explosion(buf, pose, o, t - Timeline.LAND - 6, Timeline.CUT_END - Timeline.LAND - 6, Timeline.BLAST * 0.6, seed + 1);
            }
        }
        pose.popPose();
        for (Effect x : EFFECTS) { // ร่างเป้าหมายขาดครึ่ง
            float t = x.age(e.getPartialTick());
            if (x.fx.type() == Net.CUT && t >= Timeline.STRIKE && t < Timeline.LAND + 12 && mc.level.getEntity(x.fx.target()) != null)
                Slicer.halves(mc.level.getEntity(x.fx.target()), buf, pose, eye, e.getPartialTick(), t - Timeline.STRIKE);
        }
        buf.endBatch();
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Effect x = mine(e.getPartialTick());
        if (x == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float t = x.age(e.getPartialTick());
        if (x.fx.type() == Net.SUN) {
            if (t >= Timeline.SUN_SPACE && t < Timeline.SUN_END) Space.draw(g, w, h, t, x.fx.seed());
        } else {
            if (t > Timeline.SLASH && t < Timeline.LAND) { // เปลี่ยนสีจอตอนสโลโมชั่น
                g.fill(0, 0, w, h, 0x48180A60);
                g.fillGradient(0, 0, w, h / 3, 0x9000A0FF, 0x0000A0FF);
                g.fillGradient(0, h * 2 / 3, w, h, 0x00FF00C8, 0x90FF00C8);
                int hits = 0;
                while (hits < Timeline.HITS && t >= (Timeline.hitStart(hits) + Timeline.hitStart(hits + 1)) / 2) hits++;
                g.drawString(Minecraft.getInstance().font, "SLOW MOTION  " + hits + " HITS", 12, h / 8 + 6, 0xFFEFFFFF);
            }
            float strike = t - Timeline.STRIKE;
            if (strike >= 0 && strike < 6) g.fill(0, 0, w, h, (int) (240 * (1 - strike / 6)) << 24 | 0xFFFFFF);
            float since = t - Timeline.LAND;
            if (since >= 0 && since < 10) g.fill(0, 0, w, h, (int) (230 * (1 - since / 10)) << 24 | 0xFFFFFF);
        }
        int bar = h / 9;
        if (x.fx.type() == Net.SUN && t >= Timeline.SUN_END && t < Timeline.SUN_END + 8)
            g.fill(0, 0, w, h, (int) (255 * (1 - (t - Timeline.SUN_END) / 8)) << 24 | 0xFFF4DC);
        if (x.fx.type() == Net.CUT || t < Timeline.SUN_SPACE || t >= Timeline.SUN_END) {
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
    }

    @SubscribeEvent
    public static void overlays(RenderGuiOverlayEvent.Pre e) { if (mine(0) != null) e.setCanceled(true); }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) { if (mine(0) != null) e.setCanceled(true); }

    @SubscribeEvent
    public static void hideReal(RenderPlayerEvent.Pre e) {
        for (Effect x : EFFECTS)
            if (x.fx.type() != Net.WAVE && x.fx.caster() == e.getEntity().getId()) e.setCanceled(true);
    }

    /** ซ่อนร่างเดิมหลังโดนผ่า */
    @SubscribeEvent
    public static void hideTarget(RenderLivingEvent.Pre<?, ?> e) {
        if (Slicer.drawing) return;
        for (Effect x : EFFECTS)
            if (x.fx.type() == Net.CUT && x.fx.target() == e.getEntity().getId() && x.age(e.getPartialTick()) >= Timeline.STRIKE)
                e.setCanceled(true);
    }

    @SubscribeEvent
    public static void move(MovementInputUpdateEvent e) {
        if (mine(0) == null) return;
        var in = e.getInput();
        in.forwardImpulse = in.leftImpulse = 0;
        in.up = in.down = in.left = in.right = in.jumping = in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        if (mine(0) != null) { e.setSwingHand(false); e.setCanceled(true); return; }
        if (mc.player != null && e.isAttack() && mc.player.getMainHandItem().is(SolarKatana.KATANA.get())) {
            if (ticks - lastWave >= 3) { // กันการยิงรัวทุก tick ตอนกดค้างใส่บล็อก
                lastWave = ticks;
                Net.send(Net.WAVE);
                e.setSwingHand(true);
            } else e.setSwingHand(false);
            e.setCanceled(true);
        }
    }
}
