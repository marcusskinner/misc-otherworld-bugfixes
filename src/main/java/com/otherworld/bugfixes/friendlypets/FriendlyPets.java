package com.otherworld.bugfixes.friendlypets;

import com.otherworld.bugfixes.BugfixesConfig;
import com.otherworld.bugfixes.OtherworldBugfixes;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Pets, summons and familiars never attack their owner's FTB Teams teammates, and teammates can't
 * hurt each other's pets.
 *
 * <p>Why: Familiars (and most pets) retaliate against whoever hurts them and call nearby
 * familiars to help, so a friend's stray hit or spell splash turned the familiar on them.
 *
 * <p>Four hooks, all server-side:
 * <ol>
 *   <li>Target changes (Forge's LivingChangeTargetEvent, which covers goal- and brain-based AI):
 *       a pet picking a teammate is refused.
 *   <li>Once a second, a pet whose target is a teammate drops it (AI that bypasses the event).
 *   <li>Damage to a player from a teammate's pet, or its spells and projectiles, is cancelled.
 *   <li>Hits from a player on a teammate's pet are cancelled: melee before the swing lands, and
 *       any other damage when it is dealt. Familiars get an earlier hook (FamiliarHurtMixin) so a
 *       blocked hit doesn't make a sitting familiar stand up.
 * </ol>
 */
public final class FriendlyPets {

    // ---- decisions (also used by the mixin and the command) ----

    /** True when {@code pet} belongs to a player and must leave {@code player} alone. */
    public static boolean petSpares(Entity pet, Player player) {
        if (!active() || pet == null || pet instanceof Player || pet.m_9236_().m_5776_() || ignored(pet)) {
            return false;
        }
        UUID owner = Owners.ownerOf(pet);
        return owner != null && Teams.friendly(owner, player.m_20148_());
    }

    /**
     * True when {@code attacker} hurting {@code pet} must be cancelled: the pet belongs to one of
     * the attacker's teammates. The owner's own hits are left to the pet's mod.
     */
    public static boolean protectsPetFrom(LivingEntity pet, Player attacker) {
        if (!active() || !BugfixesConfig.PROTECT_PETS_FROM_TEAMMATES.get()
                || pet instanceof Player || pet.m_9236_().m_5776_() || ignored(pet)) {
            return false;
        }
        UUID owner = Owners.ownerOf(pet);
        UUID attackerId = attacker.m_20148_();
        return owner != null && !owner.equals(attackerId) && Teams.friendly(owner, attackerId);
    }

    /** {@link #protectsPetFrom} for a damage source; false unless a player is behind it. */
    public static boolean protectsPetFrom(LivingEntity pet, DamageSource source) {
        return source.m_7639_() instanceof Player attacker && protectsPetFrom(pet, attacker); // getEntity
    }

    // ---- hooks ----

    /** Hook 1. LOWEST so the target other mods settled on is the one checked. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getNewTarget() instanceof Player player) || !active() || !BugfixesConfig.BLOCK_TARGETING.get()) {
            return;
        }
        LivingEntity pet = event.getEntity();
        if (!petSpares(pet, player)) {
            return;
        }
        if (pet instanceof Mob mob && mob.m_5448_() instanceof Player current && petSpares(pet, current)) {
            event.setNewTarget(null); // its current target is a teammate too: clear it
        } else {
            event.setCanceled(true); // keep whatever it was fighting before
        }
        logBlocked("target", pet, player);
    }

    /** Hook 2. */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Mob mob)) {
            return;
        }
        // Each mob checks once a second, spread across ticks.
        if ((mob.f_19797_ + mob.m_19879_()) % 20 != 0 || !(mob.m_5448_() instanceof Player player)) {
            return;
        }
        if (active() && BugfixesConfig.BLOCK_TARGETING.get() && BugfixesConfig.PERIODIC_TARGET_CHECK.get()
                && petSpares(mob, player)) {
            mob.m_6710_(null); // setTarget
            logBlocked("existing target", mob, player);
        }
    }

    /** Hooks 3 and 4 (damage). HIGH so nothing else reacts to a hit that won't happen. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingAttack(LivingAttackEvent event) {
        if (!active()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim instanceof Player player) {
            if (!BugfixesConfig.BLOCK_DAMAGE_TO_TEAMMATES.get()) {
                return;
            }
            Entity attacker = source.m_7639_(); // getEntity
            if (attacker == null) {
                attacker = source.m_7640_(); // getDirectEntity
            }
            // A player behind the damage is PvP, which this fix leaves alone.
            if (attacker != null && !(attacker instanceof Player) && petSpares(attacker, player)) {
                event.setCanceled(true);
                logBlocked("damage", attacker, player);
            }
        } else if (protectsPetFrom(victim, source)) {
            event.setCanceled(true);
            logBlocked("hit on pet", victim, (Player) source.m_7639_());
        }
    }

    /** Hook 4 (melee), before the swing lands, so the pet doesn't even notice it. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttackEntity(AttackEntityEvent event) {
        if (event.getTarget() instanceof LivingEntity pet && protectsPetFrom(pet, event.getEntity())) {
            event.setCanceled(true);
            logBlocked("melee on pet", pet, event.getEntity());
        }
    }

    // ---- helpers ----

    private static boolean active() {
        return BugfixesConfig.SPEC.isLoaded() && BugfixesConfig.FRIENDLY_PETS.get();
    }

    private static List<? extends String> ignoredSource;
    private static Set<String> ignoredIds = Set.of();
    private static Set<String> ignoredMods = Set.of();

    static boolean ignored(Entity e) {
        List<? extends String> list = BugfixesConfig.IGNORED_ENTITIES.get();
        if (list.isEmpty()) {
            return false;
        }
        if (list != ignoredSource) {
            Set<String> ids = new HashSet<>();
            Set<String> mods = new HashSet<>();
            for (String s : list) {
                if (s.endsWith(":*")) {
                    mods.add(s.substring(0, s.length() - 2));
                } else {
                    ids.add(s);
                }
            }
            ignoredIds = ids;
            ignoredMods = mods;
            ignoredSource = list;
        }
        ResourceLocation id = EntityType.m_20613_(e.m_6095_()); // getKey(getType())
        return id != null && (ignoredIds.contains(id.toString()) || ignoredMods.contains(id.m_135827_()));
    }

    private static void logBlocked(String what, Entity pet, Player player) {
        if (BugfixesConfig.LOG_BLOCKED.get()) {
            OtherworldBugfixes.LOG.info("[Otherworld Bugfixes] Friendly pets: blocked {} between {} and {}",
                    what, EntityType.m_20613_(pet.m_6095_()), player.m_36316_().getName());
        }
    }

    private FriendlyPets() {
    }
}
