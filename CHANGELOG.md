# Changelog

All notable changes to QShop Sell Box are documented here.

Release notes are grouped by Minecraft loader when a release supports both Forge and NeoForge.

## [2.2.1]

- Tag existing sale feedback, pending-credit messages, stale market quote warnings and ownership notices for optional Bubble Anyway presentation. Keep the original server-directed actionbar/chat delivery and translation intact; clients without compatible Bubble support display the usual feedback. No new dependency or gameplay change.
- A sale or credit event delivers a single notification identity even when both native output channels are enabled.

## [2.2.0-beta.1]

- Ported the opt-in 2.2 market to Minecraft 1.21.4, 1.21.5, 1.21.8, 1.21.10, 1.21.11 and 26.4.1, with separate Fabric and NeoForge builds paired with QShop 2.4.1. This candidate does not replace the 2.1 baseline.

- Adds optional server-wide Sell Box markets. Configure prices per item in JSON on Fabric or TOML on Forge/NeoForge. Supported KubeJS targets can declare and bind a market without a file, or override individual fields.
- Successful item sales drive the shared volume counter. Optional idle recovery and independent random periods use server ticks. Hover shows the unit price, base price and actual change.
- At a price boundary, retain excess items in physical boxes or return them from the virtual menu. A stale manual sale requires a refreshed quote. Check any paused market against your wallet and inventory after an abnormal stop.
- Update client and server together. Existing fixed-price rules need no market. This is not an upgrade path between different Minecraft versions or loaders.

### 中文

- 新增可选的全服动态市场。Fabric 使用 JSON，Forge 和 NeoForge 使用 TOML；支持 KubeJS 的版本还可以只用脚本建市场、绑定物品，或按字段覆盖配置。
- 按单件标价，成交才累计销量。可选闲置回升与独立随机波动按游戏时间计算。悬停保留现价，并显示原价和实际涨跌幅。
- 跨档时只卖本档剩余数量。实体箱保留余货，虚拟界面退回余货；手动报价过期时需重新确认。异常停服后如有暂停市场，请先核对钱包和库存。
- 请双端同时更新，旧固定价不必改成市场。不承诺跨游戏版本或加载器迁移存档。

## [2.1.2-beta.1]

### QShop Sell Box 2.1.2-beta.1

- Adds Fabric and NeoForge builds for Minecraft 26.2, 26.3 and 26.4. The Sell Box and its settings, hopper transfers, and the virtual /sellbox menu are available on all six targets.
- Install the matching Sell Box and QShop 2.3.3-beta.1 JARs on both client and server. Requires Java 25. Fabric also requires Fabric API.
- **NeoForge 26.4.0.31-beta:** leave Jade 26.4.1 out of the client. That combination crashes during Jade initialization. Jade is optional.
- These builds do not add KubeJS or FTB integration. Cross-version saves are not supported.

---

### QShop 自动售货箱 2.1.2-beta.1

- 新增 Minecraft 26.2、26.3、26.4 的 Fabric 和 NeoForge 版本。六个平台均支持自动售货箱、设置页、漏斗传输和 /sellbox 虚拟出售界面。
- 客户端和服务端都需安装对应的自动售货箱和 QShop 2.3.3-beta.1 本体，使用 Java 25。Fabric 还需要 Fabric API。
- **NeoForge 26.4.0.31-beta** 客户端请勿搭配 Jade 26.4.1，该组合会在 Jade 初始化时崩溃。Jade 为可选依赖。
- 本次未加入 KubeJS 或 FTB 联动，不支持跨版本存档迁移。

## [2.1.0] - 2026-12-10

### Changed

- Gave the Sell Box a dark oak crate model with iron bands and a recessed loading slot.
- Matched the Items and Settings tabs and buttons to the native QShop style. The Sell Box graphics and virtual `/sellbox` background can be replaced independently with a resource pack.
- Aligned Claim with the owner avatar padding, centered the interval input, and made active and inactive-looking sell modes easier to distinguish without changing which buttons can be clicked.

---

### 更新

- 出售箱换成深色橡木贸易箱模型，保留铁箍和有底的凹陷投入口。
- 物品和设置页签、按钮统一采用 QShop 原生样式。出售箱界面贴图与虚拟 `/sellbox` 背景均可用资源包独立替换。
- 认领按钮与箱主头像留边对齐，间隔输入文字垂直居中；未选中的出售模式虽显示较暗，仍可点击。

## [2.0.1] - 2026-12-09

### Fixed

- A Sell Box removes priced items only after QShop confirms full payment. If payment is rejected, including when an offline owner has no saved wallet, the items stay in the box.
- Closing the virtual /sellbox returns items that were not sold. Unconfirmed payment does not automatically retry for that owner during the current server session.

---

### 修复

- 出售箱仅在 QShop 确认全额到账后移除商品。若付款失败，例如离线箱主没有存档钱包，商品会留在箱内。
- 关闭 /sellbox 虚拟出售界面会退回未售物品。若付款状态未能确认，当前服务器会话不会为该箱主自动重试。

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

### Forge 1.20.1

#### Added

- Added the asynchronous KubeJS `SellBox.queryPrice(item, callback)` client API.
- Added the KubeJS `SellBoxEvents.afterSell` event with the sold item, player, dimension, unit price, and currency.

## [1.4.0] - 2026-09-04

### Forge 1.20.1

#### Fixed

- Fixed dynamic KubeJS price rules for selecting items by tag.
- Fixed the first five player inventory slots being blocked on the item tab.

### NeoForge 1.21.1

#### Fixed

- Fixed the first five player inventory slots being blocked on the item tab.
- Ensured dynamic KubeJS price rules can select items by tag.

## [1.3.0] - 2026-08-31

### Forge 1.20.1

### Added

- Added a Claim button that transfers sell box ownership to the player using the container.
- Added server-side ownership synchronization for all players viewing the same sell box.

### Changed

- Replaced the owner player selection dropdown with direct ownership claiming.
- Removed the server-wide player choice list from the ownership synchronization payload.
- Bumped the Forge network protocol for the ownership payload.

### NeoForge 1.21.1

- Aligned the NeoForge and Forge projects to the 1.3.0 release version.

## [1.1.1] - 2026-08-31

### NeoForge 1.21.1

#### Added

- Added a shaped crafting recipe using an iron ingot, a vanilla barrel, and an iron ingot.

### Forge 1.20.1

#### Added

- Added a shaped crafting recipe using an iron ingot, a vanilla barrel, and an iron ingot.

#### Changed

- Updated the Forge build to use the available QShop Forge 1.20.1 1.2.4 artifact.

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
