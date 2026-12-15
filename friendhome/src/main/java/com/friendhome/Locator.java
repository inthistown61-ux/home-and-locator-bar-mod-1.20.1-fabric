package com.friendhome;

import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/** Server side of the locator bar: tells each modded client where the other players are. */
public final class Locator {
    public static final Identifier ID = new Identifier("friendhome", "locator");
    private static int counter;

    public static void tick(MinecraftServer server) {
        if (++counter % 10 != 0) return;
        for (ServerPlayerEntity viewer : server.getPlayerManager().getPlayerList()) {
            if (!ServerPlayNetworking.canSend(viewer, ID)) continue;
            List<ServerPlayerEntity> others = server.getPlayerManager().getPlayerList().stream()
                    .filter(o -> o != viewer && !o.isSpectator() && o.getWorld() == viewer.getWorld()).toList();
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeVarInt(others.size());
            for (ServerPlayerEntity o : others) {
                buf.writeUuid(o.getUuid());
                buf.writeString(o.getName().getString());
                buf.writeDouble(o.getX());
                buf.writeDouble(o.getY());
                buf.writeDouble(o.getZ());
            }
            ServerPlayNetworking.send(viewer, ID, buf);
        }
    }
}
