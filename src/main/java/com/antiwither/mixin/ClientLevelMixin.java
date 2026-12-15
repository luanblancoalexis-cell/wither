package com.antiwither.mixin;

import com.antiwither.client.SkyTint;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void antiwither$sky(Vec3 pos, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        if (SkyTint.tint > 0.001F) cir.setReturnValue(SkyTint.sky(cir.getReturnValue()));
    }

    @Inject(method = "getCloudColor", at = @At("RETURN"), cancellable = true)
    private void antiwither$clouds(float partialTick, CallbackInfoReturnable<Vec3> cir) {
        if (SkyTint.tint > 0.001F) cir.setReturnValue(SkyTint.clouds(cir.getReturnValue()));
    }
}
