# QShop Sell Box: Multiversion integration

This local integration candidate builds **a separate Sell Box JAR per loader and
Minecraft version**, not a universal JAR and not part of the QShop core JAR.
Install the matching QShop mod alongside it.

| Module | Java | Exact imported source |
| --- | ---: | --- |
| `platforms/forge-1.20.1` | 17 | Sell Box `31bd00bdb6489eeaf8c88964c5929cac3ccbd661` |
| `platforms/neoforge-1.21.1` | 21 | Sell Box `1d3d02a831dd999296beb80a12d741fbbaf8a34e` |
| `platforms/neoforge-26.1.2` | 25 | Legacy Sell Box `3d32a0e4f92d5f64d61da4d0ad09b0135b034bc5`, ported to the new core and accepted feature model |
| `platforms/fabric-1.20.1` | 17 | New official-Mojang-mappings Fabric module, based on the accepted Forge 1.20.1 behavior |

From each module directory, use its own wrapper and the exact QShop artifact
for that loader:

| Target | Gradle tasks |
| --- | --- |
| Forge 1.20.1 | check build smokeTest reobfJar |
| NeoForge 1.21.1 | check build smokeTest |
| NeoForge 26.1.2 | check build smokeTest |
| Fabric 1.20.1 | check build remapJar |

Append -Pqshop_jar=/absolute/path/to/matching-qshop.jar to the corresponding
bash ./gradlew command. Use the corresponding JAVA_HOME and gradlew.bat on
Windows. The newest platform modules target QShop 2.3.x; older modules keep
their declared QShop compatibility. No release or publication workflow is
enabled on this integration branch.

Fabric uses config/qshop_sellbox.json (not the Forge/NeoForge TOML) and the
native Fabric API hopper/transfer path. This development candidate supports the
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

The shared domain also has a plain Java 17 smoke program. Compile
common/src/main/java and common/src/test/java together with javac --release 17,
then run com.qshop.sellbox.SellBoxDomainProbe. No Minecraft dependency is needed.

## Per-item market preview (development only)

Forge 1.20.1 / Java 17 and NeoForge 1.21.1 / Java 21 now share per-item
market math, not JARs. Both sides need the same target build. Opt in with
server configuration or KubeJS; the market is never inferred from QShop
entries. See the [Forge guide](docs/market-install-forge120-zh.md),
[NeoForge guide](docs/market-install-neo121-zh.md) and
[market API](docs/market-kubejs-neo121.md).
