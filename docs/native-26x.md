# Sell Box · 26.2–26.4

For 2.2.0-beta.1 market configuration, settlement and rollback, see the [market guide](markets.md). The following port details describe the 2.1.2-beta.1 baseline, not additional KubeJS support.

Six beta builds for Minecraft Java 26.2, 26.3 and 26.4. Each requires Java 25 and QShop 2.3.3-beta.1 or later in the 2.x series.
No cross-version world migration, NeoForge to Fabric data transfer, or legacy KubeJS behavior
is implied. Keep real saves separate. Install one matching QShop core and one matching
Sell Box on both sides. Requester is independent and optional.

| Minecraft | Fabric API (Loader 0.20.1) | NeoForge | Jade API pins (Fabric / NeoForge) |
| --- | --- | --- | --- |
| 26.2 | 0.161.2+26.2 | 26.2.0.95 | 26.2.11 / 26.2.10 |
| 26.3 | 0.169.4+26.3 | 26.3.0.118 | 26.3.5 / 26.3.5 |
| 26.4 | 0.169.4+26.4 | 26.4.0.31-beta | 26.4.1 / 26.4.1 |

**NeoForge 26.4 client:** leave Jade 26.4.1 out of this profile.
That Jade build loads on the dedicated server, but its own client initialization
references the unavailable `CustomizeGuiOverlayEvent$BossEventProgress` type
on NeoForge 26.4.0.31-beta. No Jade binary is included in Sell Box.

## Building

Use JDK 25 and each module's wrapper. Example in `platforms/fabric-26.4`:

```text
./gradlew --no-daemon check build -Pqshop_jar=/absolute/path/qshop-fabric-26.4-2.3.3-beta.1.jar
```

On Windows use `gradlew.bat`. For NeoForge, `CI=true` selects ModDev's patched binary
workflow. The build checks native loader/MC metadata, JDK 25 bytecode and exact core version
(default 2.3.3-beta.1, overridable with `-Pqshop_version=...`); an optional
`-Pqshop_sha256=...` locks its bytes. Jade is compile-only, pinned by Modrinth version ID.
An optional `-Pjade_jar=/absolute/path/...` must match the pinned SHA-512. No dependency
is embedded. No JEI, KubeJS, FTB or EMI integration is required or certified by this matrix.

## Runtime

- Fabric: `config/qshop_sellbox.json`, Fabric Transfer API over the owned vanilla container.
- NeoForge: `config/qshop_sellbox-common.toml`; the LOCAL configuration type is used from
  26.3 on. Item capability exposes a native resource handler over the same slots.
- `/sellbox` checks the current server setting at execution time. When enabled,
  `commandRequiresPermission` requires gamemaster permission. The command may still be
  visible in suggestions; 26.4 does not accept arbitrary runtime command-tree predicates.
- One 27-slot inventory backs both menus and automation. The physical box is server-owned;
  packets must match the actual open menu ID, position, range, world and inventory.
  An owner-only box does not allow public claiming. The original public-box Claim rule
  remains unchanged. Unconfirmed credit stops further settlement; rejected stock remains.
- For an offline NeoForge wallet the owner must already have a player file in that world.
  A never-seen UUID is not a funded player. Fabric uses world-owned wallets.

## Implementation and QA scope

`common` remains Java 17 loader-neutral. `platforms/native-26x` is the native source
set only for these six targets, including MC-specific adapters and data resources.
26.4 uses a separate screen registry, native slot sections, slot widgets, and the
new GUI pipeline. 26.2/26.3 keep the older screen callback contract.
All modules use the native left-button and Return constants. Do not forward SDL
`keycode()` as the physical key or assume button zero is the left mouse button.

Fabric `check` includes native inventory, serialization, pricing, config and packet checks.
NeoForge `check` runs pure credit tests; its registry bootstrap needs a live FML instance.
The external integration harness runs the exact distribution JARs on fresh loopback
dedicated worlds without Jade, then the same worlds with Jade. Cases include claim/owner
and distance, custom-data and plain prices, exact/zero/precision credit, unpriced returns,
duplicate virtual-menu close, two-way hopper transfer and a 21-tick setting across restart.
This is not a production deployment or a cross-version save test.
