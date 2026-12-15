# Sell Box 1.21.1 NeoForge｜独立市场与 KubeJS

这是开发版接口，其他版本不能直接照搬。只想改价用方式 A；整合包作者需要脚本控制用方式 B。两种方式都能**独立建市场和绑定收购规则**。无需 QShop 商店条目、Requester 或在线玩家来维护市场，钱包结算仍由 QShop 负责。

## A. 只用配置文件

停服后在 `config/qshop_sellbox-common.toml` 中替换同名列表。保留文件的其他设置，不要重复定义键，也不要将配置片段直接覆盖整个文件。

```toml
markets = ['{"marketId":"lastone:iron_ingot","referenceTrades":100,"dropPercent":5,"minPricePercent":40,"recoveryInterval":1800,"recoveryPercent":5,"randomAmplitudePercent":3,"randomInterval":1800}']
marketRules = ['minecraft:iron_ingot|100|coins|lastone:iron_ingot|16']
```

`marketRules` 每条依次是 **物品 ID | 每份基准价 | 币种 | 市场 ID | 每份物品数 | 可选匹配 NBT**。上面是 16 个铁锭一份，整份合计 100 coins，而非每个 100。旧 `priceRules` 可继续写固定价。为避免歧义，不要对同一匹配条件同时声明互相冲突的固定价和市场价。

## B. 只用脚本

把 [sellbox_market.js](../examples/kubejs/server_scripts/sellbox_market.js) 放在 `kubejs/server_scripts/`。不需要在 TOML 里预先建市场或写绑定。下面是同等写法，和示例二选一：

```js
const id = 'lastone:iron_ingot'
if (!SellBox.market(id, {
  referenceTrades: 100, dropPercent: 5, minPricePercent: 40,
  recoveryInterval: 1800, recoveryPercent: 5,
  randomAmplitudePercent: 3, randomInterval: 1800
})) throw Error('Invalid market: ' + id)

if (!SellBox.item('minecraft:iron_ingot').price(100, 'coins').market(id, 16).add()) {
  throw Error('Invalid Sell Box binding')
}
```

`.market(id)` 不写数量时默认每份 1 个；`.market(id, 16)` 的数量必须是正整数，不能写 1.5。市场挂在 `.price(...)` 基准价上，不能直接挂在 `.multiplier(...)` 上。原有的 NBT 子集和倍率匹配仍然适用。绑定市场的条目使用市场定价，不再由旧全局 `SellBox.priceFunction(...)` 回调覆盖。

## C. 文件 + 脚本混用

例如在 A 的基础上，只把跌价门槛改成 200 份，其余六个参数和物品绑定沿用文件：

```js
SellBox.market('lastone:iron_ingot', { referenceTrades: 200 })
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
  if (s.valid) console.info(s.marketId + ': ' + s.totalTrades + ' bundles, trend ' + s.trendPercent + '%, random ' + s.randomPercent + '%')
})
```

`afterSell` 是已售物品通知，不是每份只触发一次的市场统计事件。应读取 `s.totalTrades`，不要另加一次成交计数。

## 参数速查

| 字段 | 默认值 | 解释 |
|---|---:|---|
| `referenceTrades` | 100 | 每档成交份数，正整数 |
| `dropPercent` | 5 | 满一档减少的基准价百分点，0 至 100 |
| `minPricePercent` | 40 | 最终报价下限，占基准价的 0.01% 至 100% |
| `recoveryInterval` | 1800 | 无成交多久恢复一次，正整数秒 |
| `recoveryPercent` | 5 | 每次恢复的基准价百分点，0 至 100 |
| `randomAmplitudePercent` | 0 | 每期相对趋势价的随机幅度，0 至 99.99%，0 关闭 |
| `randomInterval` | 1800 | 波动时段长度，正整数秒 |

百分数最多两位小数，例：`3` 表示 3%。时长按每 20 个游戏 tick 为一秒，关服不推进。随机数按世界、市场 ID 和时段计算，不因玩家、箱子、维度、查询次数或重启重抽。时间段切换或修改随机参数后允许出现新值。

状态里除了参数还有 `marketId`、`valid`、`paused`（暂停时不要依据此快照结算）、`totalTrades`（总成交份数）、`progress`（本档已成交份数）、`remaining`（本档还可卖多少份）、`trendPercent`（趋势价相对基准价的百分比）和 `randomPercent`（本期随机浮动百分比）。

客户端 `SellBox.queryPrice(stack, callback)` 仍然返回 `price` 和 `currency`。若回调参数带 `marketId`，`price` 为每份单价，还可读 `bundleSize`（每份物品数）、`remaining`（本档剩余份数）、`available`（可凑的整份数）、`batch`（预计本批实际成交份数）和 `proceeds`（本批预计总收益）。`stale` 为真时等待新报价，`paused` 为真时不展示可售收益。该查询只用于预览，不锁价、不扣物品。

## 数量与结算示例

假定关闭随机，16 个铁锭一份，每份基准 100，4 份一档、每档跌 5 个百分点。全服共用同一个市场：

1. 箱 A 放 50 个，成交 3 份，到账 300，剩 2 个。
2. 箱 B 放 34 个，虽然能凑 2 份，但离跌价只差 1 份。本批成交 1 份，到账 100，剩 18 个。
3. 定时箱下次执行时，剩余 18 个成交 1 份，到账 95，余 2 个。输入、预览或失败交易不会累加成交量。

相同 ID 只共享档位、进度和随机倍率，不强制每条规则使用相同单价或每份数量。若想让不同交易对市场造成相当的影响，请按相同价值量设计每份数量。不同市场可分开定价。

## English quick reference

On NeoForge 1.21.1, either edit the two top-level TOML lists above or install the standalone example under `kubejs/server_scripts/`. You still need QShop for wallet settlement. The base amount is **per bundle**. Use `SellBox.market(id, patch)` to define or partially override numeric terms. The interval unit is 20 server ticks, not wall-clock time. `SellBox.clearMarketOverride(id)` removes all scripted terms for this ID, not its history. `SellBox.marketState(id)` returns a snapshot: check `valid` before reading live values. Scripted terms and market bindings are rebuilt at server-script reload. All boxes in the same save share each market ID. The file is never rewritten by the script API.
