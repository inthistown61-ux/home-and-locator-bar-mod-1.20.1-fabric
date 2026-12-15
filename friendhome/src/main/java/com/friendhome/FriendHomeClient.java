package com.friendhome;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

public class FriendHomeClient implements ClientModInitializer {
    private record Target(UUID id, String name, double x, double y, double z) {}

    private record Marker(Target t, float rel, double dist, double dy) {}

    private static volatile List<Target> targets = List.of();
    private static boolean visible = true;
    private static KeyBinding toggleKey;

    private static final int BAR_WIDTH = 182;
    private static final int BAR_Y = 3;
    private static final float HALF_FOV = 90f;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.friendhome.locator",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.friendhome"));

        ClientPlayNetworking.registerGlobalReceiver(Locator.ID, (client, handler, buf, sender) -> {
            int n = buf.readVarInt();
            List<Target> list = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                list.add(new Target(buf.readUuid(), buf.readString(), buf.readDouble(), buf.readDouble(), buf.readDouble()));
            }
            targets = list;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> targets = List.of());

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.wasPressed()) visible = !visible;
        });
        HudRenderCallback.EVENT.register(FriendHomeClient::draw);
    }

    private static void draw(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!visible || mc.player == null || mc.world == null || mc.options.hudHidden) return;
        List<Target> list = targets;
        if (list.isEmpty()) return;

        int cx = ctx.getScaledWindowWidth() / 2;
        int left = cx - BAR_WIDTH / 2;
        ctx.fill(left, BAR_Y, left + BAR_WIDTH, BAR_Y + 5, 0x90000000);
        ctx.fill(cx - 1, BAR_Y, cx + 1, BAR_Y + 5, 0x50FFFFFF);

        float myYaw = mc.player.getYaw(tickDelta);
        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();

        List<Marker> markers = new ArrayList<>();
        for (Target t : list) {
            double x = t.x(), y = t.y(), z = t.z();
            PlayerEntity live = mc.world.getPlayerByUuid(t.id()); // smoother when in render distance
            if (live != null) {
                x = live.getX();
                y = live.getY();
                z = live.getZ();
            }
            double dx = x - px, dz = z - pz;
            float target = (float) Math.toDegrees(Math.atan2(-dx, dz));
            markers.add(new Marker(t, MathHelper.wrapDegrees(target - myYaw), Math.sqrt(dx * dx + dz * dz), y - py));
        }
        markers.sort(Comparator.comparingDouble(Marker::dist).reversed()); // nearest drawn last, on top

        Marker closest = null;
        for (Marker m : markers) {
            float clamped = MathHelper.clamp(m.rel(), -HALF_FOV, HALF_FOV);
            int mx = cx + Math.round(clamped / HALF_FOV * (BAR_WIDTH / 2f - 3));
            int rgb = MathHelper.hsvToRgb((m.t().id().hashCode() & 0x7FFFFFFF) % 360 / 360f, 0.65f, 1f);
            int alpha = Math.abs(m.rel()) > HALF_FOV ? 0x90 : 0xFF; // behind you: dimmer
            ctx.fill(mx - 3, BAR_Y - 1, mx + 4, BAR_Y + 6, 0xFF000000);
            ctx.fill(mx - 2, BAR_Y, mx + 3, BAR_Y + 5, (alpha << 24) | rgb);
            if (Math.abs(m.rel()) < 12 && (closest == null || Math.abs(m.rel()) <= Math.abs(closest.rel()))) closest = m;
        }

        if (closest != null) {
            String arrow = closest.dy() > 6 ? " ^" : closest.dy() < -6 ? " v" : "";
            ctx.drawCenteredTextWithShadow(mc.textRenderer,
                    closest.t().name() + "  " + Math.round(closest.dist()) + "m" + arrow, cx, BAR_Y + 10, 0xFFFFFF);
        }
    }
}
