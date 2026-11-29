package com.unstableorbitals.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.unstableorbitals.config.Defaults;
import com.unstableorbitals.config.OrbitalConfig;
import com.unstableorbitals.rod.RodFactory;
import com.unstableorbitals.rod.RodType;
import com.unstableorbitals.util.Raycast;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * /osc give <players> <rod> [args...] [amount] [infinite]  and  /osc reload.
 * There are no toggle commands and no settings commands: a rod is configured only by its give arguments.
 */
public final class OscCommand {
    private record Param(String name, ArgumentType<?> type, List<String> suggestions) {}

    private static final List<String> BOSSES = List.of("warden", "wither", "creaking");
    private static final List<String> COORD_SUGGESTIONS = List.of("crosshair", "~", "0");

    private OscCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> give = Commands.literal("give");
        var players = Commands.argument("players", EntityArgument.players());

        players.then(rod(RodType.STAB, true, intParam("width", 1, "1", "3", "5", "9")));
        players.then(rod(RodType.NUKE, true, intParam("rings", 1, "5", "10", "20")));
        players.then(rod(RodType.CHAOS, true, intParam("size", 1, "4", "8", "16")));
        players.then(rod(RodType.WITHER, true, intParam("delay", 1, "20", "60", "100"), intParam("range", 1, "10", "20", "40")));
        players.then(rod(RodType.WITHERNUKE, true, intParam("rings", 1, "3", "6", "12")));
        players.then(rod(RodType.WITHERSTAB, true, intParam("grid", 1, "3", "5", "9")));
        players.then(rod(RodType.RAILGUN, true, intParam("arrows", 1, "20", "40", "100"),
                new Param("speed", DoubleArgumentType.doubleArg(0.1), List.of("3.0", "6.0", "10.0")),
                new Param("spread", DoubleArgumentType.doubleArg(0.0), List.of("1.0", "3.0", "6.0"))));
        players.then(rod(RodType.RAILGUNWIDE, true, intParam("arrows", 1, "30", "60", "120"),
                new Param("spacing", DoubleArgumentType.doubleArg(0.1), List.of("0.5", "1.0", "2.0"))));
        players.then(rod(RodType.RAILGUNAERIAL, true, intParam("grid", 1, "4", "8", "16")));
        players.then(rod(RodType.WOLF, true, intParam("count", 1, "10", "50", "200"),
                new Param("invisible", BoolArgumentType.bool(), List.of("true", "false"))));
        players.then(rod(RodType.BOSS, true, new Param("boss", StringArgumentType.word(), BOSSES)));
        players.then(rod(RodType.GOLEM, true, intParam("count", 1, "5", "20", "50")));
        players.then(rod(RodType.STASIS, true, coord("x"), coord("y"), coord("z")));
        players.then(rod(RodType.STASISTOTEM, false, coord("x"), coord("y"), coord("z")));
        players.then(rod(RodType.MAFIA, true));
        players.then(rod(RodType.THORNS, true, intParam("seconds", 1, "5", "10", "30"),
                new Param("damage", DoubleArgumentType.doubleArg(0.0), List.of("1.0", "2.0", "5.0"))));
        players.then(rod(RodType.REDSTONE, true));
        give.then(players);

