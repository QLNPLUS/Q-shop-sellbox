# Changelog

All notable changes to QShop Sell Box are documented here.

Release notes are grouped by Minecraft loader when a release supports both Forge and NeoForge.

## [2.0.0] - 2026-12-08

### Added

- Full compatibility with QShop 2.0.0: supports fractional currency prices, currency symbols, multi-currency sell rewards, and dynamic pricing (real-time price settlement and trade-count volume tracking).
- Respects QShop's `enableDecimalCurrency` config when syncing and displaying sell prices.

### Changed

- Updated required QShop dependency range to `[2.0.0,3.0)` and bumped the network protocol version to `5`.

### 中文

- 全面适配 QShop 2.0.0：支持货币小数价格、货币符号、多货币出售奖励以及动态价格（出售时按实时动态价格结算并累计交易次数）。
- 价格同步与悬浮提示跟随 QShop 配置 `enableDecimalCurrency`（默认关闭小数，动态价格产生小数时向上取整）。
- 依赖的 QShop 版本范围更新为 `[2.0.0,3.0)`，网络协议升级至 `5`。

## [1.8.1] - 2026-12-07

### Fixed

- Redstone power now shuts a sell box down: the sale timer pauses instead of continuing to run.
- Jade shows a red `Redstone off` state while the block is powered.

### 中文

- 修复红石信号无法关停售货箱的问题：被充能时出售倒计时暂停，不再继续运行。
- 方块被充能时 Jade 显示红色「红石关停」。

## [1.8.0] - 2026-12-06

### Added

- Added a Jade overlay that shows the sell box working state (Interval / On GUI close) and the countdown to the next sale.
- The working state is colour-coded: green for interval selling, yellow for on-GUI-close selling.

### 中文

- 新增 Jade 悬浮信息：显示出售箱的工作状态（间隔出售 / 关闭时出售）与下次出售倒计时。
- 工作状态用颜色标记：绿色 = 间隔出售，黄色 = 关闭时出售。

## [1.7.1] - 2026-11-30

### Added

- Added QShop trade sound feedback for successful `/sellbox` sales and sell box block sales.
- Added independent `sellSound` and `blockSellSound` config options, both enabled by default.

### Fixed

- Fixed item tooltips not rendering in the `/sellbox` interface.
- Fixed sell sounds not being audible to the selling player or the sell box owner.
- Synced price data when `/sellbox` opens so price tooltips stay available.

## [1.7.0] - 2026-11-28

### Added

- Added the `/sellbox` command, which opens a virtual item-only sell container with 27 slots, no owner tab, and no interval settings; contents are settled when the GUI closes, and unpriced items return to the player.
- Added `commandRequiresPermission` to require permission level 2 for `/sellbox`; disabled by default.

## [1.6.0] - 2026-09-25

### Added

- Added a per-container option that restricts opening to the claimed owner.
- Added currency ID filtering for item price tooltips; an empty `priceTooltipCurrencies` list shows all currencies.
- Updated the default settings layout to match the supplied layout configuration.

## [1.5.0] - 2026-09-06

### NeoForge 1.21.1

#### Added

- Added the asynchronous KubeJS `SellBox.queryPrice(item, callback)` client API.
- Added the KubeJS `SellBoxEvents.afterSell` event with the sold item, player, dimension, unit price, and currency.

## [1.4.0] - 2026-09-04

### NeoForge 1.21.1

#### Fixed

- Fixed the first five player inventory slots being blocked on the item tab.
- Ensured dynamic KubeJS price rules can select items by tag.

### Forge 1.20.1

#### Fixed

- Fixed dynamic KubeJS price rules for selecting items by tag.
- Fixed the first five player inventory slots being blocked on the item tab.

## [1.3.0] - 2026-08-31

### NeoForge 1.21.1

### Changed

- Aligned the NeoForge artifact version with the Forge 1.3.0 release.

### Forge 1.20.1

- Replaced the owner player selection dropdown with direct ownership claiming in the Forge project.

## [1.1.1] - 2026-08-31

### NeoForge 1.21.1

#### Added

- Added a shaped crafting recipe using an iron ingot, a vanilla barrel, and an iron ingot.

### Forge 1.20.1

#### Added

- Added a shaped crafting recipe using an iron ingot, a vanilla barrel, and an iron ingot.

## [1.1.0] - 2026-08-28

### NeoForge 1.21.1

### Added

- Added a Claim button that transfers sell box ownership to the player using the container.
- Added server-side ownership synchronization for all players viewing the same sell box.
- Bumped the network protocol for the updated ownership synchronization payload.

### Changed

- Replaced the owner player selection dropdown with direct ownership claiming.
- Removed the need to synchronize a server-wide list of previously joined players for ownership selection.
- Updated the layout debug label to identify the ownership Claim button.
- Updated the local QShop compile dependency to the available QShop 1.2.3 artifact.

### Forge 1.20.1

- No Forge 1.20.1-specific change was included in this NeoForge workspace entry.

## [1.0.2] - 2026-08-23

### Added

- Added `event.item.hasTag(tagId)` for KubeJS dynamic price callbacks.

## [1.0.1] - 2026-08-23

### Added

- Added a 27-slot automatic sell box with interval selling and sell-on-GUI-close mode.
- Added vanilla-style inventory and owner/settings tabs.
- Added owner selection from players who have joined the server, with UUID-based ownership.
- Added offline earnings through QShop's UUID currency API.
- Added configurable Action Bar and chat sale notifications.
- Added configurable price tooltips with server-synchronized prices and currency display names.
- Added static price rules and generic multi-field NBT multipliers.
- Added KubeJS dynamic pricing through `SellBox.price(event => { ... })`.
- Added recursive item NBT access for KubeJS dynamic price callbacks.
- Added EMI integration to prevent hidden EMI items from intercepting the sell box settings screen.
- Added replaceable GUI, block, and container model textures.
- Added an optional F8 layout debugging tool with JSON layout persistence.
- Added an English CurseForge description with the QShop dependency link.

### Changed

- Updated the sell box block properties to match the vanilla barrel: wood map color, wood sounds,
  bass drum instrument, barrel-strength hardness, and lava ignition.
- Added the axe mining tag for the sell box block.
- Improved container item drops when the sell box is broken.
- Improved dynamic pricing diagnostics with optional NBT and result logging.

### Fixed

- Fixed dynamic KubeJS price callbacks not being able to read nested NBT values.
- Fixed dynamic prices and tooltips using currency IDs instead of registered currency display names.
- Fixed item tooltips and stack counts being rendered over the settings tab.
- Fixed middle-click item cloning inside the sell box inventory.
- Fixed sell-mode and interval settings being applied at the wrong GUI-close timing.
