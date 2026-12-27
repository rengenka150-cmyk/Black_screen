package com.example.client.mixin;

import com.example.client.ExampleModClient;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FogRenderer.class, priority = 900)
public class FogMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void blackScreenFog(CallbackInfoReturnable<FogData> cir) {
        if (!ExampleModClient.isDark()) return;
        FogData fog = cir.getReturnValue();
        fog.color.set(0f, 0f, 0f, 1f);
        fog.environmentalStart = 1f;
        fog.environmentalEnd = 3f;
        fog.renderDistanceStart = 1f;
        fog.renderDistanceEnd = 3f;
        fog.skyEnd = 3f;
        fog.cloudEnd = 3f;
    }
}
