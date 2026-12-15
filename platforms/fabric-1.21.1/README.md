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

## Optional markets in 2.2.0

Install matching Sell Box versions on client and server. In the server's
`config/qshop_sellbox.json`, add these fields alongside your existing rules.
Missing or empty fields leave fixed prices unchanged.

```json
{
  "markets": [
    {"marketId":"example:iron","referenceItems":100,"dropPercent":5,
     "minPricePercent":40,"recoveryInterval":1800,"recoveryPercent":5,
     "randomAmplitudePercent":3,"randomInterval":1800}
  ],
  "marketRules":["minecraft:iron_ingot|100|coins|example:iron"]
}
```

The price is for **one item**. All bindings with the same ID in a save share
volume across players and dimensions. Times are seconds of server runtime.
A sale stops at the next price tier. Extra items stay in physical boxes or
return to the player from `/sellbox`. A changed quote prevents manual settlement.
Use `/sellbox market example:iron` with operator permission level 2 to inspect
a market. After an interrupted session, first check wallet and inventory
records. Only then use `/sellbox market example:iron acknowledge` to permit
new sales. This does not reverse payments or restore inventory.

Compile against the 2.3.0 Fabric 1.21.1 production JAR built with Loom 1.10.5;
newer Loom metadata on 2.3.2 is not consumable by this wrapper at build time.
