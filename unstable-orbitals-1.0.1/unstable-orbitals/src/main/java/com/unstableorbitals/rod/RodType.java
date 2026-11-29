package com.unstableorbitals.rod;

import net.minecraft.ChatFormatting;

import java.util.Locale;

/** All 17 rod types. {@link #id()} is the /osc give subcommand and the "type" value stored on the item. */
public enum RodType {
    STAB("stab", "Stab Cannon", ChatFormatting.RED, Kind.STRIKE),
    NUKE("nuke", "Nuke Cannon", ChatFormatting.DARK_RED, Kind.STRIKE),
    CHAOS("chaos", "Chaos Cube", ChatFormatting.GOLD, Kind.STRIKE),
    WITHER("wither", "Wither Cannon", ChatFormatting.DARK_PURPLE, Kind.STRIKE),
    WITHERNUKE("withernuke", "Wither Nuke", ChatFormatting.DARK_PURPLE, Kind.STRIKE),
    WITHERSTAB("witherstab", "Wither Stab", ChatFormatting.DARK_PURPLE, Kind.STRIKE),
    RAILGUN("railgun", "Railgun", ChatFormatting.AQUA, Kind.STRIKE),
    RAILGUNWIDE("railgunwide", "Railgun Wide", ChatFormatting.AQUA, Kind.STRIKE),
    RAILGUNAERIAL("railgunaerial", "Railgun Aerial", ChatFormatting.AQUA, Kind.STRIKE),
    WOLF("wolf", "Wolf Cannon", ChatFormatting.WHITE, Kind.STRIKE),
    BOSS("boss", "Boss Cannon", ChatFormatting.DARK_RED, Kind.STRIKE),
    GOLEM("golem", "Golem Cannon", ChatFormatting.GRAY, Kind.STRIKE),
    STASIS("stasis", "Stasis Rod", ChatFormatting.LIGHT_PURPLE, Kind.STASIS),
    STASISTOTEM("stasistotem", "Stasis Totem", ChatFormatting.LIGHT_PURPLE, Kind.TOTEM),
    MAFIA("mafia", "Mafia Rod", ChatFormatting.DARK_GRAY, Kind.HOOK),
    THORNS("thorns", "Thorns Rod", ChatFormatting.GREEN, Kind.HOOK),
    REDSTONE("redstone", "Redstone Rod", ChatFormatting.RED, Kind.HOOK);

    /** How a rod is used. */
    public enum Kind {
        /** Bobber / raycast picks a position, a strike is called in there. */
        STRIKE,
        /** Bobber / raycast picks an entity or block (mafia, thorns, redstone). */
        HOOK,
        /** Right-click teleports the user (no bobber). */
        STASIS,
        /** A totem of undying, handled by the totem mixin. */
        TOTEM
    }

    private final String id;
    private final String displayName;
    private final ChatFormatting color;
    private final Kind kind;

    RodType(String id, String displayName, ChatFormatting color, Kind kind) {
        this.id = id;
        this.displayName = displayName;
        this.color = color;
        this.kind = kind;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public ChatFormatting color() {
        return color;
    }

    public Kind kind() {
        return kind;
    }

    public boolean isTotem() {
        return kind == Kind.TOTEM;
    }

    public static RodType byId(String id) {
        if (id == null) {
            return null;
        }
        String wanted = id.toLowerCase(Locale.ROOT);
        for (RodType type : values()) {
            if (type.id.equals(wanted)) {
                return type;
            }
        }
        return null;
    }
}
