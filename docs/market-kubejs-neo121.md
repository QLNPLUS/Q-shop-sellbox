# Sell Box 2.2.0-beta.1｜独立市场与 KubeJS

适用范围见[版本表及 JSON 示例](markets.md)。下文配置示例使用 Forge / NeoForge 的 TOML；Fabric 请改用 JSON。只想改价用方式 A；整合包作者需要脚本控制用方式 B。两种方式都能**独立建市场和绑定收购规则**。无需 QShop 商店条目、Requester 或在线玩家来维护市场，钱包结算仍由 QShop 负责。

## A. 只用配置文件

停服后在 `config/qshop_sellbox-common.toml` 中替换同名列表。保留文件的其他设置，不要重复定义键，也不要将配置片段直接覆盖整个文件。

```toml
markets = ['{"marketId":"lastone:iron_ingot","referenceItems":100,"dropPercent":5,"minPricePercent":40,"recoveryInterval":1800,"recoveryPercent":5,"randomAmplitudePercent":3,"randomInterval":1800}']
marketRules = ['minecraft:iron_ingot|100|coins|lastone:iron_ingot']
```

`marketRules` 的字段为 **物品 ID | 基准单价 | 币种 | 市场 ID | 可选匹配 NBT**。这里每个铁锭的原价是 100 coins；没有数量字段。旧 `priceRules` 继续写固定单价。不要为同一匹配条件重复声明不同基础价。

## B. 只用脚本

把 [sellbox_market.js](../examples/kubejs/server_scripts/sellbox_market.js) 放在 `kubejs/server_scripts/`。不需要在 TOML 里预先建市场或写绑定。下面是同等写法，和示例二选一：

```js
const id = 'lastone:iron_ingot'
if (!SellBox.market(id, {
  referenceItems: 100, dropPercent: 5, minPricePercent: 40,
  recoveryInterval: 1800, recoveryPercent: 5,
  randomAmplitudePercent: 3, randomInterval: 1800
})) throw Error('Invalid market: ' + id)

if (!SellBox.item('minecraft:iron_ingot').price(100, 'coins').market(id).add()) {
  throw Error('Invalid Sell Box binding')
}
```

`.market(id)` 绑定 `.price(...)` 的单件基准价，不能直接挂在 `.multiplier(...)` 上。支持原来的 NBT 子集和倍率匹配。市场条目不再由旧全局 `SellBox.priceFunction(...)` 覆盖。dev.1 的含数量写法会被拒绝；请先换算单价和调价门槛，见 [Forge 试装说明](market-install-forge120-zh.md) 或 [NeoForge 试装说明](market-install-neo121-zh.md)。

## C. 文件 + 脚本混用

例如在 A 的基础上，只把跌价门槛改成 200 件，其余六个参数和物品绑定沿用文件：

```js
SellBox.market('lastone:iron_ingot', { referenceItems: 200 })
```

- `SellBox.market(id, patch)`：新增或按字段更新。未设置的字段沿用同 ID 已生效的脚本字段、文件值或默认值。提交成功返回 `true`；空对象、未知参数、非数字或越界值返回 `false`，本次调用不替换已生效的字段。
- `SellBox.clearMarketOverride(id)`：清掉这个 ID 的**全部脚本参数**，不删除卖出规则或世界进度。存在文件定义时回到文件参数；纯脚本市场会失去定义，该市场绑定的规则暂停，重新建市场后可继续。
- `SellBox.marketState(id)`：读取独立快照。在服务端已加载世界的事件里访问；未知市场返回空映射，未准备好时不要使用价格。脚本改动快照不改实际市场。
- `/reload` 重新执行服务端脚本时，先清除上一轮的脚本市场参数和脚本市场绑定，再重新声明。脚本中删掉的定义不会保留。脚本报错不等同于整份脚本回滚。世界成交量不会因重载而重置。换存档不会继承另一个世界的市场进度。
- 在支持 KubeJS 的服务端，以上写入操作仅开放给 `server_scripts`。不要把市场脚本放进 `client_scripts` 或 `startup_scripts`，也不要在每 tick 重注册规则。脚本覆盖不写回 TOML。

