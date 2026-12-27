package com.solarkatana;

import com.solarkatana.client.ClientFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    public static final int WAVE = 0, SUN = 1, CUT = 2, STOP = 3;
    private static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SolarKatana.ID, "main"), () -> "1", "1"::equals, "1"::equals);

    public record Action(int type) {}
    public record Fx(int type, int caster, int target, Vec3 pos, Vec3 dir, long seed) {}

    static void init() {
        CH.registerMessage(0, Action.class, (m, b) -> b.writeVarInt(m.type), b -> new Action(b.readVarInt()), (m, c) -> {
            c.get().enqueueWork(() -> {
                if (c.get().getSender() != null) Skills.use(c.get().getSender(), m.type);
            });
            c.get().setPacketHandled(true);
        });
        CH.registerMessage(1, Fx.class, (m, b) -> {
            b.writeVarInt(m.type); b.writeInt(m.caster); b.writeInt(m.target);
            vec(b, m.pos); vec(b, m.dir); b.writeLong(m.seed);
        }, b -> new Fx(b.readVarInt(), b.readInt(), b.readInt(), vec(b), vec(b), b.readLong()), (m, c) -> {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientFx.receive(m)));
            c.get().setPacketHandled(true);
        });
    }

    private static void vec(FriendlyByteBuf b, Vec3 v) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); }
    private static Vec3 vec(FriendlyByteBuf b) { return new Vec3(b.readDouble(), b.readDouble(), b.readDouble()); }

    public static void send(int action) { CH.sendToServer(new Action(action)); }
    public static void fx(ServerLevel level, Fx fx) { CH.send(PacketDistributor.DIMENSION.with(level::dimension), fx); }
}
