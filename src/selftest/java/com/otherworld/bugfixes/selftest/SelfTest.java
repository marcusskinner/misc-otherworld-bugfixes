package com.otherworld.bugfixes.selftest;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.otherworld.bugfixes.OtherworldBugfixes;
import com.otherworld.bugfixes.friendlypets.Owners;
import com.otherworld.bugfixes.friendlypets.Teams;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.alshanex.familiarslib.entity.AbstractSpellCastingPet;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * /otherworldfixes selftest: spawns a wolf and a familiar at the command's position, owned by a
 * made-up player, and checks every friendly-pets hook against a made-up teammate and stranger
 * (fake players, never added to the world). Teams for the made-up players come from
 * {@link Teams#testOverride}; the real FTB Teams lookups are checked separately with real players'
 * team data. Everything spawned is removed afterwards. Test servers only.
 */
public final class SelfTest {
    private static final UUID OWNER = UUID.fromString("5e1f7e57-0000-4000-8000-00000000000a");
    private static final UUID TEAMMATE = UUID.fromString("5e1f7e57-0000-4000-8000-00000000000b");
    private static final UUID STRANGER = UUID.fromString("5e1f7e57-0000-4000-8000-00000000000c");

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.m_82127_("otherworldfixes")
                .requires(s -> s.m_6761_(2))
                .then(Commands.m_82127_("selftest").executes(ctx -> run(ctx.getSource()))));
    }

    private static int run(CommandSourceStack source) {
        List<String> out = new ArrayList<>();
        int[] failures = {0};
        List<Entity> spawned = new ArrayList<>();
        Teams.testOverride = (owner, player) -> OWNER.equals(owner)
                ? (TEAMMATE.equals(player) ? Teams.Relation.TEAMMATE : Teams.Relation.NOT_FRIENDLY)
                : null;
        try {
            ServerLevel level = source.m_81372_();
            Vec3 pos = source.m_81371_();
            FakePlayer owner = FakePlayerFactory.get(level, new GameProfile(OWNER, "SelfTestOwner"));
            FakePlayer mate = FakePlayerFactory.get(level, new GameProfile(TEAMMATE, "SelfTestMate"));
            FakePlayer stranger = FakePlayerFactory.get(level, new GameProfile(STRANGER, "SelfTestStranger"));
            DamageSources damage = level.m_269111_();

            // --- real FTB Teams data ---
            List<UUID> known = new ArrayList<>(FTBTeamsAPI.api().getManager().getKnownPlayerTeams().keySet());
            if (known.size() >= 2) {
                UUID a = known.get(0);
                UUID b = known.get(1);
                check(out, failures, "FTB: player's own team found", Teams.ownerTeam(a).isPresent());
                check(out, failures, "FTB: owner is friendly to themself", Teams.relation(a, a) == Teams.Relation.SELF);
                Teams.Relation ab = Teams.relation(a, b);
                out.add("  info: two real players (" + a + ", " + b + "): " + ab + " (" + ab.reason + ")");
                check(out, failures, "FTB: two real players get a real answer", ab != Teams.Relation.NO_TEAM_DATA);
            } else {
                out.add("  skip: fewer than 2 players known to FTB Teams");
            }
            check(out, failures, "FTB: unknown owner has no team data",
                    Teams.relation(UUID.randomUUID(), UUID.randomUUID()) == Teams.Relation.NO_TEAM_DATA);

            // --- wolf (vanilla taming) ---
            TamableAnimal wolf = (TamableAnimal) spawn(level, "minecraft:wolf", pos, spawned);
            wolf.m_7105_(true); // setTame
            wolf.m_21816_(OWNER); // setOwnerUUID
            check(out, failures, "wolf: owner resolved", OWNER.equals(Owners.ownerOf(wolf)));
            wolf.m_6710_(mate);
            check(out, failures, "wolf: won't target teammate", wolf.m_5448_() == null);
            wolf.m_6710_(owner);
            check(out, failures, "wolf: won't target owner", wolf.m_5448_() == null);
            wolf.m_6710_(stranger);
            check(out, failures, "wolf: still targets stranger", wolf.m_5448_() == stranger);
            wolf.m_6710_(null);
            ObfuscationReflectionHelper.setPrivateValue(Mob.class, wolf, mate, "f_21362_"); // target, bypassing events
            for (int i = 0; i < 20 && wolf.m_5448_() != null; i++) {
                wolf.f_19797_++;
                MinecraftForge.EVENT_BUS.post(new LivingEvent.LivingTickEvent(wolf));
            }
            check(out, failures, "wolf: periodic check drops teammate target", wolf.m_5448_() == null);
            check(out, failures, "wolf: bite on teammate cancelled",
                    MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(mate, damage.m_269333_(wolf), 4f)));
            check(out, failures, "wolf: bite on stranger not cancelled",
                    !MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(stranger, damage.m_269333_(wolf), 4f)));
            check(out, failures, "wolf: teammate's punch cancelled",
                    MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(mate, wolf)));
            check(out, failures, "wolf: stranger's punch not cancelled",
                    !MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(stranger, wolf)));
            check(out, failures, "wolf: owner's punch not cancelled",
                    !MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(owner, wolf)));

            // --- familiar ---
            Entity f = spawn(level, "alshanex_familiars:druid_pet", pos, spawned);
            if (f instanceof AbstractSpellCastingPet familiar) {
                familiar.setOwnerUUID(OWNER);
                check(out, failures, "familiar: owner resolved", OWNER.equals(Owners.ownerOf(familiar)));
                familiar.m_6710_(mate);
                check(out, failures, "familiar: won't target teammate", familiar.m_5448_() == null);
                familiar.m_6710_(stranger);
                check(out, failures, "familiar: still targets stranger", familiar.m_5448_() == stranger);
                familiar.m_6710_(null);

                // Spell/projectile splash: an arrow owned by the familiar.
                AbstractArrow arrow = (AbstractArrow) spawn(level, "minecraft:arrow", pos, spawned);
                arrow.m_5602_(familiar); // setOwner
                check(out, failures, "familiar: its projectile resolves to its owner", OWNER.equals(Owners.ownerOf(arrow)));
                check(out, failures, "familiar: projectile on teammate cancelled",
                        MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(mate, damage.m_269418_(arrow, familiar), 4f)));
                check(out, failures, "familiar: projectile on stranger not cancelled",
                        !MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(stranger, damage.m_269418_(arrow, familiar), 4f)));

                // A teammate hitting a sitting familiar: no damage, stays seated, no grudge.
                familiar.setSitting(true);
                float health = familiar.m_21223_();
                boolean hurt = familiar.m_6469_(damage.m_269075_(mate), 4f);
                check(out, failures, "familiar: teammate's hit does nothing", !hurt && familiar.m_21223_() == health);
                check(out, failures, "familiar: stays seated after teammate's hit", familiar.getIsSitting());
                check(out, failures, "familiar: no grudge against teammate", familiar.m_21188_() != mate);
                // A stranger's hit still lands (the mod's normal behaviour for non-teammates).
                boolean hurtByStranger = familiar.m_6469_(damage.m_269075_(stranger), 1f);
                check(out, failures, "familiar: stranger's hit still lands", hurtByStranger && familiar.m_21188_() == stranger);
            } else {
                out.add("  skip: familiar alshanex_familiars:druid_pet could not be created");
                failures[0]++;
            }
        } catch (RuntimeException e) {
            out.add("  ERROR: " + e);
            OtherworldBugfixes.LOG.error("[Otherworld Bugfixes] Self-test crashed", e);
            failures[0]++;
        } finally {
            Teams.testOverride = null;
            spawned.forEach(Entity::m_146870_); // discard
        }
        out.add(failures[0] == 0 ? "SELFTEST PASSED" : "SELFTEST FAILED: " + failures[0] + " failure(s)");
        String text = String.join("\n", out);
        OtherworldBugfixes.LOG.info("[Otherworld Bugfixes] Self-test results:\n{}", text);
        source.m_288197_(() -> Component.m_237113_(text), false);
        return failures[0] == 0 ? 1 : 0;
    }

    private static Entity spawn(ServerLevel level, String id, Vec3 pos, List<Entity> spawned) {
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(id));
        Entity e = type == null ? null : type.m_20615_(level); // create
        if (e == null) {
            return null;
        }
        e.m_6027_(pos.f_82479_, pos.f_82480_, pos.f_82481_); // moveTo
        level.m_7967_(e); // addFreshEntity
        spawned.add(e);
        return e;
    }

    private static void check(List<String> out, int[] failures, String name, boolean ok) {
        out.add((ok ? "  ok:   " : "  FAIL: ") + name);
        if (!ok) {
            failures[0]++;
        }
    }

    private SelfTest() {
    }
}
