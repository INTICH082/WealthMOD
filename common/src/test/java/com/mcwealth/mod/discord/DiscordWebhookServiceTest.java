package com.mcwealth.mod.discord;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiscordWebhookServiceTest {

    @Test
    void embedJsonContainsTitleDescriptionAndColor() {
        String json = DiscordWebhookService.buildEmbedJson("Title", "Description", 0xFFD700);

        assertTrue(json.contains("\"title\":\"Title\""));
        assertTrue(json.contains("\"description\":\"Description\""));
        assertTrue(json.contains("\"color\":16766720"));
        assertTrue(json.contains("\"embeds\""));
        assertTrue(json.contains("\"allowed_mentions\""));
    }

    @Test
    void escapeMarkdownSanitizesSpecialCharacters() {
        String escaped = DiscordWebhookService.escapeMarkdown("@everyone *boss* _x_ `code`");
        assertFalse(escaped.contains("*boss*"));
        assertTrue(escaped.contains("\\*boss\\*"));
        assertTrue(escaped.contains("@\u200Beveryone"));
    }

    @Test
    void configIsNotUsableWhenDisabledOrMissingOrInvalidUrl() {
        assertFalse(new DiscordWebhookConfig(false, "https://discord.com/api/webhooks/x", true).isUsable());
        assertFalse(new DiscordWebhookConfig(true, "", true).isUsable());
        assertFalse(new DiscordWebhookConfig(true, "   ", true).isUsable());
        assertFalse(new DiscordWebhookConfig(true, "http://discord.com/api/webhooks/x", true).isUsable());
        assertFalse(new DiscordWebhookConfig(true, "not a url", true).isUsable());
        assertTrue(new DiscordWebhookConfig(true, "https://discord.com/api/webhooks/x", true).isUsable());
    }

    @Test
    void announceNewRichestIsANoOpWhenNotUsable() {
        DiscordWebhookService service = new DiscordWebhookService(DiscordWebhookConfig.defaults());
        service.announceNewRichest("Notch", 1000.0);
    }

    @Test
    void sendTestMessageReturnsFalseWhenNotConfigured() {
        DiscordWebhookService service = new DiscordWebhookService(DiscordWebhookConfig.defaults());
        assertFalse(service.sendTestMessage());
    }
}