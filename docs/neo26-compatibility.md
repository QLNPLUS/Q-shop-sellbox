# NeoForge 26.1.2 migration

This module imports the actual standalone NeoForge source
`3d32a0e4f92d5f64d61da4d0ad09b0135b034bc5` and ports the approved Sell Box
2.1.0 behavior from `1d3d02a831dd999296beb80a12d741fbbaf8a34e`.
It requires Java 25 and same-loader QShop 2.3.0 or newer within the 2.x line.
It does not try to load the old QShop 1.x JAR.

- Registry names `qshop_sellbox:sell_box`, its existing block entity and menus,
  the native 26.x item definition, recipe and loot paths, and the world data key
  `qshop_sellbox:qshop_sellbox_data` are kept.
- The native WorldSave codec retains the existing `inventory` child,
  `owner` UUID, `saleIntervalTicks`, `sellMode` and `nextSaleTick` fields.
  A missing interval still defaults to 1,200 ticks. The new 1-tick minimum
  and preserved 7-day maximum use the shared Java 17 interval model.
- The old internal item handler format remains for save compatibility.
  Automation uses the 26.x native `Capabilities.Item.BLOCK` resource handler
  over the same container. It does not expose the legacy handler as a current
  automation API.
- New sales retain unchanged item stacks until the authoritative QShop wallet
  confirms the complete credit. Rejected items remain; an ambiguous payout is
  fenced rather than retried. Legacy known pending credits are consumed only
  after confirmed payment; unresolved rows are saved, fenced and logged.
  As with other loaders, this is not a guarantee of atomic recovery from a
  sudden kill while two independent save files are being flushed.
- Network payload positions/intervals remain native 26.x codecs; wire protocol 5
  prevents old 1.x clients from joining with their clamping editor. Native
  screen extraction and input events retain plain large tabs, owner controls,
  and exact edit drafts.
- Jade is optional: 26.1.12+neoforge, official Modrinth version `Pr1h4azo`.
  It is not included in the Sell Box JAR. An exact local copy can be assigned
  using `-Pjade_jar`; `-Psellbox_dev_jade=true` opts into Jade in a development
  run. Sub-second intervals show the fixed tick label with no countdown,
  and longer intervals show ceiling seconds.
