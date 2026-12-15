// NeoForge 1.21.1 / KubeJS 2101: kubejs/server_scripts/sellbox_market.js
// These are server-only declarations. No QShop shop entry or TOML market is required.
const ironMarket = 'lastone:iron_ingot'
if (!SellBox.market(ironMarket, {
  referenceTrades: 100,       // One tier for 100 successful bundles
  dropPercent: 5,             // -5 percentage points per tier
  minPricePercent: 40,
  recoveryInterval: 1800,     // Seconds of server runtime without a sale
  recoveryPercent: 5,
  randomAmplitudePercent: 3,  // 0 disables the random adjustment
  randomInterval: 1800        // Seconds of server runtime
})) throw Error('Invalid market: ' + ironMarket)

// Pay a base 100 coins for a bundle of 16 ingots, NOT for each ingot.
if (!SellBox.item('minecraft:iron_ingot').price(100, 'coins').market(ironMarket, 16).add()) {
  throw Error('Invalid iron Sell Box binding')
}

// Optional partial override for a market you defined in TOML or earlier in JS:
// SellBox.market(ironMarket, { referenceTrades: 200 })
// SellBox.clearMarketOverride(ironMarket)  // Removes this ID's entire JS overlay.
// Look up live values inside a server-side event after the world has loaded:
// SellBoxEvents.afterSell(e => {
//   if (e.item.id === 'minecraft:iron_ingot') {
//     let s = SellBox.marketState(ironMarket)
//     if (s.valid) console.info(s.marketId + ': ' + s.totalTrades + ' bundles')
//   }
// })
