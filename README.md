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

From a module, use its own wrapper and the exact QShop artifact for that loader:

```bash
bash ./gradlew check build smokeTest -Pqshop_jar=/absolute/path/to/matching-qshop.jar
```

Forge also uses `reobfJar`; Fabric uses Loom `remapJar` (built by `build`).
Use the corresponding JAVA_HOME and `gradlew.bat` on Windows. The newest
platform modules target QShop 2.3.0; older modules keep their declared QShop
compatibility. See individual tests and release notes before distribution.
No release or publication workflow is enabled on this integration branch.

The common tree owns the exact interval editor, sale-credit checks, owner/rule
policy, and GUI/block assets. Platform adapters own the registry, inventory,
client rendering, wire, and durability details; Fabric additionally requires
Fabric API. Registry and NBT IDs are not renamed. Native loader compatibility
for an existing save is not a promise that saves can be copied between loaders.

The shared domain also has a plain Java 17 smoke program. Compile
common/src/main/java and common/src/test/java together with javac --release 17,
then run com.qshop.sellbox.SellBoxDomainProbe. No Minecraft dependency is needed.