```js
SellBoxEvents.afterSell(e => {
  if (e.item.id !== 'minecraft:iron_ingot') return
  let s = SellBox.marketState('lastone:iron_ingot')
  if (s.valid) console.info(s.marketId + ': ' + s.totalItems + ' items, trend ' + s.trendPercent + '%, random ' + s.randomPercent + '%')
})
```

`afterSell` 是已售物品通知。读取 `s.totalItems` 即可获取累计件数，不要再按回调次数加总。

## 参数速查

| 字段 | 默认值 | 解释 |
|---|---:|---|
| `referenceItems` | 100 | 每档售出件数，正整数。接受旧名 `referenceTrades`，单位也是件 |
| `dropPercent` | 5 | 满一档减少的基准价百分点，0 至 100 |
| `minPricePercent` | 40 | 最终报价下限，占基准价的 0.01% 至 100% |
| `recoveryInterval` | 1800 | 无成交多久恢复一次，正整数秒 |
| `recoveryPercent` | 5 | 每次恢复的基准价百分点，0 至 100 |
| `randomAmplitudePercent` | 0 | 每期相对趋势价的随机幅度，0 至 99.99%，0 关闭 |
| `randomInterval` | 1800 | 波动时段长度，正整数秒 |

百分数最多两位小数，例：`3` 表示 3%。时长按每 20 个游戏 tick 为一秒，关服不推进。随机数按世界、市场 ID 和时段计算，不因玩家、箱子、维度、查询次数或重启重抽。时间段切换或修改随机参数后允许出现新值。

状态中除了参数，还有 `marketId`、`valid`、`paused`（暂停时不要据此结算）、`totalItems`（总售出件数，旧别名 `totalTrades`）、`progress`（本档已售件数）、`remaining`（本档剩余件数）、`trendPercent`（趋势价相对基准价的百分比）和 `randomPercent`（本期随机浮动百分比）。

客户端 `SellBox.queryPrice(stack, callback)` 回调提供 `price`（单价）和 `currency`。若带 `marketId`，还可读 `originalPrice`、`changePercent`（以实际可付单价和原价计算，例：-5 表示跌 5%）、`stale` 和 `paused`。报价过期或暂停时不要展示可售收益。查询只用于预览，不锁价、不扣货。

## 数量与结算示例

假设随机关闭，铁锭原价每个 100，64 件调价一次，每次下跌 5 个百分点。玩家 A、B 共用同一市场：

1. 箱 A 卖 50 个，到账 5,000。离调价还差 14 件。
2. 箱 B 放 34 个。本批按 100 卖出 14 个，到账 1,400，剩 20 个。
3. 箱 B 下次执行按 95 卖出 20 个，到账 1,900。没有最低出售数量，单个也能卖。

同一 ID 共享进度、趋势和随机倍率，但各物品可设不同单价。每个成功售出的物品贡献 1 件；不同市场可单独定价。原价与现价均按货币精度计算后再比较，涨跌幅最多显示两位小数。

## English quick reference

See the [support matrix](markets.md). Edit the server configuration (TOML on Forge/NeoForge; JSON on Fabric), or on a supported KubeJS target install the standalone example under `kubejs/server_scripts/`. You still need QShop for wallet settlement. The base amount is **per individual item**. The volume threshold is `referenceItems`; `totalItems` counts successful sales by item count, not stacks or clicks. Use `SellBox.market(id, patch)` to define or partially override numeric terms. The interval unit is 20 server ticks, not wall-clock time. `SellBox.clearMarketOverride(id)` removes all scripted terms for this ID, not its history. `SellBox.marketState(id)` returns a snapshot: check `valid` before reading live values. Scripted terms and market bindings are rebuilt at server-script reload. All boxes in the same save share each market ID. The file is never rewritten by the script API.
