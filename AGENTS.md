# QShop Sell Box multiversion workspace

This isolated integration branch does not replace, retag, or publish any legacy branch.
Keep the README source-provenance table accurate. The old standalone branch instructions
remain in those branches and must not be copied blindly into this layout.

- Each `platforms/<loader>-<minecraft>` project has its own Gradle wrapper and loader
  metadata. Run that wrapper from that directory, with matching JAVA_HOME and an
  exact same-loader QShop JAR supplied via `-Pqshop_jar`.
- Shared Java sources in `common/src/main/java` are Java 17 loader-neutral. Put
  native Minecraft stacks, registries, menus, permissions, storage, payloads
  and loader lifecycle hooks in the matching module. Shared textures and
  translated text reside in `common/src/main/resources`; module-native recipe,
  loot and model additions stay in that module.
- Preserve mod/block/menu IDs, block/data schemas, idempotent exact credit,
  rejection retention, and the authoritative owner/world handlers. No platform
  may remove items until the native wallet confirms full settlement.
- Test isolated worlds; never launch user's real saves, push, tag, or upload
  unless separately requested. Add verification from each real target, never
  infer one loader from another. The old standalone workflows are not active here.
