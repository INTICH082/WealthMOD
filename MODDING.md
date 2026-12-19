# Extending & Forking Minecraft Wealth

**Minecraft Wealth** is MIT-licensed and designed to be easy to extend for modded servers, modpacks, or forks with custom items, currencies, and inventories.

---

## 1. Pricing Modded Items (No Code Required)

### Option A — Drop-in files (`config/minecraftwealth/prices.d/*.json`) *(recommended)*
Create one JSON file per mod (e.g. `config/minecraftwealth/prices.d/create.json`). Both wrapped and flat JSON objects are accepted:

```json
{
  "prices": {
    "create:brass_ingot": 45,
    "create:precision_mechanism": 350
  }
}
```
or flat:
```json
{
  "create:brass_ingot": 45,
  "create:precision_mechanism": 350
}
```
Run `/wealth reload` in-game — drop-in files are merged alphabetically on top of `prices.json` and synced immediately to client tooltips.

### Option B — Edit `config/minecraftwealth/prices.json`
Add any `modid:item_id` entry directly inside `"prices"`, or raise `"default_price"` to give a fallback value to unpriced items.

---

## 2. Extending via Java API (Addon Mods)

No fork is needed for most integrations — use `WealthAPI`:

### Register static prices
```java
WealthAPI.registerPrice(MyMod.MY_ITEM, 250.0);
// or by ID (Fabric: Identifier, NeoForge: ResourceLocation)
WealthAPI.registerPrice(Identifier.of("mymod", "custom_gem"), 500.0);
```

### Dynamic item valuation (NBT / DataComponents)
Value items dynamically based on enchantments, durability, stored energy, fluids, or custom mod components:
```java
WealthAPI.registerItemValueResolver((stack, basePrice) -> {
    // Example: scale value by remaining durability
    if (stack.isDamageable()) {
        double ratio = 1.0 - ((double) stack.getDamage() / stack.getMaxDamage());
        return basePrice * Math.max(0.1, ratio);
    }
    return basePrice;
});
```

### Extra wealth sources (Curios, Trinkets, backpacks, external economies)
```java
WealthAPI.registerExtraWealthSource("mymod:vault", WealthCategory.BANK, player -> {
    return MyEconomyBridge.getBalance(player.getUuid());
});
```

### Listen to wealth updates
- **Fabric:** `WealthChangeCallback.EVENT.register((player, result) -> { ... });`
- **NeoForge:** `@SubscribeEvent public void onWealthChange(WealthChangeEvent event) { ... }`

### Bank balance API
```java
double balance = WealthAPI.getBankBalance(playerId);
WealthAPI.depositToBank(playerId, 500.0);
boolean ok = WealthAPI.withdrawFromBank(playerId, 200.0);
WealthAPI.transferBankBalance(fromId, toId, 100.0);
```

---

## 3. Forking for Another Mod or Modpack

| What to change | Where |
| --- | --- |
| Mod ID, package, version, Maven group | `gradle.properties`, `fabric.mod.json`, `neoforge.mods.toml` |
| Bundled default price list | `fabric/` and `neoforge/src/main/resources/data/minecraftwealth/default_prices.json` |
| Default enabled/disabled commands | `common/.../command/CommandConfig.java` (`config/minecraftwealth/commands.json`) |
| Categories (`INVENTORY`, `BANK`, etc.) | `common/.../economy/WealthCategory.java` + lang files |
| Chart palette & rendering | `fabric/src/client/.../gui/ChartTextureFactory.java` |
| Bento screen layout | `fabric/src/client/.../gui/WealthChartsScreen.java`, `CompareScreen.java` |
| Shared storage / Discord / web dashboard | `common/src/main/java/com/mcwealth/mod/` |

---

## Кратко (RU)

- **Цены для других модов без кода**: киньте `<mod>.json` в `config/minecraftwealth/prices.d/` (поддерживаются оба формата — с обёрткой `"prices": { ... }` и плоский `{ "modid:item": 123 }`), затем выполните `/wealth reload`.
- **Динамическая цена по компонентам/NBT/прочности**: `WealthAPI.registerItemValueResolver((stack, basePrice) -> ...)`.
- **Дополнительные источники состояния** (Trinkets/Curios, рюкзаки, сторонняя экономика): `WealthAPI.registerExtraWealthSource("id", WealthCategory.BANK, player -> ...)`.
- **Форк под свой проект**: поменяйте `MOD_ID`, `default_prices.json`, палитру в `ChartTextureFactory.java` и список команд в `CommandConfig.java`.
