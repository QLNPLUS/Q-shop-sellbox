# Sell Box dynamic markets on Fabric 26.x

Install the matching QShop, Fabric API and Sell Box versions on both sides. The 2.2.0 beta uses the Fabric v4 channels; do not mix it with v3 clients. Jade is optional. These Fabric targets use the **server's JSON file**, not KubeJS, FTB, shop definitions or Requester orders.

Existing fixed-price rules do not require changes. To opt in, add the two arrays below to `config/qshop_sellbox.json` on the server. Preserve your other keys. Restart the server, or run a successful server `/reload` after saving the file.

```json
{
  "markets": [
    {
      "marketId": "example:iron",
      "referenceItems": 8,
      "dropPercent": 10,
      "minPricePercent": 40,
      "recoveryInterval": 1800,
      "recoveryPercent": 5,
      "randomAmplitudePercent": 0,
      "randomInterval": 1800
    }
  ],
  "marketRules": [
    "minecraft:iron_ingot|100|coins|example:iron"
  ]
}
```

- Rule format: `item|unitPrice|currency|marketId[|snbt]`. Optional SNBT matches custom data. A blank currency uses the file's default. Omit the quantity field; the price is always **per item**. Do not use a former bundle price unchanged.
- Market IDs are namespaced and shared by all players, boxes and dimensions of a world. Multiple rules can point to one ID. A missing market disables that binding instead of paying its fixed fallback. An explicit market binding wins a tie in NBT specificity.
- Starting at a fresh tier, offering 20 ingots in this example sells 8 at 100 each. The remaining 12 go back to the owner of a virtual menu or stay in the physical box. The next sale starts at 90 per item. Market tooltips retain the usual price line and add the original unit price and signed change. If the quote changes while the menu holds stock, no sale occurs on close.
- Intervals use server game time in seconds (20 ticks each). Recovery advances in steps toward the base trend while idle. Random fluctuation is optional and separate from the volume trend. Set `randomAmplitudePercent` to e.g. 3 for a bounded ±3% factor. The minimum is applied after currency rounding; a restart within an interval does not reroll it.
- Keep the JSON file within 1 MiB. Each array permits up to 1,024 rows and the combined fixed, market and multiplier rules must fit within 2,048 rows and the 512 KiB network snapshot. An invalid market table or invalid market binding does not replace the previous good configuration. Check the server log after edits.
- Operators can inspect `/sellbox market example:iron`. If a crash leaves a market paused, reconcile the world, inventories and QShop wallets from backups **before** using `/sellbox market example:iron acknowledge`. This only clears the retry fence. It does not correct stock, refund items or adjust balances.

Fabric 26.1.2 reuses the 26.2 server-side Mojang APIs, native inventory adapters and Fabric lifecycle hooks. It retains its own 26.1.2 rendering and input classes. Later targets select the matching native GUI and slot adapters in `native-26x`.
