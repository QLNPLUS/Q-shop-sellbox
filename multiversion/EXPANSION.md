# Shared-source decision for the QShop add-ons

Read-only audit of the official pre-migration defaults:
Requester `092b04adfeca8cb662dcaaccb893748faa2419fd`, SellBox
`fc58a9988feda104b9c4385673374fe18df8c885`, paired verified QShop master
`872030288e4087a578b6b89b2eef4f309b72015d`.

## SellBox

The existing 24-target native build matrix already avoids duplication for
18 reused targets via native-26x, including 1.21.x transformations. The five
direct platform source roots plus the native-26x shared source root contain
six copies of the selected market guard and tag parser. The twelve historical
copies contain 1,133 lines. They are replaced by 223 template lines in this
migration (80% fewer lines in the selected production sources, not an 80%
reduction of the whole repository).

The source profiles are derived from actual historical executable variants:

| Source profile | Native roots/reuse |
| --- | --- |
| legacy | Fabric and Forge 1.20.1 |
| modern121 | Fabric and NeoForge 1.21.1, six early 1.21.4/5/8 reuses |
| neo26raw | Direct NeoForge 26.1.2 |
| shared26 | Fabric 26.1.2, twelve late 1.21.10/11 and 26.2/3/4/4.1 reuses |

The existing common 13 production Java sources and shared native code
remain shared; don't copy them into a Stonecutter directory. SaleService has
substantive Fabric/FML inventory and settlement differences (roughly 59–63
changed lines even among near-relative copies). PriceRule has five variants
with differing null / KubeJS behavior. Do not unify those merely to reduce
line counts. No schema, pricing, settlement, wallet, inventory or notice
behavior is changed in the selected migration.

## Requester

No source changes in this stage. The Requester already uses six direct
native roots, 18 reused targets, 10 common production Java sources and six
existing test sources. The main 19 common relative source paths include
different networking, item serialization and inventory behavior. RequesterService,
RequesterNetwork and RequesterBlockEntity show up to 234, 241 and 189 lines
of difference respectively; they are not safe whitespace-only refactors.
The small exactly identical bridge/EMI/picker files across five roots
(RequesterQShopBridge 41 lines, RequesterEmiCompat 30 lines,
RequesterPickerClient 29 lines) may be direct normal common-source
extractions later, without requiring the Stonecutter controller.
MerchantScreen and LayoutDebug are near relatives but large UI classes,
so defer them to the shared UI design/contract work. Keeping domain-specific
inventory and business adapters in Requester is preferable to an artificial
unification.

## Future matrix interoperability

For both add-ons keep the exact 24 Minecraft+loader nodes and their paired
QShop version requirements. A machine-readable cross-mod matrix can match
the exact installed Minecraft version **and** loader, then decide which
optional Bubble / UI Lib / Config adapters are actually available. It must
not imply unsupported loader variants, create hard optional dependencies
or make one mod's full matrix a prerequisite to building every other mod.
Native dependency pins remain authoritative. This migration is deliberately
only SellBox's two classes; no Requester migration or publication.
