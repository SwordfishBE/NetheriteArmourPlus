package net.netheritearmourplus.mixin;

import com.mojang.serialization.Codec;
import net.minecraft.world.effect.MobEffectInstance;
import net.netheritearmourplus.effect.ManagedEffectCodec;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MobEffectInstance.class)
public abstract class MobEffectInstanceMixin {
    @Shadow
    @Final
    @Mutable
    public static Codec<MobEffectInstance> CODEC;

    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void nap$persistEffectOwnership(CallbackInfo ci) {
        CODEC = ManagedEffectCodec.wrap(CODEC);
    }
}
