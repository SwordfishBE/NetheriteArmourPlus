package net.netheritearmourplus.effect;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;

class ManagedNapEffectTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void highestEnabledAndPermittedLevelWinsForEverySharedEffect() {
        var selected = NapEffectType.selectStrongest(EnumSet.allOf(NapEffectType.class), effect -> true);
        assertEquals(8, selected.size());
        assertEquals(NapEffectType.SPEED_2, selected.get(MobEffects.SPEED));
        assertEquals(NapEffectType.HASTE_2, selected.get(MobEffects.HASTE));
        assertEquals(NapEffectType.JUMP_BOOST_2, selected.get(MobEffects.JUMP_BOOST));

        var fallback = NapEffectType.selectStrongest(EnumSet.allOf(NapEffectType.class),
                effect -> effect.amplifier() == 0);
        assertEquals(NapEffectType.SPEED_1, fallback.get(MobEffects.SPEED));
        assertEquals(NapEffectType.HASTE_1, fallback.get(MobEffects.HASTE));
        assertEquals(NapEffectType.JUMP_BOOST_1, fallback.get(MobEffects.JUMP_BOOST));
        assertTrue(NapEffectType.selectStrongest(EnumSet.allOf(NapEffectType.class), effect -> false).isEmpty());
    }

    @Test
    void identicalExternalEffectsAreNeverClaimed() {
        assertFalse(ManagedNapEffect.isOwned(null));
        assertFalse(ManagedNapEffect.isOwned(new MobEffectInstance(
                MobEffects.FIRE_RESISTANCE, 340, 0, false, false, false)));
        assertFalse(ManagedNapEffect.isOwned(new MobEffectInstance(
                new ManagedNapEffect(NapEffectType.FIRE_RESISTANCE, 340))));
    }

    @Test
    void anyExternalMergeRelinquishesOwnershipEvenWhenVanillaIgnoresIt() {
        for (int duration : new int[]{100, 340, 1200, -1}) {
            for (boolean visible : new boolean[]{false, true}) {
                ManagedNapEffect effect = new ManagedNapEffect(NapEffectType.FIRE_RESISTANCE, 340);
                effect.update(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, duration, 0, false, visible, visible));
                assertFalse(ManagedNapEffect.isOwned(effect));
                assertFalse(ManagedNapEffect.isOwned(roundTrip(effect)));
            }
        }
    }

    @Test
    void everyManagedEffectSurvivesSaveAndLoadWithoutExtendingDuration() {
        for (NapEffectType type : NapEffectType.values()) {
            MobEffectInstance restored = roundTrip(new ManagedNapEffect(type, 173));
            assertTrue(ManagedNapEffect.isOwned(restored));
            assertTrue(restored.is(type.effectHolder()));
            assertEquals(type.amplifier(), restored.getAmplifier());
            assertEquals(173, restored.getDuration());
            assertFalse(restored.isVisible());
            assertFalse(restored.showIcon());
        }
    }

    @Test
    void legacyEffectsRemainExternalAfterSavingAndLoading() {
        for (NapEffectType type : NapEffectType.values()) {
            MobEffectInstance effect = new MobEffectInstance(type.effectHolder(), 340,
                    type.amplifier(), false, false, false);
            assertFalse(ManagedNapEffect.isOwned(roundTrip(effect)));
        }
    }

    @Test
    void invalidOwnershipMarkersDoNotClaimForeignEffects() {
        var ops = jsonOps();
        var codec = ManagedEffectCodec.wrap(MobEffectInstance.CODEC);
        var encoded = codec.encodeStart(ops, new MobEffectInstance(MobEffects.SPEED, 340)).getOrThrow().getAsJsonObject();
        for (String marker : new String[]{"fire_resistance", "speed_2", "unknown"}) {
            encoded.addProperty("netheritearmourplus:effect", marker);
            assertFalse(ManagedNapEffect.isOwned(codec.parse(ops, encoded).getOrThrow()));
        }
    }

    @Test
    void ownershipSurvivesRealNbtStorage() {
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE,
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        Codec<MobEffectInstance> codec = ManagedEffectCodec.wrap(MobEffectInstance.CODEC);
        Tag encoded = codec.encodeStart(ops, new ManagedNapEffect(NapEffectType.NIGHT_VISION, 91)).getOrThrow();
        MobEffectInstance restored = codec.parse(ops, encoded).getOrThrow();
        assertTrue(ManagedNapEffect.isOwned(restored));
        assertEquals(91, restored.getDuration());
    }

    static RegistryOps<JsonElement> jsonOps() {
        return RegistryOps.create(JsonOps.INSTANCE,
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
    }

    private MobEffectInstance roundTrip(MobEffectInstance effect) {
        Codec<MobEffectInstance> codec = ManagedEffectCodec.wrap(MobEffectInstance.CODEC);
        var ops = jsonOps();
        return codec.parse(ops, codec.encodeStart(ops, effect).getOrThrow()).getOrThrow();
    }
}
