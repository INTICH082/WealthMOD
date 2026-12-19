package com.mcwealth.mod.storage;

public record HistoryPoint(long timestampMillis, double total, double inventory, double enderChest,
                           double equipment, double hand, double bank, int rank) {

    public HistoryPoint(long timestampMillis, double total, double inventory, double enderChest,
                        double equipment, double hand, int rank) {
        this(timestampMillis, total, inventory, enderChest, equipment, hand, 0.0D, rank);
    }
}
