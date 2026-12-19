package com.mcwealth.mod.advancement;

// ============================================================================
// САМЫЙ РИСКОВАННЫЙ ФАЙЛ В NEOFORGE-МОДУЛЕ.
// Не проверено: реестр триггеров (Registries.TRIGGER_TYPES?), форма
// SimpleCriterionTrigger.SimpleInstance, имя ContextAwarePredicate в 1.21.1.
// Если не соберётся -- ничего страшного: закомментируй два вызова
// WEALTH_MILESTONE.trigger(...) (в MinecraftWealthModNeoForge и ModCommands),
// остальной мод продолжит работать, просто без выдачи достижений.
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