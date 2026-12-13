# QShop Sell Box · Releases / 正式版索引

Latest stable file per target, verified 2026-12-13 (UTC). / 按平台列出截至 2026-12-13（UTC）核验的最新正式版。

Choose the file for **both** your Minecraft version and loader. Install it on the client and server. Fabric requires Fabric API. Install [QShop](https://github.com/QLNPLUS/Q-shop/blob/master/RELEASES.md) for the same target first.

请按 **Minecraft 版本和加载器** 同时匹配，客户端和服务端安装同一版本。Fabric 另需 Fabric API。 请先安装对应版本的 QShop 本体。

| Minecraft | Loader | Mod | CurseForge | UTC | Source / 构建记录 |
| --- | --- | --- | --- | --- | --- |
| 1.20.1 | Forge | 2.1.0 | [#10196660](https://www.curseforge.com/minecraft/mc-mods/q-shop-addon-sellbox/files/10196660) | 2026-12-10 | [c05c9ba77](https://github.com/QLNPLUS/Q-shop-sellbox/commit/c05c9ba77fc336fbfb9d2be83407f26496c7f292) |
| 1.20.1 | Fabric | 2.1.1 | [#10213407](https://www.curseforge.com/minecraft/mc-mods/q-shop-addon-sellbox/files/10213407) | 2026-12-11 | Not pinned¹ / 未锁定¹ |
| 1.21.1 | NeoForge | 2.1.0 | [#10196666](https://www.curseforge.com/minecraft/mc-mods/q-shop-addon-sellbox/files/10196666) | 2026-12-10 | [c05c9ba77](https://github.com/QLNPLUS/Q-shop-sellbox/commit/c05c9ba77fc336fbfb9d2be83407f26496c7f292) |
| 1.21.1 | Fabric | 2.1.0 | [#10218819](https://www.curseforge.com/minecraft/mc-mods/q-shop-addon-sellbox/files/10218819) | 2026-12-11 | [04033d20e](https://github.com/QLNPLUS/Q-shop-sellbox/commit/04033d20e8bc0442e37f3f84dc70995cb05887da) |
| 26.1.2 | NeoForge | 2.1.0 | [#10196670](https://www.curseforge.com/minecraft/mc-mods/q-shop-addon-sellbox/files/10196670) | 2026-12-10 | [c05c9ba77](https://github.com/QLNPLUS/Q-shop-sellbox/commit/c05c9ba77fc336fbfb9d2be83407f26496c7f292) |
| 26.1.2 | Fabric | 2.1.0 | [#10218860](https://www.curseforge.com/minecraft/mc-mods/q-shop-addon-sellbox/files/10218860) | 2026-12-11 | [a1c1174a4](https://github.com/QLNPLUS/Q-shop-sellbox/commit/a1c1174a4ec11230d4acbad9101476ccc90da3fe) |

¹ Sell Box 2.1.1 is **Fabric 1.20.1 only**. Its original build used a local source snapshot. A later commit is not an original release revision. / 2.1.1 只适用于 Fabric 1.20.1。发布时使用本地源码快照，不用事后提交冒充构建提交。

[QShop Sell Box on CurseForge / 全部历史文件](https://www.curseforge.com/minecraft/mc-mods/q-shop-addon-sellbox/files/all)

## SHA-256

Checksums of the public JARs, not of GitHub source archives. / 下列校验值对应 CurseForge 的 JAR，不是源码压缩包。

```text
09aa2d53f65a92af8bb74e4b97e9c88aaa863bd276418851559a5e244d84259d  qshop-sellbox-forge-1.20.1-2.1.0.jar
1fe5ccd48d325f019671245021ea009073e4adac52a9f601b646e234f9ff57ee  qshop_sellbox-neoforge-1.21.1-2.1.0.jar
2dbf98fa56812258cde14ba96032c7dd539b319dd79735c8d80a67b1804dbe70  qshop_sellbox-neoforge-26.1.2-2.1.0.jar
99b865c8039391c478473778519a0fb8691d228e2d7ae1cec47e49a2fb6085ae  qshop-sellbox-fabric-1.20.1-2.1.1.jar
e03801e6de2231eba247d8c40536a3e8b18c0aebd47715cf297696c0b161327a  qshop-sellbox-fabric-1.21.1-2.1.0.jar
5bac410981026154cfd4411186cd0d8ef12a8851d0a6f100203f811838ed0bff  qshop-sellbox-fabric-26.1.2-2.1.0.jar
```

## Maintaining this index / 后续发布

1. **Publish once on CurseForge.** Check for an existing upload first. Verify the public file ID, target and downloaded SHA-256 before recording it. / 先查重，正式包只上传一次。确认公开文件的 ID、版本、加载器和下载校验值。
2. **Record on GitHub.** Update this index and add a links-only release record after verifying that no upload job can run. Include the original source revision only when proven. If the record is missing, repair the record, never re-upload the JAR. / 再更新本索引并补 GitHub 发布记录，只链接原文件。先核实不会触发再次上传。源码提交有凭据才标注；缺记录只补记录，不重传。
