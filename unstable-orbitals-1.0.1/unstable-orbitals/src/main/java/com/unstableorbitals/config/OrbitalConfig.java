package com.unstableorbitals.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.unstableorbitals.core.Log;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * config/unstable_orbitals.json. Every value is validated on load; an invalid or missing value is
 * repaired with its default and the file is rewritten. A completely unreadable file is moved aside
 * (.invalid) and replaced by defaults. Loading never throws.
 */
public final class OrbitalConfig {
    public enum TargetingMode { BOBBER, RAYCAST }

    /** DRILL: a fast one-per-tick stream that digs down. COLUMN: static full-height column, all TNT on one tick. */
    public enum StabMode { DRILL, COLUMN }

    public TargetingMode targetingMode = TargetingMode.BOBBER;
    public StabMode stabMode = StabMode.DRILL;
    public int raycastRange = 300;
    public int warningTicks = 10;
    /** 0 = everyone, 1 = moderator, 2 = game master (default), 3 = admin, 4 = owner. */
    public int commandPermissionLevel = 2;
    public int nukeHeight = 72;
    public int tntFuseTicks = 80;
    public int maxExplosionsPerTick = 200;
    public int maxEntitiesSpawnedPerTick = 50;
    public int maxStabWidth = 9;
    public int maxNukeRings = 20;
    public int maxChaosSize = 20;
    public int maxWolves = 1000;
    public int maxArrows = 500;
    public int maxGolems = 100;
    public double railgunDamage = 1500.0;
    public int witherMaxWaves = 100;
    public int wolfLifetimeSeconds = 0;
    public int stasisDelayTicks = 0;
    public boolean logToFile = true;

    private static volatile OrbitalConfig current = new OrbitalConfig();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static OrbitalConfig get() {
        return current;
    }

