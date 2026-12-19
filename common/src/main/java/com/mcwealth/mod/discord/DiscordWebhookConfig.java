package com.mcwealth.mod.discord;

import java.net.URI;

public record DiscordWebhookConfig(boolean enabled, String webhookUrl, boolean notifyOnNewRichest) {

    public static DiscordWebhookConfig defaults() {
        return new DiscordWebhookConfig(false, "", true);
    }

    public boolean isUsable() {
        if (!enabled || webhookUrl == null || webhookUrl.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(webhookUrl.trim());
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && !uri.getHost().isBlank();
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }
}
