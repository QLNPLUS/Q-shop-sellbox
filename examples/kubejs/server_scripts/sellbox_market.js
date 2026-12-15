// Forge 1.20.1 / KubeJS 2001 or NeoForge 1.21.1 / KubeJS 2101: kubejs/server_scripts/sellbox_market.js
// These are server-only declarations. No QShop shop entry or TOML market is required.
const ironMarket = 'lastone:iron_ingot'
if (!SellBox.market(ironMarket, {
  referenceItems: 100,       // One tier for 100 items sold
  dropPercent: 5,             // -5 percentage points per tier
  minPricePercent: 40,
  recoveryInterval: 1800,     // Seconds of server runtime without a sale
  recoveryPercent: 5,
  randomAmplitudePercent: 3,  // 0 disables the random adjustment
  randomInterval: 1800        // Seconds of server runtime
})) throw Error('Invalid market: ' + ironMarket)

// Base unit price: 100 coins for ONE ingot.
if (!SellBox.item('minecraft:iron_ingot').price(100, 'coins').market(ironMarket).add()) {
  throw Error('Invalid iron Sell Box binding')
}

// Optional partial override for a market you defined in TOML or earlier in JS:
// SellBox.market(ironMarket, { referenceItems: 200 })
// SellBox.clearMarketOverride(ironMarket)  // Removes this ID's entire JS overlay.
// Look up live values inside a server-side event after the world has loaded:
// SellBoxEvents.afterSell(e => {
//   if (e.item.id === 'minecraft:iron_ingot') {
//     let s = SellBox.marketState(ironMarket)
//     if (s.valid) console.info(s.marketId + ': ' + s.totalItems + ' items')
//   }
// })
