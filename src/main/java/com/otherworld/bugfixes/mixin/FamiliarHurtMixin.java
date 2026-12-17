package com.otherworld.bugfixes.mixin;

import com.otherworld.bugfixes.friendlypets.FriendlyPets;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Familiars stand up (stop sitting) at the start of hurt(), before Forge's LivingAttackEvent
 * fires, so cancelling that event still left a teammate's blocked hit standing the familiar up.
 * This refuses the hit before the familiar's own code runs. Applied only when FamiliarsLib is
 * installed (see MixinPlugin).
 */
@Pseudo
@Mixin(targets = "net.alshanex.familiarslib.entity.AbstractSpellCastingPet", remap = false)
public abstract class FamiliarHurtMixin {

    @Inject(method = "m_6469_", at = @At("HEAD"), cancellable = true, require = 0) // hurt(DamageSource, float)
    private void blockTeammateHit(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (FriendlyPets.protectsPetFrom((LivingEntity) (Object) this, source)) {
            cir.setReturnValue(false);
        }
    }
}