    public static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("unstable_orbitals.json");
    }

    /** (Re)loads the config from disk. Returns human readable report lines (never null, never throws). */
    public static List<String> reload() {
        List<String> report = new ArrayList<>();
        OrbitalConfig loaded = new OrbitalConfig();
        boolean rewrite = false;
        Path file = path();
        try {
            if (!Files.exists(file)) {
                report.add("No config found, wrote defaults to " + file.getFileName());
                rewrite = true;
            } else {
                String text = Files.readString(file, StandardCharsets.UTF_8);
                JsonElement root = JsonParser.parseString(text);
                if (!root.isJsonObject()) {
                    throw new IllegalStateException("root element is not a JSON object");
                }
                rewrite = loaded.apply(root.getAsJsonObject(), report);
            }
        } catch (Throwable t) {
            report.add("Config unreadable (" + t.getMessage() + "), using defaults");
            Log.warn("Could not read {}: {}", file, t.toString());
            loaded = new OrbitalConfig();
            moveAside(file);
            rewrite = true;
        }
        current = loaded;
        Log.setFileEnabled(loaded.logToFile);
        if (rewrite) {
            save(loaded, file, report);
        }
        report.add("Config active: targetingMode=" + loaded.targetingMode
                + ", warningTicks=" + loaded.warningTicks
                + ", permissionLevel=" + loaded.commandPermissionLevel);
        return report;
    }

    private static void moveAside(Path file) {
        try {
            if (Files.exists(file)) {
                Files.move(file, file.resolveSibling(file.getFileName() + ".invalid"), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Throwable t) {
            Log.warn("Could not move the invalid config aside: {}", t.toString());
        }
    }

    private static void save(OrbitalConfig c, Path file, List<String> report) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(c.toJson()) + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            report.add("Could not write config file: " + t.getMessage());
            Log.warn("Could not write {}: {}", file, t.toString());
        }
    }

    private JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("targetingMode", targetingMode.name());
        o.addProperty("stabMode", stabMode.name());
        o.addProperty("raycastRange", raycastRange);
        o.addProperty("warningTicks", warningTicks);
        o.addProperty("commandPermissionLevel", commandPermissionLevel);
        o.addProperty("nukeHeight", nukeHeight);
        o.addProperty("tntFuseTicks", tntFuseTicks);
        o.addProperty("maxExplosionsPerTick", maxExplosionsPerTick);
        o.addProperty("maxEntitiesSpawnedPerTick", maxEntitiesSpawnedPerTick);
        o.addProperty("maxStabWidth", maxStabWidth);
        o.addProperty("maxNukeRings", maxNukeRings);
        o.addProperty("maxChaosSize", maxChaosSize);
        o.addProperty("maxWolves", maxWolves);
        o.addProperty("maxArrows", maxArrows);
        o.addProperty("maxGolems", maxGolems);
        o.addProperty("railgunDamage", railgunDamage);
        o.addProperty("witherMaxWaves", witherMaxWaves);
        o.addProperty("wolfLifetimeSeconds", wolfLifetimeSeconds);
        o.addProperty("stasisDelayTicks", stasisDelayTicks);
        o.addProperty("logToFile", logToFile);
        return o;
    }

    /** @return true when the file must be rewritten (something was missing or repaired). */
    private boolean apply(JsonObject o, List<String> report) {
        Reader r = new Reader(o, report);
        String mode = r.string("targetingMode", "BOBBER");
        try {
            targetingMode = TargetingMode.valueOf(mode.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            report.add("targetingMode '" + mode + "' is invalid (BOBBER or RAYCAST), using BOBBER");
            targetingMode = TargetingMode.BOBBER;
            r.dirty = true;
        }
        String stab = r.string("stabMode", "DRILL");
        try {
            stabMode = StabMode.valueOf(stab.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            report.add("stabMode '" + stab + "' is invalid (DRILL or COLUMN), using DRILL");
            stabMode = StabMode.DRILL;
            r.dirty = true;
        }
        raycastRange = r.integer("raycastRange", 300, 1, 2000);
        warningTicks = r.integer("warningTicks", 10, 0, 200);
        commandPermissionLevel = r.integer("commandPermissionLevel", 2, 0, 4);
        nukeHeight = r.integer("nukeHeight", 72, 1, 400);
        tntFuseTicks = r.integer("tntFuseTicks", 80, 1, 600);
        maxExplosionsPerTick = r.integer("maxExplosionsPerTick", 200, 1, 5000);
        maxEntitiesSpawnedPerTick = r.integer("maxEntitiesSpawnedPerTick", 50, 1, 2000);
        maxStabWidth = r.integer("maxStabWidth", 9, 1, 31);
        maxNukeRings = r.integer("maxNukeRings", 20, 1, 60);
        maxChaosSize = r.integer("maxChaosSize", 20, 1, 40);
        maxWolves = r.integer("maxWolves", 1000, 1, 5000);
        maxArrows = r.integer("maxArrows", 500, 1, 5000);
        maxGolems = r.integer("maxGolems", 100, 1, 1000);
        railgunDamage = r.decimal("railgunDamage", 1500.0, 1.0, 1.0E9);
        witherMaxWaves = r.integer("witherMaxWaves", 100, 1, 10000);
        wolfLifetimeSeconds = r.integer("wolfLifetimeSeconds", 0, 0, 604800);
        stasisDelayTicks = r.integer("stasisDelayTicks", 0, 0, 1200);
        logToFile = r.bool("logToFile", true);
        return r.dirty;
    }

    private static final class Reader {
        private final JsonObject o;
        private final List<String> report;
        boolean dirty = false;

        Reader(JsonObject o, List<String> report) {
            this.o = o;
            this.report = report;
        }

        private JsonElement raw(String key) {
            JsonElement e = o.get(key);
            if (e == null || e.isJsonNull()) {
                report.add(key + " missing, default added");
                dirty = true;
                return null;
            }
            return e;
        }

        String string(String key, String def) {
            JsonElement e = raw(key);
            if (e == null) return def;
            try {
                if (!e.isJsonPrimitive()) throw new IllegalArgumentException();
                return e.getAsString();
            } catch (RuntimeException ex) {
                report.add(key + " is not a string, using " + def);
                dirty = true;
                return def;
            }
        }

        int integer(String key, int def, int min, int max) {
            JsonElement e = raw(key);
            if (e == null) return def;
            try {
                if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException();
                double d = e.getAsDouble();
                if (Double.isNaN(d) || d < min || d > max) {
                    report.add(key + "=" + e.getAsString() + " is outside " + min + ".." + max + ", using " + def);
                    dirty = true;
                    return def;
                }
                return (int) Math.round(d);
            } catch (RuntimeException ex) {
                report.add(key + " is not a number, using " + def);
                dirty = true;
                return def;
            }
        }

        double decimal(String key, double def, double min, double max) {
            JsonElement e = raw(key);
            if (e == null) return def;
            try {
                if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException();
                double d = e.getAsDouble();
                if (Double.isNaN(d) || Double.isInfinite(d) || d < min || d > max) {
                    report.add(key + "=" + e.getAsString() + " is outside " + min + ".." + max + ", using " + def);
                    dirty = true;
                    return def;
                }
                return d;
            } catch (RuntimeException ex) {
                report.add(key + " is not a number, using " + def);
                dirty = true;
                return def;
            }
        }

        boolean bool(String key, boolean def) {
            JsonElement e = raw(key);
            if (e == null) return def;
            try {
                if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException();
                return e.getAsBoolean();
            } catch (RuntimeException ex) {
                report.add(key + " is not true/false, using " + def);
                dirty = true;
                return def;
            }
        }
    }
}
