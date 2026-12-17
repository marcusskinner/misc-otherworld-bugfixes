package com.otherworld.bugfixes;

import com.otherworld.bugfixes.friendlypets.FriendlyPets;
import com.otherworld.bugfixes.friendlypets.FriendlyPetsCommand;
import com.mojang.brigadier.CommandDispatcher;
import java.lang.reflect.Method;
import net.minecraft.commands.CommandSourceStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Entry point. Each fix lives in its own package and registers its own event handlers here.
 *
 * <p>Search the server log for "[Otherworld Bugfixes]".
 */
@Mod(OtherworldBugfixes.MOD_ID)
public final class OtherworldBugfixes {
    public static final String MOD_ID = "otherworld_bugfixes";
    public static final Logger LOG = LogManager.getLogger("Otherworld Bugfixes");

    /** Only present in the -selftest build (src/selftest/java). */
    private static final String SELF_TEST_CLASS = "com.otherworld.bugfixes.selftest.SelfTest";

    public OtherworldBugfixes() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, BugfixesConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(FriendlyPets.class);
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> registerCommands(e.getDispatcher()));
    }

    @Mod.EventBusSubscriber(modid = MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent
        public static void commonSetup(FMLCommonSetupEvent event) {
            event.enqueueWork(OtherworldBugfixes::reportSetup);
        }

        private ModEvents() {
        }
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        FriendlyPetsCommand.register(dispatcher);
        try {
            Class<?> selfTest = Class.forName(SELF_TEST_CLASS);
            Method register = selfTest.getMethod("register", CommandDispatcher.class);
            register.invoke(null, dispatcher);
            LOG.warn("[Otherworld Bugfixes] SELF-TEST build: /otherworldfixes selftest is enabled. Test servers only.");
        } catch (ClassNotFoundException e) {
            // Normal build.
        } catch (ReflectiveOperationException e) {
            LOG.error("[Otherworld Bugfixes] Could not register the self-test command", e);
        }
    }

    private static void reportSetup() {
        ModList mods = ModList.get();
        LOG.info("[Otherworld Bugfixes] Friendly pets: FTB Teams teams; Iron's Spellbooks summons {}; Familiars {}",
                mods.isLoaded("irons_spellbooks") ? "on" : "off (mod not installed)",
                mods.isLoaded("familiarslib") ? "on" : "off (mod not installed)");
        // Load (without initializing) the familiar class so its patch is applied and reported now.
        if (mods.isLoaded("familiarslib")) {
            try {
                Class.forName(MixinPlugin.FAMILIAR_CLASS, false, OtherworldBugfixes.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                LOG.warn("[Otherworld Bugfixes] Could not load {}: {}", MixinPlugin.FAMILIAR_CLASS, e.toString());
            }
        }
    }
}
