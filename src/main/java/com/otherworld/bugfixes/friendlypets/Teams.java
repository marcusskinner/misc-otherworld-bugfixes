package com.otherworld.bugfixes.friendlypets;

import com.otherworld.bugfixes.BugfixesConfig;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.TeamManager;
import dev.ftb.mods.ftbteams.api.TeamRank;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;

/** Who counts as a pet owner's teammate, according to FTB Teams. */
public final class Teams {

    /** Why {@link #relation} decided what it did, for the /otherworldfixes command. */
    public enum Relation {
        SELF(true, "is the owner"),
        TEAMMATE(true, "is in the owner's FTB party"),
        ALLY(true, "is an FTB ally of the owner's team"),
        ALLY_NOT_COUNTED(false, "is an FTB ally of the owner's team, but alliesAreFriendly = false"),
        NOT_FRIENDLY(false, "is not in the owner's party or allies"),
        NO_TEAM_DATA(false, "FTB Teams has no data for the owner (or isn't loaded)");

        public final boolean friendly;
        public final String reason;

        Relation(boolean friendly, String reason) {
            this.friendly = friendly;
            this.reason = reason;
        }
    }

    /** True when a pet owned by {@code owner} must leave {@code player} alone. */
    public static boolean friendly(UUID owner, UUID player) {
        return relation(owner, player).friendly;
    }

    /**
     * Self-test only (the -selftest build): answers for made-up players that FTB Teams doesn't
     * know. Null in normal use, and nothing in the normal build sets it.
     */
    public static volatile BiFunction<UUID, UUID, Relation> testOverride;

    public static Relation relation(UUID owner, UUID player) {
        if (owner.equals(player)) {
            return Relation.SELF;
        }
        BiFunction<UUID, UUID, Relation> override = testOverride;
        if (override != null) {
            Relation r = override.apply(owner, player);
            if (r != null) {
                return r;
            }
        }
        Optional<Team> team = ownerTeam(owner);
        if (team.isEmpty()) {
            return Relation.NO_TEAM_DATA;
        }
        // Rank of the player in the owner's current team: a party (MEMBER and up for its members,
        // ALLY for its allies) or, for owners in no party, their own one-person team (ALLY or NONE).
        TeamRank rank = team.get().getRankForPlayer(player);
        if (rank.isMemberOrBetter()) {
            return Relation.TEAMMATE;
        }
        if (rank.isAllyOrBetter()) {
            return BugfixesConfig.ALLIES_ARE_FRIENDLY.get() ? Relation.ALLY : Relation.ALLY_NOT_COUNTED;
        }
        return Relation.NOT_FRIENDLY;
    }

    /** The owner's current FTB team (their party, or their own player team). */
    public static Optional<Team> ownerTeam(UUID owner) {
        FTBTeamsAPI.API api = FTBTeamsAPI.api();
        if (api == null || !api.isManagerLoaded()) {
            return Optional.empty();
        }
        TeamManager manager = api.getManager();
        return manager.getTeamForPlayerID(owner);
    }

    private Teams() {
    }
}
