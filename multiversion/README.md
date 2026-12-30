# SellBox market source controller

This is a deliberately narrow Stonecutter 0.10.2 migration of **MarketFence**
and **NbtStrings**, not a replacement of SellBox's existing native build
matrix or an alteration of settlement/accounting behavior.

- The two templates, 223 lines including conditional markers, replace 12
  separately maintained historical copies (1,133 lines).
- `market-routing.properties` maps exactly the existing 24 native targets to
  four historical intermediate source flavors. The 18 reused platform nodes
  retain their existing native-26x transformations and all native loader/API
  and Minecraft version pins.
- Ordinary target wrappers generate Java in their own ignored
  `build/generated/sources/sellboxMarket`. The native projector understands
  only the seven bounded, non-nested conditions in these templates; the
  compiler checks exactly one input for each class. It does not download
  Stonecutter and requires no new controller JDK for normal native builds.
- The opt-in controller uses Gradle 9.8.0/JDK 25 and independently runs the
  official Stonecutter plugin. Its export is compared to historical source
  commit `fc58a9988feda104b9c4385673374fe18df8c885`. One *Javadoc-only*
  historical wording difference is explicitly normalized for the official
  comparison; the native projection restores the exact older wording.
- Do not edit or commit generated copies. Change the templates or reviewed
  routing/projector together. If a new condition is necessary, update the
  strict projector and official comparison test.
- Existing common code stays common; do not force superficially similar
  SaleService or PriceRule implementations together. Native wallets, market
  data formats, guard semantics, settlement and UI business code are not
  changed.

## Reproducible validation

From this directory, with JDK 25 for the controller:

```text
gradlew.bat chiseledExportSellBoxMarketSources
python -B verify_projection.py
python -B test_projection.py
```

The `verify_native_matrix.py` test harness builds the ordinary exact native
wrappers with `clean check build` and verifies both official projections and
real compiler inputs. It accepts the prior 72-artifact receipt (with its exact
SHA256), the paired validated QShop 2.4.3 checkout (with its exact source
summary), and official pinned Jade file/hash manifest. Supply
`JAVA17_HOME`, `JAVA21_HOME`, `JAVA25_HOME` and stable toolchain paths;
no old QA directories are used as product dependencies. Its receipts are
local to this project's ignored build folder. It verifies whole-JAR and
entry-by-entry content; the only allowed metadata exclusions must be explicit
and exact. Existing native tests remain enabled; additionally every target
runs 16 actual MarketFence/NbtStrings JavaExec checks (including durable
marker idempotence, restart and acknowledgment).

The optional `verify_runtime.py` script uses the paired validated current
QShop and this project's receipt to exercise real client and server sale
settlement, notice rendering (Bubble or native fallback), and saved NBT. Its
restart scenario writes only a synthetic interrupted-session marker into the
fresh disposable QA world, then tests pause, explicit acknowledgement and
normal next sale with no duplicated credit. No real worlds or released files
are touched.
