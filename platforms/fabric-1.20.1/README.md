# QShop Sell Box on Fabric 1.20.1

Use Java 17 and Fabric API 0.92.12+1.20.1. Build with its wrapper and a matching
QShop Fabric 1.20.1 production JAR: `gradlew build -Pqshop_jar=...jar`.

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

KubeJS 2001 support is optional. The server script can define a market
or override individual JSON parameters via `SellBox.market(id, parameters)`.
