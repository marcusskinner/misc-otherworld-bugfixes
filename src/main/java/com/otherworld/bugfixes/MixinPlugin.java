package com.otherworld.bugfixes;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.fml.loading.LoadingModList;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Applies each mixin only when the mod it patches is installed, and logs whether each patch
 * landed. Patches use require = 0, so a target mod update that moves the code disables the patch
 * instead of crashing the server; the WARN line says which feature that turned off.
 */
public final class MixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOG = LogManager.getLogger("Otherworld Bugfixes");

    public static final String FAMILIAR_CLASS = "net.alshanex.familiarslib.entity.AbstractSpellCastingPet";

    /** Mixin simple name -> [mod id it needs, handler method, what stops working without it]. */
    private static final Map<String, String[]> MIXINS = Map.of(
            "FamiliarHurtMixin", new String[] {"familiarslib", "blockTeammateHit",
                    "familiars staying seated when a teammate's hit is blocked"});

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String[] info = MIXINS.get(mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1));
        return info == null || LoadingModList.get().getModFileById(info[0]) != null;
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        try {
            String simple = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
            String[] info = MIXINS.get(simple);
            if (info == null) {
                return;
            }
            String owner = targetClassName.replace('.', '/');
            boolean called = false;
            for (MethodNode m : targetClass.methods) {
                if (m.instructions == null || m.name.contains("$")) {
                    continue; // skip the handlers mixin merged in
                }
                for (AbstractInsnNode insn : m.instructions) {
                    if (insn instanceof MethodInsnNode call && call.owner.equals(owner)
                            && call.name.endsWith("$" + info[1])) {
                        called = true;
                    }
                }
            }
            if (called) {
                LOG.info("[Otherworld Bugfixes] Patch {}.{} applied to {}", simple, info[1], targetClassName);
            } else {
                LOG.warn("[Otherworld Bugfixes] Patch {}.{} did NOT apply to {}: {} is inactive. "
                        + "The patched mod probably changed this code.", simple, info[1], targetClassName, info[2]);
            }
        } catch (RuntimeException e) {
            LOG.warn("[Otherworld Bugfixes] Could not verify patches in {}: {}", targetClassName, e.toString());
        }
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
