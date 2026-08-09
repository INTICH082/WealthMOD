package com.mcwealth.mod.economy;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class PriceRegistry {

    private final Map<ResourceLocation, Double> prices = new ConcurrentHashMap<>();
    private volatile double defaultPrice = 0.0D;

    public void load(Map<ResourceLocation, Double> newPrices, double defaultPrice) {
        this.prices.clear();
        this.prices.putAll(newPrices);
        this.defaultPrice = defaultPrice;
    }

    public void setPrice(ResourceLocation itemId, double price) {
        prices.put(itemId, price);
    }

    public void setPrice(Item item, double price) {
        setPrice(BuiltInRegistries.ITEM.getKey(item), price);
    }

    public double getPrice(ResourceLocation itemId) {
        return prices.getOrDefault(itemId, defaultPrice);
    }

    public double getPrice(Item item) {
        if (item == Items.AIR) {
            return 0.0D;
        }
        return getPrice(BuiltInRegistries.ITEM.getKey(item));
    }

    public boolean hasExplicitPrice(ResourceLocation itemId) {
        return prices.containsKey(itemId);
    }

    public int size() {
        return prices.size();
    }

    public double getDefaultPrice() {
        return defaultPrice;
    }

    public Map<ResourceLocation, Double> snapshot() {
        return Map.copyOf(prices);
    }
}