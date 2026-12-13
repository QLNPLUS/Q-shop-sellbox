# QShop Sell Box

> **[Downloads by Minecraft version & loader / 各平台正式版下载](RELEASES.md)** · CurseForge · SHA-256
> The documentation below describes an older branch. / 下文对应历史分支，最新版本请看上方索引。

QShop 1.7.0 的 Forge 1.20.1 附属模组。`qshop-sellbox-forge-1.20.1-1.7.1.jar` 需要和 QShop 一起放入 `mods`。

## 功能

- 自动售货箱有 27 个物品槽，第一页用于放入待售物品。
- 使用 `/sellbox` 指令可打开临时出售界面：仅物品页、无归属页签、无间隔设置，关闭界面时出售，未定价物品退回背包。
- 第二页显示归属玩家头像、名字和 UUID，可从所有登录过服务器的玩家中选择归属。
- 第二页可勾选“仅归属玩家可打开容器”，启用后其他玩家无法打开或认领该售货箱。
- 出售模式和间隔保存在每个容器中：`自动间隔` 支持输入数值并切换秒、分、小时、游戏日，`关闭 GUI 时出售` 在容器 GUI 关闭时出售。
- 归属使用 UUID 保存，并记录所有登录过服务器的玩家 UUID 和最新名字。
- 归属者离线时收益通过 QShop 的 UUID 货币 API 直接写入对应玩家的钱包数据，登录后由 QShop 正常读取并同步。
- 物品 tooltip 会显示服务端同步的售价和货币 ID。
- GUI 使用可替换的 PNG 材质：`src/main/resources/assets/qshop_sellbox/textures/gui/`。其中 `tabs.png` 按原版创造模式图集布局生成，单个页签为 `26x32`，状态行依次为顶部未选中、顶部选中、底部未选中、底部选中；`input.png` 和 `input_focus.png` 分别是输入框普通与激活材质。

## 配置

这是 Forge `COMMON` 配置，首次启动后生成：

```text
config/qshop_sellbox-common.toml
```

示例：

```toml
defaultCurrency = "coins"
priceRules = [
  "minecraft:iron_ingot|2|coins",
  "minecraft:diamond|100|coins",
  "minecraft:diamond|120|coins|{rarity:rare}"
]
nbtMultipliers = [
  "{rarity:rare}|1.2",
  "{quality:refined}|1.1",
  "minecraft:diamond|{rarity:rare,quality:refined}|1.15"
]
showPriceTooltip = true
priceTooltipCurrencies = ["coins"]
```

`priceRules` 格式为 `物品 ID|价格|货币 ID[|NBT]`。`nbtMultipliers` 的 `NBT|倍率` 是通用规则，会匹配所有带有这组 NBT 的物品；`物品 ID|NBT|倍率` 只匹配指定物品。NBT 支持一条规则中写多个字段，使用子集匹配。多个匹配规则会相乘，例如 `rarity:rare` 和 `quality:refined` 同时命中时会得到 `1.2 * 1.1`。

`showPriceTooltip` 控制是否显示售价；`priceTooltipCurrencies` 按货币 ID 筛选提示，例如只显示 `coins`。列表留空时显示所有货币，配置非空列表后只显示其中列出的货币；静态价格和 KubeJS 动态价格都适用。

物品 NBT 的键和值使用 Minecraft SNBT 写法，例如 `{rarity:'rare',quality:'refined'}`。配置中的 `|` 是字段分隔符，因此不要在 NBT 值中使用未转义的 `|`。

## KubeJS 价格

推荐使用一个通用价格函数。函数在服务端执行，`event.item` 是当前待出售的物品，函数返回值就是最终单价；不需要为每种 NBT 单独注册静态规则：

```js
SellBox.price(event => {
  const item = event.item
  let price = 1000
  let currency = 'coins'
  const nbt = item.nbt

  if (nbt && nbt.rarity == 'rare') {
    price *= 1.2
  }

  if (nbt && nbt.quality == 'refined') {
    price *= 1.1
  }

  return {
    price: price,
    currency: currency
  }
})
```

`event.item` 是脚本友好的物品视图，`event.item.id`、`event.item.count`、`event.item.damage`、`event.item.maxDamage` 和 `event.item.nbt` 可直接读取；NBT 会递归转换为 JavaScript 对象和数组，因此可以按任意多个字段组合计算价格。也可以使用 `SellBox.priceFunction(callback)` 或 `SellBox.dynamicPrice(callback)`，它们与上面的写法相同。需要指定回调使用的货币时，可传第二个参数，例如 `SellBox.priceFunction(callback, 'coins')`；省略时使用配置中的 `defaultCurrency`。

排查价格脚本时，可以在 `config/qshop_sellbox-common.toml` 临时开启 `debugDynamicPrice = true`，日志会记录原始物品 NBT、脚本看到的 `rarity`/`Damage` 和最终返回值。调试完成后建议关闭。

回调应返回 `{ price, currency }`，其中 `price` 是最终单价，`currency` 是 QShop 使用的货币 ID。为兼容简单写法，也可以只返回数字，此时使用配置中的 `defaultCurrency`。

动态函数的结果在服务端计算，容器出售时直接使用该结果。客户端显示价格时会把物品和完整 NBT 发回服务端查询，再显示服务端返回的价格，不会在客户端执行 KubeJS 脚本。动态函数存在时，它是唯一价格来源；没有动态函数时才使用配置文件的 `priceRules` 和 `nbtMultipliers`。

客户端脚本也可以异步查询与售货箱相同的最终价格。`result` 为 `null` 表示没有匹配价格；否则包含 `result.price` 和 `result.currency`：

```js
ItemEvents.tooltip(event => {
  event.addAdvanced(/minecards:card_/, (item, advanced, text) => {
    SellBox.queryPrice(item, result => {
      if (result) {
        text.add(`售价: ${result.price} ${result.currency}`)
      }
    })
  })
})
```

静态价格会直接回调；动态价格第一次查询需要等待服务端响应，之后会使用客户端缓存。客户端脚本不能把服务端脚本中的 `global` 变量直接当作本地变量读取。

物品出售完成后，服务端脚本可以监听出售事件：

```js
SellBoxEvents.afterSell(event => {
  const item = event.item
  const player = event.player
  const level = event.level
  const itemPrice = event.itemPrice
  const currency = event.currency

  if (player) {
    console.log(`${player.getGameProfile().getName()} sold ${item.count}x ${item.id}`)
  }
})
```

`itemPrice` 是该物品的单价，`currency` 是货币 ID。事件在物品扣除并完成入账后触发；归属玩家离线时 `player` 为 `null`，但维度和物品信息仍然可用。

修改脚本后使用 KubeJS 的服务器重载流程，Java 插件首次安装或升级仍需要重启。