        dispatcher.register(Commands.literal("osc")
                .requires(OscCommand::allowed)
                .then(give)
                .then(Commands.literal("reload").executes(OscCommand::reload)));
    }

    /** commandPermissionLevel from the config: 0 everyone ... 4 owner. Re-read on every check. */
    private static boolean allowed(CommandSourceStack source) {
        var check = switch (OrbitalConfig.get().commandPermissionLevel) {
            case 0 -> Commands.LEVEL_ALL;
            case 1 -> Commands.LEVEL_MODERATORS;
            case 2 -> Commands.LEVEL_GAMEMASTERS;
            case 3 -> Commands.LEVEL_ADMINS;
            default -> Commands.LEVEL_OWNERS;
        };
        Predicate<CommandSourceStack> predicate = Commands.hasPermission(check);
        return predicate.test(source);
    }

    private static Param intParam(String name, int min, String... suggestions) {
        return new Param(name, IntegerArgumentType.integer(min), List.of(suggestions));
    }

    private static Param coord(String name) {
        return new Param(name, StringArgumentType.word(), COORD_SUGGESTIONS);
    }

    private static SuggestionProvider<CommandSourceStack> suggest(List<String> values) {
        return (context, builder) -> SharedSuggestionProvider.suggest(values, builder);
    }

    /** Builds "/osc give <players> <rod> [params...] [amount] [infinite]" with a handler on every valid prefix. */
    private static LiteralArgumentBuilder<CommandSourceStack> rod(RodType type, boolean infiniteAllowed, Param... params) {
        List<Param> all = new ArrayList<>(List.of(params));
        all.add(new Param("amount", IntegerArgumentType.integer(1, 64), List.of("1", "5", "16", "64")));
        if (infiniteAllowed) {
            all.add(new Param("infinite", BoolArgumentType.bool(), List.of("false", "true")));
        }

        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(type.id());
        root.executes(ctx -> give(ctx, type));

        ArgumentBuilder<CommandSourceStack, ?> chain = null;
        for (int i = all.size() - 1; i >= 0; i--) {
            Param p = all.get(i);
            RequiredArgumentBuilder<CommandSourceStack, ?> node = Commands.argument(p.name(), p.type());
            node.suggests(suggest(p.suggestions()));
            node.executes(ctx -> give(ctx, type));
            if (chain != null) {
                node.then(chain);
            }
            chain = node;
        }
        if (chain != null) {
            root.then(chain);
        }
        return root;
    }

    // ------------------------------------------------------------------ execution

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        List<String> report = OrbitalConfig.reload();
        CommandSourceStack source = ctx.getSource();
        source.sendSuccess(() -> Component.literal("Unstable Orbitals config reloaded.").withStyle(ChatFormatting.GREEN), true);
        for (String line : report) {
            source.sendSuccess(() -> Component.literal(" - " + line).withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private static int give(CommandContext<CommandSourceStack> ctx, RodType type) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        OrbitalConfig cfg = OrbitalConfig.get();
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "players");
        List<String> notes = new ArrayList<>();
        Map<String, Object> s = new LinkedHashMap<>();

        switch (type) {
            case STAB -> s.put("width", clamp(notes, "width", optInt(ctx, "width"), Defaults.STAB_WIDTH, 1, cfg.maxStabWidth));
            case NUKE -> s.put("rings", clamp(notes, "rings", optInt(ctx, "rings"), Defaults.NUKE_RINGS, 1, cfg.maxNukeRings));
            case CHAOS -> s.put("size", clamp(notes, "size", optInt(ctx, "size"), Defaults.CHAOS_SIZE, 1, cfg.maxChaosSize));
            case WITHER -> {
                s.put("delay", clamp(notes, "delay", optInt(ctx, "delay"), Defaults.WITHER_DELAY, Defaults.WITHER_MIN_DELAY, 6000));
                s.put("range", clamp(notes, "range", optInt(ctx, "range"), Defaults.WITHER_RANGE, 1, Defaults.WITHER_MAX_RANGE));
            }
            case WITHERNUKE -> s.put("rings", clamp(notes, "rings", optInt(ctx, "rings"), Defaults.WITHER_NUKE_RINGS, 1, cfg.maxNukeRings));
            case WITHERSTAB -> s.put("grid", clamp(notes, "grid", optInt(ctx, "grid"), Defaults.WITHER_STAB_GRID, 1, Defaults.WITHER_STAB_MAX_GRID));
            case RAILGUN -> {
                s.put("arrows", clamp(notes, "arrows", optInt(ctx, "arrows"), Defaults.RAILGUN_ARROWS, 1, cfg.maxArrows));
                s.put("speed", clamp(notes, "speed", optDouble(ctx, "speed"), Defaults.RAILGUN_SPEED, 0.1, Defaults.RAILGUN_MAX_SPEED));
                s.put("spread", clamp(notes, "spread", optDouble(ctx, "spread"), Defaults.RAILGUN_SPREAD, 0.0, Defaults.RAILGUN_MAX_SPREAD));
            }
            case RAILGUNWIDE -> {
                s.put("arrows", clamp(notes, "arrows", optInt(ctx, "arrows"), Defaults.RAILGUN_WIDE_ARROWS, 1, cfg.maxArrows));
                s.put("spacing", clamp(notes, "spacing", optDouble(ctx, "spacing"), Defaults.RAILGUN_WIDE_SPACING, 0.1, Defaults.RAILGUN_WIDE_MAX_SPACING));
            }
            case RAILGUNAERIAL -> {
                int maxGrid = Math.max(1, Math.min(Defaults.RAILGUN_AERIAL_MAX_GRID, (int) Math.sqrt(cfg.maxArrows)));
                s.put("grid", clamp(notes, "grid", optInt(ctx, "grid"), Defaults.RAILGUN_AERIAL_GRID, 1, maxGrid));
            }
            case WOLF -> {
                s.put("count", clamp(notes, "count", optInt(ctx, "count"), Defaults.WOLF_COUNT, 1, cfg.maxWolves));
                Boolean invisible = optBool(ctx, "invisible");
                s.put("invisible", invisible == null || invisible);
            }
            case BOSS -> {
                String boss = optString(ctx, "boss");
                if (boss == null) {
                    throw error("Usage: /osc give <players> boss <warden|wither|creaking>");
                }
                boss = boss.toLowerCase(java.util.Locale.ROOT);
                if (!BOSSES.contains(boss)) {
                    throw error("Unknown boss '" + boss + "'. Use warden, wither or creaking.");
                }
                s.put("boss", boss);
            }
            case GOLEM -> s.put("count", clamp(notes, "count", optInt(ctx, "count"), Defaults.GOLEM_COUNT, 1, cfg.maxGolems));
            case STASIS, STASISTOTEM -> putDestination(source, ctx, s, cfg);
            case THORNS -> {
                s.put("seconds", clamp(notes, "seconds", optInt(ctx, "seconds"), Defaults.THORNS_SECONDS, 1, Defaults.THORNS_MAX_SECONDS));
                s.put("damage", clamp(notes, "damage", optDouble(ctx, "damage"), Defaults.THORNS_DAMAGE, 0.0, Defaults.THORNS_MAX_DAMAGE));
            }
            case MAFIA, REDSTONE -> { /* no settings */ }
        }

        int amount = clamp(notes, "amount", optInt(ctx, "amount"), 1, 1, 64);
        boolean infinite = !type.isTotem() && Boolean.TRUE.equals(optBool(ctx, "infinite"));

        for (String note : notes) {
            source.sendSuccess(() -> Component.literal(note).withStyle(ChatFormatting.YELLOW), false);
        }

        int given = 0;
        for (ServerPlayer player : targets) {
            for (int i = 0; i < amount; i++) {
                ItemStack stack = RodFactory.create(type, s, infinite);
                if (!player.getInventory().add(stack)) {
                    player.drop(stack, false);
                }
                given++;
            }
        }

        final int total = given;
        final String who = targets.size() == 1 ? targets.iterator().next().getName().getString() : targets.size() + " players";
        source.sendSuccess(() -> Component.literal("Gave " + total + " x " + type.displayName()
                + (infinite ? " (infinite)" : "") + " to " + who + ".").withStyle(ChatFormatting.GREEN), true);
        return total;
    }

    /** Resolves the x y z arguments (number, ~ relative to the sender, or "crosshair") and the sender's dimension. */
    private static void putDestination(CommandSourceStack source, CommandContext<CommandSourceStack> ctx,
                                       Map<String, Object> out, OrbitalConfig cfg) throws CommandSyntaxException {
        String rx = optString(ctx, "x");
        String ry = optString(ctx, "y");
        String rz = optString(ctx, "z");
        if (rx == null || ry == null || rz == null) {
            throw error("Usage: /osc give <players> stasis <x|crosshair> <y|crosshair> <z|crosshair>");
        }
        Vec3 cross = null;
        if (isCrosshair(rx) || isCrosshair(ry) || isCrosshair(rz)) {
            ServerPlayer giver = source.getPlayerOrException();
            cross = Raycast.blockHitOutside(giver, cfg.raycastRange);
            if (cross == null) {
                throw error("'crosshair' needs you to look at a block within " + cfg.raycastRange + " blocks.");
            }
        }
        Vec3 here = source.getPosition();
        out.put("x", round2(coordinate(rx, here.x, cross == null ? 0 : cross.x)));
        out.put("y", round2(coordinate(ry, here.y, cross == null ? 0 : cross.y)));
        out.put("z", round2(coordinate(rz, here.z, cross == null ? 0 : cross.z)));
        out.put("dim", source.getLevel().dimension().identifier().toString());
    }

    private static boolean isCrosshair(String raw) {
        return raw.equalsIgnoreCase("crosshair");
    }

    private static double coordinate(String raw, double sender, double crosshair) throws CommandSyntaxException {
        String text = raw.trim();
        if (isCrosshair(text)) {
            return crosshair;
        }
        try {
            if (text.startsWith("~")) {
                String offset = text.substring(1);
                return offset.isEmpty() ? sender : sender + Double.parseDouble(offset);
            }
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw error("'" + raw + "' is not a number, ~, ~offset or crosshair.");
        }
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static CommandSyntaxException error(String message) {
        return new SimpleCommandExceptionType(new LiteralMessage(message)).create();
    }

    // ------------------------------------------------------------------ argument helpers

    private static Integer optInt(CommandContext<CommandSourceStack> ctx, String name) {
        try {
            return IntegerArgumentType.getInteger(ctx, name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Double optDouble(CommandContext<CommandSourceStack> ctx, String name) {
        try {
            return DoubleArgumentType.getDouble(ctx, name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Boolean optBool(CommandContext<CommandSourceStack> ctx, String name) {
        try {
            return BoolArgumentType.getBool(ctx, name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String optString(CommandContext<CommandSourceStack> ctx, String name) {
        try {
            return StringArgumentType.getString(ctx, name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Clamps to [min, max] (the max usually being a config limit) and tells the sender when the value changed. */
    private static int clamp(List<String> notes, String name, Integer value, int def, int min, int max) {
        int wanted = value == null ? def : value;
        int upper = Math.max(min, max);
        int used = Math.max(min, Math.min(wanted, upper));
        if (used != wanted) {
            notes.add(name + " " + wanted + " is outside " + min + ".." + upper + ", using " + used + ".");
        }
        return used;
    }

    private static double clamp(List<String> notes, String name, Double value, double def, double min, double max) {
        double wanted = value == null ? def : value;
        double used = Math.max(min, Math.min(wanted, Math.max(min, max)));
        if (used != wanted) {
            notes.add(name + " " + wanted + " is outside " + min + ".." + max + ", using " + used + ".");
        }
        return used;
    }
}
