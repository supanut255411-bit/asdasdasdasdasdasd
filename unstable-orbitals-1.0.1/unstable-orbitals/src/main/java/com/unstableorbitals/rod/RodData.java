package com.unstableorbitals.rod;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.UUID;

/**
 * Typed view of the "unstable_orbitals" compound stored in the vanilla custom_data component:
 * { type, rodId, infinite, ...per-rod settings }.
 */
public final class RodData {
    public static final String ROOT_KEY = "unstable_orbitals";

    private final CompoundTag tag;
    private final RodType type;
    private final UUID rodId;

    private RodData(CompoundTag tag, RodType type, UUID rodId) {
        this.tag = tag;
        this.type = type;
        this.rodId = rodId;
    }

    /** Reads the rod data from a stack. Returns null for any stack that is not one of our rods. */
    public static RodData read(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) {
            return null;
        }
        try {
            CompoundTag root = custom.copyTag();
            CompoundTag tag = root.getCompoundOrEmpty(ROOT_KEY);
            if (tag.isEmpty()) {
                return null;
            }
            RodType type = RodType.byId(tag.getStringOr("type", ""));
            if (type == null) {
                return null;
            }
            UUID id = UUID.fromString(tag.getStringOr("rodId", ""));
            return new RodData(tag, type, id);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public RodType type() {
        return type;
    }

    public UUID rodId() {
        return rodId;
    }

    public boolean infinite() {
        return tag.getBooleanOr("infinite", false);
    }

    public int getInt(String key, int def) {
        return tag.getIntOr(key, def);
    }

    public double getDouble(String key, double def) {
        return tag.getDoubleOr(key, def);
    }

    public boolean getBoolean(String key, boolean def) {
        return tag.getBooleanOr(key, def);
    }

    public String getString(String key, String def) {
        return tag.getStringOr(key, def);
    }

    public boolean has(String key) {
        return tag.contains(key);
    }

    /** Compact "key=value, ..." dump of the settings for the strike log. */
    public String settingsSummary() {
        StringBuilder sb = new StringBuilder();
        for (String key : tag.keySet()) {
            if (key.equals("type") || key.equals("rodId")) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(key).append('=').append(tag.get(key));
        }
        return sb.toString();
    }
}
