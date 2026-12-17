# Otherworld Bugfixes

A Forge 1.20.1 mod with fixes for bugs specific to the Otherworld modpack. It runs on the server
only, so players don't need to install it. Search the server log for `[Otherworld Bugfixes]`.

## Fixes

### Friendly pets (0.1.0)

Pets, summons and familiars never attack their owner's FTB Teams teammates, and teammates can't
hurt each other's pets.

The problem: a familiar (Alshanex Familiars) turns on anyone who hurts it, and calls every
familiar within 20 blocks to join in. A friend's stray hit or spell splash made the familiar
attack the friend. Any damage also made a sitting familiar stand up.

What counts as a teammate, per the pet owner's FTB team:
- the owner themself;
- members of the owner's FTB **party** (`/ftbteams party create`, then invite);
- players the owner's team lists as **allies**, if `alliesAreFriendly = true` (the default).

Players who aren't in a party together are not protected: a familiar still fights back against
strangers, as the Familiars mod intends.

What it covers:
| Pet | How its owner is found |
| --- | --- |
| Familiars (Alshanex Familiars / FamiliarsLib) | owner UUID on the familiar |
| Vanilla-style tamed pets: wolves, cats, horses, parrots, most modded pets (Alex's Mobs, Ice and Fire dragons, ...) | `OwnableEntity` |
| Iron's Spellbooks summons | `IMagicSummon` |
| Projectiles, vexes, fangs and spells fired by any of the above | `TraceableEntity`, followed up the chain |

MineColonies citizens and guards are not covered yet.

How (all server-side):
1. **Targeting:** Forge's `LivingChangeTargetEvent` (covers goal- and brain-based AI). A pet
   choosing a teammate is refused. This also stops "help my ally" calls between familiars.
2. **Periodic check:** once a second, a pet whose target is a teammate drops it. This catches
   AI that sets targets without telling Forge.
3. **Damage to players:** damage from a teammate's pet, or its spells and projectiles, is cancelled.
4. **Damage to pets:** a teammate's hits on a pet are cancelled: melee before the swing lands,
   and anything else when the damage is dealt. Familiars get an earlier patch
   (`FamiliarHurtMixin`), so a blocked hit doesn't stand a sitting familiar up.

Config: `world/serverconfig/otherworld_bugfixes-server.toml`, section `[friendlyPets]`. Each hook
can be switched off, entity ids can be excluded (`ignoredEntities`, e.g. `"somemod:*"`), and
`logBlocked = true` logs every blocked target and hit.

Admin command (op): `/otherworldfixes pet <entity>` shows who owns a mob, their FTB team, and
whether it would spare you. Example: `/otherworldfixes pet @e[type=!player,sort=nearest,limit=1]`.

## Building

No Gradle. `build.ps1` compiles against an installed Forge server's libraries and mods
(the test server, `F:\minecraft_otherworld_test`, by default; it only reads from it):

```powershell
.\build.ps1
```

Output: `build\otherworld_bugfixes-<VERSION>.jar`. The version is in `VERSION`.

Source uses SRG names (`m_5448_` and so on) for Minecraft methods, with the readable name in a
comment, because it compiles against the SRG-mapped Minecraft jar.

### Self-test

```powershell
.\build.ps1 -SelfTest
```

builds `otherworld_bugfixes-<VERSION>-selftest.jar`, which adds `/otherworldfixes selftest`. It
spawns a wolf, a familiar and an arrow at the command's position, owned by a made-up player,
checks every hook against a made-up teammate and stranger, then removes them. **Test servers
only; never ship the selftest jar.**
