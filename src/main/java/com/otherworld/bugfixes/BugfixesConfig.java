package com.otherworld.bugfixes;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

/** Server config: world/serverconfig/otherworld_bugfixes-server.toml. Changes apply without a restart. */
public final class BugfixesConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue FRIENDLY_PETS;
    public static final ForgeConfigSpec.BooleanValue BLOCK_TARGETING;
    public static final ForgeConfigSpec.BooleanValue BLOCK_DAMAGE_TO_TEAMMATES;
    public static final ForgeConfigSpec.BooleanValue PROTECT_PETS_FROM_TEAMMATES;
    public static final ForgeConfigSpec.BooleanValue ALLIES_ARE_FRIENDLY;
    public static final ForgeConfigSpec.BooleanValue PERIODIC_TARGET_CHECK;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> IGNORED_ENTITIES;
    public static final ForgeConfigSpec.BooleanValue LOG_BLOCKED;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("Pets, summons and familiars leave their owner's FTB Teams teammates alone.",
                        "A pet's owner counts as a teammate of themself. Players who are not in an FTB party",
                        "(or listed as allies, see alliesAreFriendly) are not protected.")
                .push("friendlyPets");
        FRIENDLY_PETS = b.comment("Master switch for this fix.")
                .define("enabled", true);
        BLOCK_TARGETING = b.comment("A pet never picks its owner's teammate as an attack target,",
                        "including when that teammate hit it or when another pet calls it for help.")
                .define("blockTargeting", true);
        BLOCK_DAMAGE_TO_TEAMMATES = b.comment("Damage from a pet (melee, spells, projectiles, splash) to its owner or",
                        "the owner's teammates is cancelled.")
                .define("blockDamageToTeammates", true);
        PROTECT_PETS_FROM_TEAMMATES = b.comment("Teammates can't hurt each other's pets (by hand, projectile or spell).",
                        "Owners can still hurt their own pets where the pet's mod allows it.")
                .define("protectPetsFromTeammates", true);
        ALLIES_ARE_FRIENDLY = b.comment("Players the owner's team lists as FTB Teams allies count as teammates.")
                .define("alliesAreFriendly", true);
        PERIODIC_TARGET_CHECK = b.comment("Once a second, a pet whose current target is a teammate drops it.",
                        "Catches mods whose AI sets targets without telling Forge.")
                .define("periodicTargetCheck", true);
        IGNORED_ENTITIES = b.comment("Entity ids this fix leaves alone, e.g. [\"minecraft:wolf\"] or a whole mod: [\"somemod:*\"].")
                .defineListAllowEmpty("ignoredEntities", List.of(), o -> o instanceof String);
        LOG_BLOCKED = b.comment("Log every blocked target and hit (for troubleshooting; noisy).")
                .define("logBlocked", false);
        b.pop();
        SPEC = b.build();
    }

    private BugfixesConfig() {
    }
}
