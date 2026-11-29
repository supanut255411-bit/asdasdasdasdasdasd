package com.unstableorbitals.mixin;

import com.unstableorbitals.rod.BobberTracker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps the bobbers of Unstable Orbitals rods alive. Vanilla discards a bobber when its owner stops holding a
 * fishing rod, moves further than 32 blocks away, dies, or logs out. Only bobbers registered in
 * {@link BobberTracker} are affected; every other fishing hook behaves like vanilla.
 *
 * <p>Both injections use require = 0: if a target is renamed in a future version the mod still loads and
 * only the "persistent bobber" behaviour degrades (the bobber then despawns like a vanilla one).
 */
@Mixin(FishingHook.class)
public abstract class FishingHookMixin {

    /** Vanilla: private boolean shouldStopFishing(Player). Returning false means "keep fishing". */
    @Inject(method = "shouldStopFishing", at = @At("HEAD"), cancellable = true, require = 0)
    private void unstable_orbitals$keepAlive(Player player, CallbackInfoReturnable<Boolean> cir) {
        FishingHook self = (FishingHook) (Object) this;
        if (BobberTracker.isTracked(self.getUUID())) {
            cir.setReturnValue(false);
        }
    }

    /** Vanilla discards a hook whose owner entity cannot be found (owner offline). Freeze ours instead. */
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void unstable_orbitals$freezeWithoutOwner(CallbackInfo ci) {
        FishingHook self = (FishingHook) (Object) this;
        if (BobberTracker.isTracked(self.getUUID()) && self.getPlayerOwner() == null) {
            ci.cancel();
        }
    }
}
