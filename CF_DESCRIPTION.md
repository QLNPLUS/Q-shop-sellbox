# QShop Sell Box

Addon for [QShop](https://www.curseforge.com/minecraft/mc-mods/q-shop).

## Short Description

An automatic selling container addon for QShop that sells stored items on a schedule or when its GUI closes and pays the configured owner.

## Full Description

QShop Sell Box is an addon for [QShop](https://www.curseforge.com/minecraft/mc-mods/q-shop) that provides an automatic sell box container.
Items placed inside the container can be sold on a timer or when the GUI is closed, with earnings
paid to the configured owner through QShop's currency system.

## Features

- 27-slot sell box container.
- Vanilla-style item and owner/settings tabs.
- Owner selection from every player who has joined the server.
- Owner UUID storage with online/offline status display.
- Interval selling with seconds, minutes, hours, and game days.
- Sell-on-GUI-close mode.
- Offline earnings written directly to the owner's QShop wallet through the UUID currency API.
- Configurable Action Bar and chat notifications.
- Optional owner-only access for each sell box.
- Configurable item price tooltips.
- Configurable price and currency rules.
- Generic NBT multipliers that can match multiple NBT fields on any item.
- Optional per-item markets with sales volume, idle recovery, periodic variation and a minimum price.
- Optional KubeJS pricing on supported targets.
- Replaceable GUI, block, and container model textures.
- Optional F8 layout debugging tool, disabled by default and intended for development only.

## Requirements · 2.2.0-beta.1

Install matching Sell Box and [QShop](https://www.curseforge.com/minecraft/mc-mods/q-shop) builds on both sides. Use QShop 2.3.x; for 26.2–26.4 use at least 2.3.3-beta.1. Fabric requires Fabric API. KubeJS and Jade are optional. On NeoForge 26.4.0.31-beta omit Jade 26.4.1.

| Minecraft | Java | Loader | KubeJS server scripts | Configuration |
| --- | ---: | --- | --- | --- |
| 1.20.1 | 17 | Forge | Yes | TOML |
| 1.20.1 | 17 | Fabric | Yes | JSON |
| 1.21.1 | 21 | NeoForge | Yes | TOML |
| 1.21.1 | 21 | Fabric | No | JSON |
| 26.1.2 | 25 | NeoForge | Yes | TOML |
| 26.1.2 | 25 | Fabric | No | JSON |
| 26.2, 26.3, 26.4 | 25 | NeoForge | No | TOML |
| 26.2, 26.3, 26.4 | 25 | Fabric | No | JSON |

## Per-item prices / 单件计价

Markets are **off by default**. The current unit price always refers to one item. With a 64-item threshold and 50 already sold, a box of 34 sells 14 at the current price and keeps the other 20 for its next sale. Players in other dimensions use the same counter. The virtual menu returns any remainder. Back up before updating; an unclean shutdown can pause markets pending manual checks.

动态市场默认关闭，旧固定价可以继续使用。以 64 件为一档为例，本档已售 50 件时放入 34 件，只按当前单价卖出 14 件。实体箱保留其余 20 件，虚拟界面则退回。所有玩家、维度和箱子共享同一市场 ID 的进度。可配置闲置回升、随机波动和最低价格。更新前请备份，异常关服后先核对钱包和库存再解锁市场。

## Configuration

Fabric uses `config/qshop_sellbox.json`. Forge and NeoForge use `config/qshop_sellbox-common.toml`. Edit only the server-side file with the server stopped. Below is a TOML example for fixed pricing; dynamic markets are optional.

Example:

```toml
defaultCurrency = "coins"
priceRules = [
  "minecraft:iron_ingot|2|coins",
  "minecraft:diamond|100|coins",
  "minecraft:diamond|120|coins|{rarity:rare}"
]
nbtMultipliers = [
  "{rarity:rare}|1.2",
  "{quality:refined}|1.1",
  "minecraft:diamond|{rarity:rare,quality:refined}|1.15"
]
showPriceTooltip = true
priceTooltipCurrencies = ["coins"]
enableLayoutDebug = false
```

`priceRules` uses `item_id|price|currency_id[|nbt]`.
`nbtMultipliers` can use `nbt|multiplier` for all items or
`item_id|nbt|multiplier` for one item. Multiple matching NBT rules are multiplied together.
`priceTooltipCurrencies` filters tooltips by currency ID. An empty list shows all currencies;
otherwise only the listed IDs are shown. Each sell box also has an owner-only access checkbox
on its settings page.

## KubeJS Pricing

On a target marked Yes above, use `SellBox.price` to calculate a final price from the complete item stack:

```js
SellBox.price(event => {
  const item = event.item
  let price = 1000
  let currency = 'coins'
  const nbt = item.nbt

  if (nbt && nbt.rarity == 'rare') {
    price *= 1.2
  }

  if (nbt && nbt.quality == 'refined') {
    price *= 1.1
  }

  return {
    price: price,
    currency: currency
  }
})
```

`event.item` is a script-friendly item view with `id`, `count`, `damage`, `maxDamage`, and recursively converted `nbt` fields, including nested compounds and arrays.

For troubleshooting, temporarily enable `debugDynamicPrice = true` in the common config to log the raw item NBT, the values exposed to the script, and the returned price.

The callback runs on the server. Its returned `currency` value must be a currency ID registered by
QShop. Explicit market bindings take priority over this callback; it can still override unbound fixed prices.

## Assets

Textures can be replaced through the resource pack or by editing the project assets:

```text
common/src/main/resources/assets/qshop_sellbox/textures/
```

The GUI textures are under `textures/gui/`; the sell box block textures are under `textures/block/`.

## License

All rights reserved. See [LICENSE.md](LICENSE.md).
