# QShop Sell Box on Fabric 1.21.1

This is an independently installed Sell Box JAR, not bundled into QShop.
Install the matching Minecraft 1.21.1 Fabric QShop (2.3.x) and Fabric API
0.116.18+1.21.1 with Fabric Loader 0.20.1 or newer and Java 21. Jade for Fabric
1.21.1 is optional; the native QA target is Jade 15.10.5+fabric.

Build from this module directory using the standalone wrapper and the exact
**remapped** QShop Fabric 1.21.1 JAR (not a development or different-loader JAR):

```text
gradlew build check remapJar -Pqshop_jar=/absolute/path/to/qshop-fabric-1.21.1-2.3.0.jar
```

On Windows use `gradlew.bat` with JAVA_HOME pointing to a Java 21 JDK. An offline
build can use `-Pjade_jar=<official Jade 15.10.5+fabric JAR>`; this override is
SHA-512 checked. The deployable JAR in build/libs has no `-dev` suffix.

The block uses `qshop_sellbox:sell_box` and config/qshop_sellbox.json. Existing
rule syntax continues to match custom NBT through Minecraft 1.21.1's
custom_data component. A native hopper and the menu use the one persisted
inventory. Sales use a server-owned UUID wallet, including offline owners.
A rounded-to-zero or incomplete credit never consumes its items. The
`/sellbox` command keeps its slot-only screen. Jade shows a fixed tick
interval below 20 ticks and whole seconds with a countdown at or above 20.

The Fabric 1.20.1 KubeJS bridge is not included here. Cross-loader and
cross-Minecraft-version world migration are outside this module's scope.
