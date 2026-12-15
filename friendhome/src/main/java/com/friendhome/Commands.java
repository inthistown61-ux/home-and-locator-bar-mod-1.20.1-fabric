package com.friendhome;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class Commands {
    private record Request(UUID from, long expires) {}

    private static final Map<UUID, Request> REQUESTS = new HashMap<>(); // keyed by the player asked
    private static final long EXPIRY_MS = 60_000;

    public static void register(CommandDispatcher<ServerCommandSource> d) {
        d.register(CommandManager.literal("sethome").then(CommandManager.argument("name", StringArgumentType.greedyString())
                .executes(Commands::setHome)));

        d.register(CommandManager.literal("home")
                .executes(ctx -> openMenu(ctx))
                .then(CommandManager.argument("name", StringArgumentType.greedyString())
                        .suggests((ctx, b) -> CommandSource.suggestMatching(homeNames(ctx), b))
                        .executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            return teleportHome(p, StringArgumentType.getString(ctx, "name")) ? 1 : 0;
                        })));

        d.register(CommandManager.literal("homes").executes(Commands::openMenu));

        d.register(CommandManager.literal("delhome").then(CommandManager.argument("name", StringArgumentType.greedyString())
                .suggests((ctx, b) -> CommandSource.suggestMatching(homeNames(ctx), b))
                .executes(Commands::delHome)));

        d.register(CommandManager.literal("back").executes(Commands::back));

        d.register(CommandManager.literal("tpa").then(CommandManager.argument("player", EntityArgumentType.player())
                .executes(Commands::tpa)));
        d.register(CommandManager.literal("tpaccept").executes(Commands::tpaccept));
        d.register(CommandManager.literal("tpdeny").executes(Commands::tpdeny));
    }

    private static Iterable<String> homeNames(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity p = ctx.getSource().getPlayer();
        return p == null ? java.util.List.of() : HomeStore.of(p.getUuid()).keySet();
    }

    private static int openMenu(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        HomeMenu.open(ctx.getSource().getPlayerOrThrow());
        return 1;
    }

    private static int setHome(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
        String name = StringArgumentType.getString(ctx, "name").trim();
        if (name.isEmpty() || name.length() > 24) return fail(ctx, "Home names must be 1 to 24 characters.");

        String existing = HomeStore.find(p.getUuid(), name);
        Map<String, Loc> homes = HomeStore.of(p.getUuid());
        if (existing == null && homes.size() >= HomeStore.MAX) {
            return fail(ctx, "You already have " + HomeStore.MAX + " homes. Remove one with /delhome <name>.");
        }
        if (existing != null) homes.remove(existing);
        homes.put(name, Loc.of(p));
        HomeStore.save();
        return ok(ctx, "Home '" + name + "' saved.");
    }

    private static int delHome(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
        String found = HomeStore.find(p.getUuid(), StringArgumentType.getString(ctx, "name"));
        if (found == null) return fail(ctx, "You have no home with that name.");
        HomeStore.of(p.getUuid()).remove(found);
        HomeStore.save();
        return ok(ctx, "Home '" + found + "' removed.");
    }

    /** Used by the command and by the menu. */
    public static boolean teleportHome(ServerPlayerEntity p, String name) {
        String found = HomeStore.find(p.getUuid(), name);
        if (found == null) {
            p.sendMessage(Text.literal("You have no home with that name.").formatted(Formatting.RED));
            return false;
        }
        if (!Teleports.go(p, HomeStore.of(p.getUuid()).get(found))) {
            p.sendMessage(Text.literal("That home's dimension is not available.").formatted(Formatting.RED));
            return false;
        }
        p.sendMessage(Text.literal("Teleported to '" + found + "'.").formatted(Formatting.GREEN));
        return true;
    }

    private static int back(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
        Loc last = Teleports.lastLocation(p);
        if (last == null) return fail(ctx, "There is nowhere to go back to.");
        if (!Teleports.go(p, last)) return fail(ctx, "That dimension is not available.");
        return ok(ctx, "Teleported back.");
    }

    private static int tpa(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerPlayerEntity from = ctx.getSource().getPlayerOrThrow();
        ServerPlayerEntity to = EntityArgumentType.getPlayer(ctx, "player");
        if (from == to) return fail(ctx, "You cannot teleport to yourself.");

        REQUESTS.put(to.getUuid(), new Request(from.getUuid(), System.currentTimeMillis() + EXPIRY_MS));
        to.sendMessage(Text.literal(from.getName().getString() + " wants to teleport to you. ").formatted(Formatting.YELLOW)
                .append(button("[Accept]", Formatting.GREEN, "/tpaccept"))
                .append(Text.literal(" "))
                .append(button("[Deny]", Formatting.RED, "/tpdeny")));
        return ok(ctx, "Request sent to " + to.getName().getString() + ". It expires in 60 seconds.");
    }

    private static Text button(String label, Formatting color, String command) {
        return Text.literal(label).styled(s -> s.withColor(color).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    private static int tpaccept(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerPlayerEntity me = ctx.getSource().getPlayerOrThrow();
        Request r = REQUESTS.remove(me.getUuid());
        if (r == null || r.expires() < System.currentTimeMillis()) return fail(ctx, "You have no pending request.");
        ServerPlayerEntity from = ctx.getSource().getServer().getPlayerManager().getPlayer(r.from());
        if (from == null) return fail(ctx, "That player is no longer online.");
        Teleports.goToPlayer(from, me);
        from.sendMessage(Text.literal("Teleported to " + me.getName().getString() + ".").formatted(Formatting.GREEN));
        return ok(ctx, "Request accepted.");
    }

    private static int tpdeny(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerPlayerEntity me = ctx.getSource().getPlayerOrThrow();
        Request r = REQUESTS.remove(me.getUuid());
        if (r == null || r.expires() < System.currentTimeMillis()) return fail(ctx, "You have no pending request.");
        ServerPlayerEntity from = ctx.getSource().getServer().getPlayerManager().getPlayer(r.from());
        if (from != null) from.sendMessage(Text.literal(me.getName().getString() + " denied your request.").formatted(Formatting.RED));
        return ok(ctx, "Request denied.");
    }

    private static int ok(CommandContext<ServerCommandSource> ctx, String message) {
        ctx.getSource().sendFeedback(() -> Text.literal(message).formatted(Formatting.GREEN), false);
        return 1;
    }

    private static int fail(CommandContext<ServerCommandSource> ctx, String message) {
        ctx.getSource().sendError(Text.literal(message));
        return 0;
    }
}
