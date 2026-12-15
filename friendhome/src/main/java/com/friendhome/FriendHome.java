package com.friendhome;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FriendHome implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("friendhome");

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(HomeStore::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> HomeStore.save());
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> Commands.register(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(Locator::tick);
        // /back also returns you to where you died
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity p) Teleports.remember(p);
        });
    }
}
