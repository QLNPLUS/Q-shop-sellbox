# SellBox market source controller

> For current builds and CI, see [the checkout-root build controller](BUILD.md). The native commands below remain available as fallback.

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
gradlew.bat exportSellBoxMarketSources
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


### Separate Fabric 1.21.1 compatibility repair

The historical native Fabric 1.21.1 project had Gradle 8.12 and Loom 1.10.5,
which refuse the already-verified QShop 2.4.3 JAR built with Loom 1.17.21.
A separate commit aligns only this target with the actual QShop native
Gradle 9.6.1 and Loom 1.17.21. Java 21, Minecraft 1.21.1, Fabric loader
0.20.1, Fabric API 0.116.18+1.21.1, Jade and the mod version are unchanged.
The bootstrap wrapper JAR is already identical to QShop (the official
Gradle 8.8 wrapper SHA-256
`cb0da6751c2b753a16ac168bb354870ebb1e162e9083f116729cec9c781156b8`).
The exact official Gradle 9.6.1 distribution checksum is
`9c0f7faeeb306cb14e4279a3e084ca6b596894089a0638e68a07c945a32c9e14`.
The four wrapper files match QShop commit
`872030288e4087a578b6b89b2eef4f309b72015d` (line endings as appropriate).
The explicit existing 74 Fabric contract checks, 16 guard checks and business
notice envelope check still run. The JavaExec-only test project needs Gradle
9's `failOnNoDiscoveredTests = false` because there is no JUnit test engine,
not because an existing test failed.

The only differing JAR entry is META-INF/MANIFEST.MF; the exact four altered
tooling fields are Loom 1.10.5 -> 1.17.21, Gradle 8.12 -> 9.6.1, TinyRemapper
0.11.1 -> 0.14.0, and Loom mixin remap type mixin -> static. All 112 entries
are still present, no class/resource byte differs. The verification harness
recognizes those exact four values only on this exact target; it must not
strip or rewrite these fields on an actual packaged JAR.
