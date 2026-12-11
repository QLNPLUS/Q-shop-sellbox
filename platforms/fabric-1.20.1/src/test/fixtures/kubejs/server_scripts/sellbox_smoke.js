// Opt-in only: copy into a NEW isolated world's kubejs/server_scripts; overrides prices for this QA run.
SellBox.price(e => {
  if (String(e.item.id) === 'minecraft:copper_ingot') return { price: 7, currency: 'coins' }
  return 0
})
SellBoxEvents.afterSell(e => {
  if (String(e.item.id) !== 'minecraft:copper_ingot' || e.item.count !== 3 || e.itemPrice !== 7 ||
      String(e.currency) !== 'coins') throw Error('Sell Box Fabric KubeJS FAIL: incorrect receipt')
  console.info('Sell Box Fabric KubeJS afterSell PASS: 3 copper at 7 coins each')
})
