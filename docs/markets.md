# Sell Box 2.2.0-beta.1 · Server markets / 全服动态市场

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


### Additional 2.2 beta ports / 新增移植

| Minecraft | Java | Loaders | QShop used for validation |
| --- | ---: | --- | --- |
| 1.21.4 / 1.21.5 / 1.21.8 / 1.21.10 / 1.21.11 | 21 | Fabric, NeoForge | 2.4.1, matching Minecraft and loader |
| 26.4.1 | 25 | Fabric, NeoForge | 2.4.1, matching Minecraft and loader |

For **these 12 targets**, use the matching **2.2.0-beta.1** Sell Box JAR and QShop **2.4.1**. Do not install both the 2.1 and 2.2 Sell Box JARs. These builds use JSON (Fabric) or TOML (NeoForge) on the logical server. They do **not** add a new KubeJS integration. On Fabric, install the matching Fabric API. QShop Requester is optional and is not a market dependency.

这 12 个新组合使用独立的市场测试版，不覆盖 2.1 基线。选择对应游戏版本和加载器，替换旧 Sell Box；配置清单留空仍为固定价格。升级前一起备份世界、钱包和配置，回退时成套恢复。不要用生产存档测试。

## Runtime notes / 可选脚本环境

- The market works without KubeJS on all twelve builds. The NeoForge 26.1.2 scripting test used KubeJS 26.1.2-8.0.6, Rhino 2101.2.8-build.91 and Better Advanced Tooltips 2601.1.0-build.11. In the test environment that KubeJS build could not initialize CreativeTabs without `BATIcons`. Better Advanced Tooltips is **not** a Sell Box dependency.
- 12 个版本都可以只用配置文件。NeoForge 26.1.2 的脚本测试使用 KubeJS 26.1.2-8.0.6、Rhino 2101.2.8-build.91 和 Better Advanced Tooltips 2601.1.0-build.11。测试环境中去掉最后一项时，KubeJS 初始化 CreativeTabs 会缺少 `BATIcons`。这不是 Sell Box 的硬性依赖。

## Setup

1. Back up the entire save (including wallets), configuration and scripts. Stop both sides, remove the old Sell Box and install one matching beta on both sides. QShop is required; Fabric also needs Fabric API. For the original targets, use matching QShop 2.3.x builds (2.3.3-beta.1 or newer in the 2.x line on 26.2–26.4). Omit Jade 26.4.1 with NeoForge 26.4.0.31-beta.
2. **Leave the market lists empty to keep fixed prices.** Nothing is inferred from QShop or Requester. To opt in, edit the logical server configuration with the game stopped. Merge only the two example fields into the generated file; preserve all other settings. Do not define a key twice.
   - Forge and NeoForge: [TOML example](../examples/market-example.toml) for `config/qshop_sellbox-common.toml`.
   - Fabric: [JSON example](../examples/market-example.json) for `config/qshop_sellbox.json`.
   - On a supported KubeJS build, a [server script](../examples/kubejs/server_scripts/sellbox_market.js) is an alternative to both fields. Or keep the file rules and patch selected fields by ID. Restart after file changes; `/reload` is for scripts.
3. Bindings are `item ID|base unit price|currency|market ID`, with optional matching NBT at the end where supported. Do not add a quantity. Use a unique namespaced ID, and keep the ID if you want to keep progression. Existing unbound items retain their old pricing. A bound item uses the market price instead of a global callback or secondary resale conversion.
4. The period uses game time, not wall time. A sale advances by the number of **items actually paid for**. With random disabled and 64 items per tier, selling 80 iron at a 100 base and a five-point drop pays 6,400 for 64 now, then 1,520 for 16 at 95 in a new transaction. A stale manual offer does not sell: retrieve the stack and reopen the menu.
5. Check `/sellbox market lastone:iron_ingot` as an administrator, substituting your ID. All dimensions in this save share progress. External scripts that read a quote and pay the wallet directly do **not** record volume. Use Sell Box itself to settle market items.

### Recovery

A crash can leave the wallet, inventory and market file at different save points. Guard markers are intentionally conservative. If a market is paused, first back up and reconcile all three or restore a consistent backup. **Only then** use `/sellbox market <market ID> acknowledge` if needed. This removes a pause, not a duplicate payment. Do not automate it. To roll back, stop both sides and restore the previous JAR, scripts, configuration and save as a set.

## 中文说明

- 市场默认关闭，不从 QShop 或 Requester 自动推断售价。双端同时换成同加载器、同游戏版本的 Sell Box，保留 QShop 本体；Fabric 要装 Fabric API。停服后备份完整世界、钱包、配置和脚本。旧版 JAR 先移出 `mods`，不要叠装。
- 只需配置逻辑服务端。Forge、NeoForge 参考上方 TOML；Fabric 参考 JSON。只合并 `markets` 和 `marketRules` 两项，保留已有配置。表中标 Yes 的版本也可只用 KubeJS，或者脚本按市场 ID 覆盖个别参数。改配置后重启，改服务端脚本可用 `/reload`。
- 绑定格式为 `物品 ID|基准单价|货币 ID|市场 ID`，没有份数。已绑定物品以市场为准，未绑定物品保留原价规则。不同物品可绑定同一市场且各有自己的单价；同存档所有玩家、箱子、维度共享进度。市场 ID 是进度键，不要随意更名。
- 只统计实际成交件数。关闭随机波动，按每件 100、每 64 件跌 5 个百分点计算，一次放 80 件，只成交 64 件并到账 6,400。实体箱保留 16 件，虚拟界面退回 16 件；下一次按 95 成交并到账 1,520。手动报价若已过期，请取回物品并重新打开。自行读报价、发钱、清货的其他脚本不会累计市场成交。
- 管理员用 `/sellbox market lastone:iron_ingot` 检查示例市场。异常停服可能导致钱包、库存、市场存盘时间不同。若市场暂停，请先备份、核对或恢复一致的存档。确认无重复支付风险后才可执行 `/sellbox market <市场 ID> acknowledge`。它仅解除暂停，不退款、不还货，不要自动执行。
- 回退时停服，恢复同一时间的旧版程序、配置、脚本和存档。不同加载器或游戏版本间不保证存档可迁移。
- [参数、KubeJS 及混用示例](market-kubejs-neo121.md) · [Forge 1.20.1](market-install-forge120-zh.md) · [NeoForge 1.21.1](market-install-neo121-zh.md)
