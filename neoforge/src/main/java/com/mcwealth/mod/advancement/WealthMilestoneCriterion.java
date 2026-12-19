package com.mcwealth.mod.advancement;

import com.mcwealth.mod.MinecraftWealthModNeoForge;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;

public final class WealthMilestoneCriterion extends SimpleCriterionTrigger<WealthMilestoneCriterion.Conditions> {

    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, MinecraftWealthModNeoForge.MOD_ID);

    public static final DeferredHolder<CriterionTrigger<?>, WealthMilestoneCriterion> WEALTH_MILESTONE =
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
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Conditions::player),
                Codec.DOUBLE.fieldOf("amount").forGetter(Conditions::amount)
        ).apply(instance, Conditions::new));

        public boolean test(double actualAmount) {
            return actualAmount >= amount;
        }
    }
}
