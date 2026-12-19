package com.mcwealth.mod.command;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public final class RateLimiter {

    private final Map<String, Long> lastUse = new ConcurrentHashMap<>();

    public boolean tryAcquire(UUID playerId, String key, long cooldownMillis) {
        String mapKey = playerId + ":" + key;
        long now = System.currentTimeMillis();
        AtomicBoolean acquired = new AtomicBoolean(false);
        lastUse.compute(mapKey, (k, previous) -> {
            if (previous != null && now - previous < cooldownMillis) {
                return previous;
            }
            acquired.set(true);
            return now;
        });
        return acquired.get();
    }

    public long remainingMillis(UUID playerId, String key, long cooldownMillis) {
        String mapKey = playerId + ":" + key;
        Long previous = lastUse.get(mapKey);
        if (previous == null) {
            return 0;
        }
        long elapsed = System.currentTimeMillis() - previous;
        return Math.max(0, cooldownMillis - elapsed);
    }

    public void forget(UUID playerId) {
        String prefix = playerId + ":";
        lastUse.keySet().removeIf(k -> k.startsWith(prefix));
    }
}
