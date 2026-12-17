package com.otherworld.bugfixes.compat;

import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import net.minecraft.world.entity.Entity;

/**
 * Iron's Spellbooks summons (summoned zombies, vexes, polar bears, ...). Their owner is only known
 * as a loaded entity; Iron's unsummons them when the owner leaves anyway. Only call when
 * irons_spellbooks is loaded.
 */
public final class IronsCompat {

    public static Entity summonerOf(Entity e) {
        return e instanceof IMagicSummon summon ? summon.getSummoner() : null;
    }

    private IronsCompat() {
    }
}
