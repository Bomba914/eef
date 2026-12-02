package com.easyfind;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class EasyFindConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static EasyFindConfig instance;

    public String command = "easyfind";
    public int gridSize = 16;

    public static boolean isValidCommand(String s) {
        return s != null && s.matches("[a-z0-9_]{1,32}");
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("easyfind.json");
    }

    public static EasyFindConfig get() {
        if (instance == null) {
            EasyFindConfig loaded = null;
            try {
                if (Files.exists(path())) {
                    loaded = GSON.fromJson(Files.readString(path()), EasyFindConfig.class);
                }
            } catch (Exception ignored) {
            }
            if (loaded == null) loaded = new EasyFindConfig();
            if (!isValidCommand(loaded.command)) loaded.command = "easyfind";
            loaded.gridSize = Math.max(1, Math.min(LayoutIO.MAX, loaded.gridSize));
            instance = loaded;
            instance.save();
        }
        return instance;
    }

    public void save() {
        try {
            Files.writeString(path(), GSON.toJson(this));
        } catch (IOException ignored) {
        }
    }
}
