package com.unstableorbitals.mixin;

import com.unstableorbitals.utility.StasisTotem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Detects that vanilla's totem protection consumed a stasis totem. We remember (HEAD) which totem vanilla is
 * about to take, and when the method returns true (RETURN) we schedule the teleport.
 *
 * <p>Target: private boolean LivingEntity#checkTotemDeathProtection(DamageSource). require = 0 so that a rename
 * only disables stasis totems instead of preventing the server from starting.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Unique
    private StasisTotem.Destination unstable_orbitals$pendingStasis;

    @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"), require = 0)
    private void unstable_orbitals$rememberTotem(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        this.unstable_orbitals$pendingStasis = (self instanceof ServerPlayer) ? StasisTotem.peek(self) : null;
    }

    @Inject(method = "checkTotemDeathProtection", at = @At("RETURN"), require = 0)
    private void unstable_orbitals$afterTotem(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        StasisTotem.Destination destination = this.unstable_orbitals$pendingStasis;
        this.unstable_orbitals$pendingStasis = null;
        LivingEntity self = (LivingEntity) (Object) this;
        if (destination != null && cir.getReturnValueZ() && self instanceof ServerPlayer player) {
            StasisTotem.schedule(player, destination);
        }
    }
}
