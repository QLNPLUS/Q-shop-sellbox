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
native Fabric API hopper/transfer path. Forge/NeoForge KubeJS hooks are not
advertised on this Fabric module. Jade is optional; latest tick and whole-second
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
