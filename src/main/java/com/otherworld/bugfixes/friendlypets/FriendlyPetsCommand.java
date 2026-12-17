package com.otherworld.bugfixes.friendlypets;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import dev.ftb.mods.ftbteams.api.Team;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/**
 * /otherworldfixes pet &lt;entity&gt; (op): who owns that mob, their FTB team, and whether the pet
 * would spare the player running the command. For checking a report like "my friend's familiar
 * attacked me": stand near it and run /otherworldfixes pet @e[sort=nearest,limit=1,type=!player].
 */
public final class FriendlyPetsCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.m_82127_("otherworldfixes") // literal
                .requires(s -> s.m_6761_(2)) // hasPermission
                .then(Commands.m_82127_("pet")
                        .then(Commands.m_82129_("entity", EntityArgument.m_91449_()) // argument, entity()
                                .executes(ctx -> describe(ctx.getSource(), EntityArgument.m_91452_(ctx, "entity"))))));
    }

    private static int describe(CommandSourceStack source, Entity pet) {
        MinecraftServer server = source.m_81377_(); // getServer
        StringBuilder out = new StringBuilder();
        out.append(EntityType.m_20613_(pet.m_6095_())).append(": ");
        UUID owner = Owners.ownerOf(pet);
        if (owner == null) {
            out.append("no player owner found, so friendly pets doesn't apply to it.");
            send(source, out.toString());
            return 0;
        }
        out.append("owned by ").append(name(server, owner));
        Optional<Team> team = Teams.ownerTeam(owner);
        if (team.isPresent()) {
            Team t = team.get();
            out.append("; FTB team ").append(t.getName().getString())
                    .append(t.isPartyTeam() ? " (party, " + t.getMembers().size() + " members)" : " (own team, not in a party)");
        } else {
            out.append("; no FTB team data");
        }
        ServerPlayer you = source.m_230896_(); // getPlayer
        if (you != null) {
            Teams.Relation r = Teams.relation(owner, you.m_20148_());
            out.append(". You ").append(r.reason).append(": it ")
                    .append(r.friendly ? "will leave you alone." : "can attack you.");
        }
        send(source, out.toString());
        return 1;
    }

    private static String name(MinecraftServer server, UUID id) {
        if (server.m_129927_() == null) { // getProfileCache
            return id.toString();
        }
        Optional<GameProfile> profile = server.m_129927_().m_11002_(id); // get(UUID)
        return profile.map(GameProfile::getName).orElse(id.toString());
    }

    private static void send(CommandSourceStack source, String text) {
        source.m_288197_(() -> Component.m_237113_(text), false); // sendSuccess(literal)
    }

    private FriendlyPetsCommand() {
    }
}
