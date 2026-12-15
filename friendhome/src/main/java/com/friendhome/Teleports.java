package com.friendhome;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

public final class Teleports {
    private static final Map<UUID, Loc> BACK = new HashMap<>();

    public static void remember(ServerPlayerEntity p) {
        BACK.put(p.getUuid(), Loc.of(p));
    }

    public static Loc lastLocation(ServerPlayerEntity p) {
        return BACK.get(p.getUuid());
    }

    /** Teleports to a saved location and remembers where the player was. */
    public static boolean go(ServerPlayerEntity p, Loc dest) {
        ServerWorld world = dest.world(p.getServer());
        if (world == null) return false;
        remember(p);
        p.teleport(world, dest.x, dest.y, dest.z, dest.yaw, dest.pitch);
        return true;
    }

    public static void goToPlayer(ServerPlayerEntity from, ServerPlayerEntity to) {
        remember(from);
        from.teleport(to.getServerWorld(), to.getX(), to.getY(), to.getZ(), to.getYaw(), to.getPitch());
    }
}
