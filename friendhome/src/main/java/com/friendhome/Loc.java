package com.friendhome;

import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

/** A saved position. Public fields so Gson can store it. */
public class Loc {
    public String dim;
    public double x, y, z;
    public float yaw, pitch;

    public static Loc of(ServerPlayerEntity p) {
        Loc l = new Loc();
        l.dim = p.getServerWorld().getRegistryKey().getValue().toString();
        l.x = p.getX();
        l.y = p.getY();
        l.z = p.getZ();
        l.yaw = p.getYaw();
        l.pitch = p.getPitch();
        return l;
    }

    public ServerWorld world(MinecraftServer server) {
        Identifier id = Identifier.tryParse(dim);
        return id == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, id));
    }

    public String describe() {
        return Math.round(x) + ", " + Math.round(y) + ", " + Math.round(z) + " ("
                + dim.replace("minecraft:", "") + ")";
    }
}
