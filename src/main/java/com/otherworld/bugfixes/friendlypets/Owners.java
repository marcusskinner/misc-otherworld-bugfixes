package com.otherworld.bugfixes.friendlypets;

import com.otherworld.bugfixes.compat.FamiliarsCompat;
import com.otherworld.bugfixes.compat.IronsCompat;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

/**
 * Works out which player, if any, an entity belongs to.
 *
 * <p>Ownership is followed through a short chain, so a familiar's fireball belongs to the
 * familiar's owner, and a summon's arrow to the summoner. Supported:
 * <ul>
 *   <li>Familiars (Alshanex Familiars / FamiliarsLib): owner UUID stored on the familiar.
 *   <li>Anything tamed the vanilla way ({@link OwnableEntity}): wolves, cats, horses, parrots and
 *       most modded pets (Alex's Mobs, Ice and Fire dragons, ...). Works while the owner is offline.
 *   <li>Iron's Spellbooks summons ({@code IMagicSummon}).
 *   <li>Things that remember who made them ({@link TraceableEntity}): projectiles, vexes, fangs.
 * </ul>
 * MineColonies citizens are not covered yet.
 */
public final class Owners {
    private static final int MAX_CHAIN = 5;
    private static final boolean FAMILIARS = ModList.get().isLoaded("familiarslib");
    private static final boolean IRONS = ModList.get().isLoaded("irons_spellbooks");

    /**
     * The UUID of the player {@code entity} belongs to, or null when it belongs to no player.
     * A player is never anyone's pet, so this returns null for a player.
     */
    public static UUID ownerOf(Entity entity) {
        Entity e = entity;
        for (int depth = 0; depth < MAX_CHAIN && e != null; depth++) {
            if (e instanceof Player player) {
                return depth == 0 ? null : player.m_20148_();
            }
            UUID direct = directOwner(e);
            if (direct != null) {
                return direct;
            }
            Entity next = ownerEntity(e);
            if (next == e) {
                return null;
            }
            e = next;
        }
        return null;
    }

    /** Owners stored as a UUID, which work while the owner is offline. */
    private static UUID directOwner(Entity e) {
        if (FAMILIARS) {
            UUID familiarOwner = FamiliarsCompat.ownerOf(e);
            if (familiarOwner != null) {
                return familiarOwner;
            }
        }
        if (e instanceof OwnableEntity ownable) {
            return ownable.m_21805_(); // getOwnerUUID
        }
        return null;
    }

    /** Owners only known as a loaded entity (which may itself be owned). */
    private static Entity ownerEntity(Entity e) {
        if (IRONS) {
            Entity summoner = IronsCompat.summonerOf(e);
            if (summoner != null) {
                return summoner;
            }
        }
        if (e instanceof TraceableEntity traceable) {
            return traceable.m_19749_(); // getOwner
        }
        return null;
    }

    private Owners() {
    }
}
