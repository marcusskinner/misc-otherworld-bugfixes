package com.otherworld.bugfixes.compat;

import java.util.UUID;
import net.alshanex.familiarslib.entity.AbstractSpellCastingPet;
import net.minecraft.world.entity.Entity;

/**
 * FamiliarsLib (Alshanex Familiars). Familiars implement no standard ownership interface; they
 * keep their owner's UUID in their own synced data. Only call when familiarslib is loaded.
 */
public final class FamiliarsCompat {

    public static UUID ownerOf(Entity e) {
        return e instanceof AbstractSpellCastingPet familiar ? familiar.getOwnerUUID() : null;
    }

    private FamiliarsCompat() {
    }
}
