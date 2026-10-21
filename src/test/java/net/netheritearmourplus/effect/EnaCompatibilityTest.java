package net.netheritearmourplus.effect;

import com.mojang.serialization.Codec;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffectInstance;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Run against the actual ENA jar with -PenaCompatJar=/path/to/enhancednetheritearmour.jar. */
class EnaCompatibilityTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    @SuppressWarnings("unchecked")
    void ownershipStaysSeparateInBothCodecOrders() throws ReflectiveOperationException {
        Class<?> enaCodec;
        try {
            enaCodec = Class.forName("net.ena.effect.ManagedEffectCodec");
        } catch (ClassNotFoundException unavailable) {
            assumeTrue(false, "Supply -PenaCompatJar to test against ENA");
            return;
        }
        Class<?> enaEffect = Class.forName("net.ena.effect.ManagedFireResistance");
        var wrap = enaCodec.getMethod("wrap", Codec.class);
        for (boolean napOuter : new boolean[]{false, true}) {
            Codec<MobEffectInstance> codec = napOuter
                    ? ManagedEffectCodec.wrap((Codec<MobEffectInstance>) wrap.invoke(null, MobEffectInstance.CODEC))
                    : (Codec<MobEffectInstance>) wrap.invoke(null, ManagedEffectCodec.wrap(MobEffectInstance.CODEC));
            var ops = ManagedNapEffectTest.jsonOps();
            MobEffectInstance nap = new ManagedNapEffect(NapEffectType.FIRE_RESISTANCE, 173);
            MobEffectInstance ena = (MobEffectInstance) enaEffect.getConstructor(int.class).newInstance(173);
            MobEffectInstance restoredNap = codec.parse(ops, codec.encodeStart(ops, nap).getOrThrow()).getOrThrow();
            MobEffectInstance restoredEna = codec.parse(ops, codec.encodeStart(ops, ena).getOrThrow()).getOrThrow();
            assertTrue(ManagedNapEffect.isOwned(restoredNap));
            assertFalse((boolean) enaEffect.getMethod("isOwned", MobEffectInstance.class).invoke(null, restoredNap));
            assertFalse(ManagedNapEffect.isOwned(restoredEna));
            assertTrue((boolean) enaEffect.getMethod("isOwned", MobEffectInstance.class).invoke(null, restoredEna));
            assertEquals(173, restoredNap.getDuration());
            assertEquals(173, restoredEna.getDuration());

            nap.update(ena);
            assertFalse(ManagedNapEffect.isOwned(nap));
            ena.update(new ManagedNapEffect(NapEffectType.FIRE_RESISTANCE, 340));
            assertFalse((boolean) enaEffect.getMethod("isOwned", MobEffectInstance.class).invoke(null, ena));
        }
    }
}
