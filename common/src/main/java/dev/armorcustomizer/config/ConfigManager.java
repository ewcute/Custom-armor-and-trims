package dev.armorcustomizer.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.armorcustomizer.model.ModConfig;
import dev.armorcustomizer.model.Profile;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Loads/saves the local JSON config. Nothing here is ever sent to a server. */
public final class ConfigManager {
    private static final Logger LOG = LoggerFactory.getLogger("armorcustomizer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ModConfig config;

    private ConfigManager() {}

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("armorcustomizer.json");
    }

    public static synchronized ModConfig get() {
        if (config == null) load();
        return config;
    }

    public static synchronized void load() {
        ModConfig loaded = null;
        Path p = path();
        if (Files.exists(p)) {
            try {
                loaded = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), ModConfig.class);
            } catch (IOException | JsonParseException e) {
                LOG.warn("Could not read {}, starting with defaults (old file kept as .broken)", p, e);
                try { Files.move(p, p.resolveSibling("armorcustomizer.json.broken"), StandardCopyOption.REPLACE_EXISTING); }
                catch (IOException ignored) { }
            }
        }
        config = loaded != null ? loaded : new ModConfig();
        config.sanitize();
    }

    public static synchronized void save() {
        if (config == null) return;
        Path p = path();
        Path tmp = p.resolveSibling("armorcustomizer.json.tmp");
        try {
            Files.createDirectories(p.getParent());
            Files.writeString(tmp, GSON.toJson(config), StandardCharsets.UTF_8);
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.error("Could not save {}", p, e);
        }
    }

    /** Preset export format: a single profile as JSON (shareable text). */
    public static String exportProfile(Profile profile) {
        return GSON.toJson(profile);
    }

    /** @throws JsonParseException if the text is not a valid exported profile */
    public static Profile importProfile(String json) throws JsonParseException {
        Profile p = GSON.fromJson(json == null ? "" : json.trim(), Profile.class);
        if (p == null) throw new JsonParseException("empty");
        p.sanitize();
        return p;
    }
}
