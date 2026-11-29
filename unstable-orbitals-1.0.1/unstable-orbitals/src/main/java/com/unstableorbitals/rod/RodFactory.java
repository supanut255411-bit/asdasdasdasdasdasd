package com.unstableorbitals.rod;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Builds rod items: a vanilla fishing rod (or totem of undying) carrying custom_data, custom_name,
 * enchantment_glint_override, lore and max_stack_size. Nothing here needs a client mod.
 */
public final class RodFactory {
    private RodFactory() {}

    public static ItemStack create(RodType type, Map<String, Object> settings, boolean infinite) {
        ItemStack stack = new ItemStack(type.isTotem() ? Items.TOTEM_OF_UNDYING : Items.FISHING_ROD);

        CompoundTag tag = new CompoundTag();
        tag.putString("type", type.id());
        tag.putString("rodId", UUID.randomUUID().toString());
        tag.putBoolean("infinite", infinite);
        for (Map.Entry<String, Object> e : settings.entrySet()) {
            Object v = e.getValue();
            if (v instanceof Integer i) {
                tag.putInt(e.getKey(), i);
            } else if (v instanceof Double d) {
                tag.putDouble(e.getKey(), d);
            } else if (v instanceof Boolean b) {
                tag.putBoolean(e.getKey(), b);
            } else if (v != null) {
                tag.putString(e.getKey(), v.toString());
            }
        }
        CompoundTag root = new CompoundTag();
        root.put(RodData.ROOT_KEY, tag);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));

        Style nameStyle = Style.EMPTY.withColor(type.color()).withItalic(false).withBold(true);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Orbital " + type.displayName()).withStyle(nameStyle));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.TRUE);
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        stack.set(DataComponents.LORE, new ItemLore(lore(type, settings, infinite)));
        return stack;
    }

    private static Component line(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(Style.EMPTY.withColor(color).withItalic(false));
    }

    private static List<Component> lore(RodType type, Map<String, Object> settings, boolean infinite) {
        List<Component> lines = new ArrayList<>();
        lines.add(line(description(type), ChatFormatting.GRAY));
        for (Map.Entry<String, Object> e : settings.entrySet()) {
            lines.add(line(pretty(e.getKey()) + ": " + format(e.getValue()), ChatFormatting.DARK_AQUA));
        }
        lines.add(line(infinite ? "Infinite use" : "Single use", infinite ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
        if (type.kind() == RodType.Kind.STRIKE || type.kind() == RodType.Kind.HOOK) {
            lines.add(line("Cast it, then reel in to fire.", ChatFormatting.DARK_GRAY));
        }
        if (type == RodType.BOSS) {
            String boss = String.valueOf(settings.get("boss"));
            if (boss.equals("wither") || boss.equals("warden")) {
                lines.add(line("WARNING: this boss has no owner and can attack you!", ChatFormatting.RED));
            }
        }
        if (type == RodType.WITHER) {
            lines.add(line("Keeps firing until you right-click again.", ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    private static String description(RodType type) {
        return switch (type) {
            case STAB -> "A column of TNT from the sky to bedrock.";
            case NUKE -> "Rings of TNT raining on the target.";
            case CHAOS -> "A solid cube of TNT dropped from above.";
            case WITHER -> "Repeating waves of charged wither skulls.";
            case WITHERNUKE -> "Rings of charged wither skulls.";
            case WITHERSTAB -> "A grid of wither skulls from build height.";
            case RAILGUN -> "A cluster of flaming piercing arrows.";
            case RAILGUNWIDE -> "A wide line of flaming piercing arrows.";
            case RAILGUNAERIAL -> "A grid of flaming piercing arrows from above.";
            case WOLF -> "Summons tamed, armored attack wolves.";
            case BOSS -> "Summons a boss at the target.";
            case GOLEM -> "Summons player-made iron golems.";
            case STASIS -> "Right-click to teleport to a saved destination.";
            case STASISTOTEM -> "On saving you from death, teleports you after 0.5 s.";
            case MAFIA -> "Hook a player to send them into the void.";
            case THORNS -> "Hook a mob to damage it over time.";
            case REDSTONE -> "Reel in at a button, lever, door or plate to use it.";
        };
    }

    private static String pretty(String key) {
        if (key.isEmpty()) {
            return key;
        }
        return key.substring(0, 1).toUpperCase(Locale.ROOT) + key.substring(1);
    }

    private static String format(Object v) {
        if (v instanceof Double d) {
            return String.format(Locale.ROOT, "%.2f", d);
        }
        return String.valueOf(v);
    }
}
