package com.friendhome;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WorldSavePath;

public final class HomeStore {
    public static final int MAX = 5;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type TYPE = new TypeToken<HashMap<String, LinkedHashMap<String, Loc>>>() {}.getType();

    private static Path file;
    private static Map<String, LinkedHashMap<String, Loc>> homes = new HashMap<>();

    public static void load(MinecraftServer server) {
        file = server.getSavePath(WorldSavePath.ROOT).resolve("friendhome.json");
        homes = new HashMap<>();
        if (!Files.exists(file)) return;
        try (Reader reader = Files.newBufferedReader(file)) {
            Map<String, LinkedHashMap<String, Loc>> loaded = GSON.fromJson(reader, TYPE);
            if (loaded != null) homes = loaded;
        } catch (Exception e) {
            FriendHome.LOG.error("Could not read homes", e);
        }
    }

    public static synchronized void save() {
        if (file == null) return;
        try (Writer writer = Files.newBufferedWriter(file)) {
            GSON.toJson(homes, TYPE, writer);
        } catch (Exception e) {
            FriendHome.LOG.error("Could not save homes", e);
        }
    }

    public static LinkedHashMap<String, Loc> of(UUID player) {
        return homes.computeIfAbsent(player.toString(), k -> new LinkedHashMap<>());
    }

    /** Case-insensitive lookup; returns the stored name or null. */
    public static String find(UUID player, String name) {
        for (String key : of(player).keySet()) {
            if (key.equalsIgnoreCase(name.trim())) return key;
        }
        return null;
    }
}
