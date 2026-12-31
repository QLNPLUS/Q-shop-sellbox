# QShop Sell Box: Multiversion integration

> **开发构建 / Build from source:** [统一 Stonecutter 构建入口与回退说明](multiversion/BUILD.md) · `python build_mod.py list`

> **[Downloads by Minecraft version & loader / 各平台正式版下载](RELEASES.md)** · CurseForge · SHA-256
> Unreleased development changes may be documented below. For published files, use the release index above. / 下文含开发中的功能；已发布文件请以上方下载索引为准。


This branch builds **a separate Sell Box JAR per loader and
Minecraft version**, not a universal JAR and not part of the QShop core JAR.
Install the matching QShop mod alongside it.

## 2.2.0-beta.1 · Per-item markets

Sell Box is still a fixed-price seller unless you bind a rule to a market.
A market belongs to one save and is shared by all sellers and dimensions.
The price is for **one item**, not a stack. At a price boundary, the current
sale stops at the remaining quantity. The box keeps the rest; a virtual menu
returns it. Hovering previews a quote and never advances sales.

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

Install matching Sell Box and QShop builds on **both** sides; Fabric requires Fabric API.
For the older targets listed above, use the QShop 2.3.x build for your loader. On 26.2–26.4, use QShop 2.3.3-beta.1 or
newer in the 2.x line. Omit Jade 26.4.1 on NeoForge 26.4.0.31-beta.
Replace the old Sell Box instead of stacking JARs. Back up the full save, its
wallet data, configuration and scripts before trying this beta.

[Setup and rollback / 安装与回退](docs/markets.md) ·
[Fields and scripting / 参数与脚本](docs/market-kubejs-neo121.md) ·
[TOML](examples/market-example.toml) · [JSON](examples/market-example.json) ·
[Server script](examples/kubejs/server_scripts/sellbox_market.js)


### Additional 2.2 beta ports / 新增移植

| Minecraft | Java | Loaders | QShop used for validation |
| --- | ---: | --- | --- |
| 1.21.4 / 1.21.5 / 1.21.8 / 1.21.10 / 1.21.11 | 21 | Fabric, NeoForge | 2.4.1, matching Minecraft and loader |
| 26.4.1 | 25 | Fabric, NeoForge | 2.4.1, matching Minecraft and loader |

For **these 12 targets**, use the matching **2.2.0-beta.1** Sell Box JAR and QShop **2.4.1**. Do not install both the 2.1 and 2.2 Sell Box JARs. These builds use JSON (Fabric) or TOML (NeoForge) on the logical server. They do **not** add a new KubeJS integration. On Fabric, install the matching Fabric API. QShop Requester is optional and is not a market dependency.

这 12 个新组合使用独立的市场测试版，不覆盖 2.1 基线。选择对应游戏版本和加载器，替换旧 Sell Box；配置清单留空仍为固定价格。升级前一起备份世界、钱包和配置，回退时成套恢复。不要用生产存档测试。

## Source provenance

| Module | Java | Exact imported source |
| --- | ---: | --- |
| `platforms/forge-1.20.1` | 17 | Sell Box `31bd00bdb6489eeaf8c88964c5929cac3ccbd661` |
| `platforms/neoforge-1.21.1` | 21 | Sell Box `1d3d02a831dd999296beb80a12d741fbbaf8a34e` |
| `platforms/neoforge-26.1.2` | 25 | Legacy Sell Box `3d32a0e4f92d5f64d61da4d0ad09b0135b034bc5`, ported to the new core and accepted feature model |
| `platforms/fabric-1.20.1` | 17 | New official-Mojang-mappings Fabric module, based on the accepted Forge 1.20.1 behavior |
| `platforms/fabric-1.21.1` | 21 | `04033d20e8bc0442e37f3f84dc70995cb05887da` |
| `platforms/fabric-26.1.2` | 25 | `a1c1174a4ec11230d4acbad9101476ccc90da3fe` |
| `platforms/fabric-26.{2,3,4}` | 25 | Native 26.x ports from `a1c1174a4ec11230d4acbad9101476ccc90da3fe` |
| `platforms/neoforge-26.{2,3,4}` | 25 | Same settlement/menus as the new Fabric ports; native NeoForge registration and TOML from `4bc6afa71ce94c208edc65ad55f36fbcabdea064` |
| `platforms/{fabric,neoforge}-1.21.{4,5,8}` | 21 | Sell Box `3fc218e` 1.21.1 sources with adapted persistence and pending-credit settlement |
| `platforms/{fabric,neoforge}-1.21.{10,11}` | 21 | Adapted native 26.x sources from `3fc218e` |
| `platforms/{fabric,neoforge}-26.4.1` | 25 | Native 26.4 sources from `3fc218e` |

From each module directory, use its own wrapper and the exact QShop artifact
for that loader:

| Target | Gradle tasks |
| --- | --- |
| Forge 1.20.1 | check build smokeTest reobfJar |
| NeoForge 1.21.1 | check build smokeTest |
| NeoForge 26.1.2 | check build smokeTest |
| Fabric 1.20.1 | check build remapJar |
| Fabric 1.21.1 | check build remapJar |
| Fabric 26.1.2 | check build |
| Fabric and NeoForge 26.2 / 26.3 / 26.4 | check build |

See [native-26x](docs/native-26x.md) for exact 26.2–26.4 dependencies, stores and QA limits.

Append -Pqshop_jar=/absolute/path/to/matching-qshop.jar to the corresponding
bash ./gradlew command. Use the corresponding JAVA_HOME and gradlew.bat on
Windows. For the twelve additional Fabric and NeoForge targets above, run
`check build` with `-Pqshop_version=2.4.1` and the matching `-Pqshop_jar`.
Earlier targets keep their declared QShop compatibility. No release or publication workflow is
enabled on this integration branch.

Fabric uses config/qshop_sellbox.json (not the Forge/NeoForge TOML) and the
native Fabric API hopper/transfer path. The 1.20.1 Fabric module supports the
optional KubeJS 6 Fabric integration: server-side `SellBox.price`, NBT price
builders and multipliers, dynamic price callbacks, `SellBoxEvents.afterSell`,
and client-script `SellBox.queryPrice`. The published 2.1.0 Fabric file predates
this addition. KubeJS/Rhino/Architectury are optional and not embedded.
For an isolated test with three copper ingots, see
`platforms/fabric-1.20.1/src/test/fixtures/kubejs/server_scripts/sellbox_smoke.js`.
Jade is optional; latest tick and whole-second
display rules do not affect the actual sale cadence. See docs/neo26-compatibility.md
for the native legacy-world upgrade scope.

The common tree owns the exact interval editor, sale-credit checks, owner/rule
policy, and GUI/block assets. Platform adapters own the registry, inventory,
client rendering, wire, and durability details; Fabric additionally requires
Fabric API. Registry and NBT IDs are not renamed. Native loader compatibility
for an existing save is not a promise that saves can be copied between loaders.

The native wrappers all compile the same `MarketBatch`, `PriceQuote`, and `SellIntervalText` sources
from `common/src/minecraft/java`: they depend on QShop's matching currency API
and Minecraft's translated components, not on a cross-loader runtime JAR.
Conditional market/NBT templates remain under `multiversion/src/main/java`.

The shared domain also has a plain Java 17 smoke program. Compile
common/src/main/java and common/src/test/java together with javac --release 17,
then run com.qshop.sellbox.SellBoxDomainProbe. No Minecraft dependency is needed.
