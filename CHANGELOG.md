# Changelog

## 1.0.0

Initial public release of **Minecraft Wealth** for Minecraft 1.21.1.

### Features
- Net-worth calculation across inventory, armor, offhand, ender chest (recursively inside shulker boxes up to depth 8), and a persistent bank balance.
- 778 customizable default item prices in `config/minecraftwealth/prices.json` with live `/wealth reload` and server-to-client tooltip sync.
- Commands: `/wealth`, `/wealth <player>`, `/wealth reload`, `/wealth graph [player]`, `/wealth compare <player>`, `/wealth pay <player> <amount>`, `/wealth economy give|take|set`, `/wealth discord test`, and `/forbes [count]`.
- Fabric client GUI: XChart history/rank and composition charts, top valuable items with 3D item icons and tooltips, scrollable clickable leaderboard, player comparison screen, toggleable HUD, item price tooltips, and optional Mod Menu / Cloth Config integration.
- 7 wealth milestone advancements (`$1M` to `$1T`).
- Optional Discord webhook notifications for new #1 leaderboard holders.
- Optional built-in HTTP web dashboard (`/`, `/api/leaderboard`).
- Public mod API (`WealthAPI`, `WealthChangeCallback` / `WealthChangeEvent`).

### Reliability & Security Fixes
- Fixed MC 1.21.1 `NativeImage` / `NativeImageBackedTexture` API calls and ARGB-to-ABGR color conversion in `ChartTextureFactory`.
- Fixed GPU texture leaks on screen close and window resize (`destroyTexture` + cleanup in `init()`).
- Fixed `NoClassDefFoundError` when Mod Menu is installed without Cloth Config by lazily loading Cloth Config.
- Fixed singleplayer world-switching crashes by recreating storage services per world save directory instead of reusing terminated executors in global `config/`.
- Fixed XSS vulnerability in `WebDashboardServer` HTML template, added HTTP method validation (`405`) and executor shutdown.
- Added `Double.isFinite` and self-transfer guards in `EconomyService` and commands.
- Added `BANK` category to `HistoryPoint`, immutable snapshots in `WealthHistoryService`, and safe JSON error handling / `ATOMIC_MOVE` fallback across all config and storage files.
- Increased custom payload string limits in `PriceTablePayload`, `ForbesPayload`, `WealthChartsPayload`, and `ComparePayload`.
- Added `canSend` checks with chat fallbacks for `/wealth graph` and `/wealth compare`.
- Prevented offline player history spam (`AutoUpdateService.forget` clears `lastResults`) and `/wealth graph` history spam.
- Added `ClientPlayConnectionEvents.DISCONNECT` cleanup for `ClientPriceCache` and `WealthHudState`.
- Added Discord webhook HTTPS URL validation, HTTP status logging, markdown escaping, and `allowed_mentions: { parse: [] }`.
- Fixed NeoForge constructor `DeferredHolder#get()` crash, `RegisterCommandsEvent` bus mismatch, and `Registries.TRIGGER_TYPE` / `CriterionTrigger<?>` registration; localized NeoForge commands.
- Added 512×512 mod icon, English metadata, `THIRD_PARTY_NOTICES.md`, and corrected crafting price balance for amethyst blocks and netherite scrap/ancient debris.
