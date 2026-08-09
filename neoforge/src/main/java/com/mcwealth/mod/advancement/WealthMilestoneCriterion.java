package com.mcwealth.mod.advancement;

// ============================================================================
// HIGHEST-UNCERTAINTY FILE IN THE NEOFORGE MODULE.
//
// The advancement-criterion API (SimpleCriterionTrigger, its registry, and the
// exact shape of the "instance"/"conditions" record) is one of the more
// version-and-mapping-sensitive corners of Minecraft's API, and I have not
// been able to compile this against a real NeoForge environment. If the build
// fails here, this is the first file to check -- nothing else in the module
// (economy, storage, commands, config) depends on this compiling correctly;
// worst case, comment out the two calls to WEALTH_MILESTONE.trigger(...) in
// MinecraftWealthModNeoForge and ModCommands, and everything else still works,
// just without the advancement-granting side effect.
//
// What I'm least sure of, specifically:
//   - Whether the registry key is net.minecraft.core.registries.Registries.TRIGGER_TYPES
//   - The exact name/shape of SimpleCriterionTrigger.SimpleInstance
//   - Whether ContextAwarePredicate is still called that in 1.21.1
// ============================================================================

import com.mcwealth.mod.MinecraftWealthModNeoForge;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;

public final class WealthMilestoneCriterion extends SimpleCriterionTrigger<WealthMilestoneCriterion.Conditions> {

    public static final DeferredRegister<net.minecraft.advancements.critereon.SimpleCriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPES, MinecraftWealthModNeoForge.MOD_ID);

    public static final DeferredHolder<net.minecraft.advancements.critereon.SimpleCriterionTrigger<?>, WealthMilestoneCriterion> WEALTH_MILESTONE =
            TRIGGERS.register("wealth_milestone", WealthMilestoneCriterion::new);

    @Override
    public Codec<Conditions> codec() {
        return Conditions.CODEC;
    }

    public void trigger(ServerPlayer player, double totalWealth) {
        trigger(player, conditions -> conditions.test(totalWealth));
    }

    public record Conditions(Optional<ContextAwarePredicate> player, double amount) implements SimpleInstance {

        public static final Codec<Conditions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ContextAwarePredicate.CODEC.optionalFieldOf("player").forGetter(Conditions::player),
                Codec.DOUBLE.fieldOf("amount").forGetter(Conditions::amount)
        ).apply(instance, Conditions::new));

        public boolean test(double actualAmount) {
            return actualAmount >= amount;
        }
    }
}