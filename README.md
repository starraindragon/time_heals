# Time Heals (`time_heals`)

**中文**：一个 NeoForge 模组，作为《简单工程 EazyTAC》整合包中**时间系列装备**的前置/机制扩展。
物品本身由整合包的 KubeJS 脚本注册，本模组只补上 KubeJS 无法实现的行为：

- **混沌级伤害判定** —— 主手持有时间系列武器时，龙之进化（Draconic Evolution）将其攻击判定为混沌级；
- **时间混乱** —— 三层递进效果，第 III 层每秒造成真实伤害；
- **时间加速** —— 对准机器按快捷键，消耗时间水晶让方块实体加速运转；
- **内置指南** —— 基于 GuideME，悬停物品长按 G 直接跳转对应页面；
- **时序裁决器** —— 3×3 的一次性仪式装置，破晶、蓄能、锁定并裁决混沌守卫。

**English**: A NeoForge addon for the *time-series equipment* of the EazyTAC modpack.
Items are registered by the pack's KubeJS scripts; this mod only supplies what KubeJS cannot:
chaotic damage detection, the Time Confusion effect, block-entity time acceleration,
and an in-game GuideME guide.

- Minecraft `1.21.1` · NeoForge `21.1.248+` · Mod ID `time_heals` · Version `1.2.3`

---

## 需要哪些依赖

| 依赖 | 类型 | 用途 |
| --- | --- | --- |
| `draconicevolution` | 可选 | 混沌级伤害判定（Mixin 到 `DEDamage#getDamageLevel`）；时序裁决器的目标与伤害类型 |
| `guideme` | 可选 | 内置说明文档 |
| `jade` | 可选 | 仪式期间在 HUD 上显示「仪式进行中，无法破坏」 |
| `kubejs` | 不在编译期依赖 | 提供被强化的时间系列物品 |

缺少可选依赖时模组仍能正常加载，只是对应功能不启用。

## 功能

### 1. 混沌级伤害

DE 判定一次伤害是否为「混沌级」只看两件事：伤害类型标签，或主手物品是否实现
`IDraconicMelee`。KubeJS 物品无法实现 Java 接口，因此本模组用 Mixin 接管判定：

```java
@Inject(method = "getDamageLevel", at = @At("HEAD"), cancellable = true)
private static void time_heals$chaoticWeaponWhitelist(...) { ... }
```

白名单写在配置 `timeWeapons` 中，默认是时间系列五件套。

### 2. 时间混乱（3 层）

被时间系列武器命中的生物叠加层数：

| 层 | 效果 | 持续 |
| --- | --- | --- |
| I | 移速 -30%，受到伤害 ×1.10 | 10 秒 |
| II | 无法移动，受到伤害 ×1.32 | 30 秒 |
| III | 剥夺 AI + 无法移动，受到伤害 ×1.584，每秒损失 `max(当前生命 10%, 10)` | 60 秒 |

- 第 III 层的侵蚀伤害直接修改生命值，**无视护甲、抗性、吸收与绝大多数减伤**；
- 幻翼的飞行控制不读取 `MOVEMENT_SPEED` 属性，本模组直接修正其飞行速度：第 I 层降低 30%；第 II 层冻结移动但保留 AI（仍可攻击）；第 III 层由 `noAi` 禁止攻击并冻结移动；
- 附带粒子与自定义字幕音效（`time_erosion` / `time_barrier_break`）。

### 3. 时间加速

手持时间之剑，对准机器使用快捷键：

| 操作 | 消耗 | 效果 |
| --- | --- | --- |
| 第一次 | 1 个时间水晶 | 速度 ×2，30 秒 |
| 第二次 | 1 个时间水晶 | 速度 ×4，刷新 30 秒 |
| 之后 | 1 个时间水晶 | 剩余时间 +30 秒 |

- 实现方式与无用之物的造化垂青之杖一致：每个游戏 tick 额外调用方块实体的
  `BlockEntityTicker#tick`；没有方块实体但会随机刻的方块则额外掷随机刻；
- 被加速的方块上方显示 `×倍率 · 剩余秒数` 的悬浮文字（`Display.TextDisplay`），
  显示半径可配置，默认 5 格；
- 只有白名单 `accelerationWeapons`（默认仅 `kubejs:time_sword`）可触发。

### 4. 快捷键

| 项 | 说明 |
| --- | --- |
| 默认绑定 | **Shift + 右键** |
| 自定义 | 改键后**按下该键直接触发**，不需要再点右键 |
| 改键位置 | 选项 → 控制 → 按键绑定 → Time Heals |

客户端只在按键命中时向服务端发送 `time_heals:accelerate` 数据包，
服务端会校验距离（≤8 格）与主手物品。

### 5. 时序裁决器（1.2.0）

`time_heals:verdict_device`：3×3 底面、约 2 格高的一次性仪式装置，用来处理龙之进化的**混沌守卫**。

**结构**：中心 1 格是控制器，周围 8 格在放置时自动生成**不可见结构块**补齐底座碰撞；
破坏控制器时一并回收，玩家拆不掉结构块。

**启动**：主手持有**一整组（64 个）时间水晶**，右键机器任意部位。
创造模式不消耗；生存模式扣 64 个。

**流程**（约 47 秒）：

| 阶段 | 时长 | 表现 |
| --- | --- | --- |
| 破晶 | 35 秒 | 四柱用光点串连接混沌水晶，连 2 秒后爆炸并摧毁水晶；每破一颗亮一层环，共 14 层 |
| 蓄能 | 5 秒 | 四柱顶端向中央水晶汇聚能量束 |
| 锁定 | 5 秒 | 中央水晶向守卫发射追踪光束（岛上 256 格内可锁定） |
| 攻击 | 5 tick | 尖啸音波命中，造成 53000 混沌级伤害（连 16000 护盾 + 1000 本体一起打掉） |
| 收尾 | 2 秒 | 进度满格后自毁为**哭泣的黑曜石** |

**表现细节**：
- **仪式期间机器免疫挖掘与爆炸**，Jade 提示会显示「仪式进行中，无法破坏」；
- 底盘进度槽按阶段推进，颜色由绿渐变到红；
- 柱子上的 14 层环会一直保留到仪式结束；
- 伤害类型使用 `draconicevolution:chaos_implosion`（DE 的 chaotic 标签），忽略护盾；
- 附近仍有存活水晶时不强行处决，只造成伤害。

**配方**（模组自带，随模组安装自动生效）：

- 类型：龙之进化 **融合合成**（`draconicevolution:fusion_crafting`，`techLevel: draconic`）；
- 催化剂：神龙之力权杖 `draconicevolution:draconic_staff`；
- 基础材料：时间水晶块 ×4、充能神龙通量容器 ×2（各 ≥ 320.0 MOP）、神龙弓 ×2、神龙能量核心 ×2、满耐久/不可破坏的时间之剑 ×1；
- 能量：256,000,000；
- **按模组附加**：装了数据能源学追加「时间核心 ×4 + 极限承载接口 ×2」，装了 Powah 追加「下界电容 ×2」；
- 四套组合配方互斥（`mod_loaded` / `not(mod_loaded)` / `item_exists` 条件），任意环境只有一套生效。
- 特殊材料用自定义材料类型匹配：
  - `time_heals:full_sword` —— 时间之剑且 `damage == 0`（满耐久）或带「不可破坏」组件；
  - `time_heals:charged_capacitor` —— 指定物品且 OP 能量 ≥ `minEnergy`（用 Brandon's Core 的能量读取）。

**自毁产物**：原地变成本模组的**裁决器残骸**（`time_heals:verdict_remains`，外观是哭泣的黑曜石）。
用刷子刷约 10 次会掉出**报废的神龙权杖**（`time_heals:damage_draconic_staff`），随后方块变回普通哭泣的黑曜石。

**时序反噬**：自毁时有 **1%** 概率触发，对 5 格内所有玩家造成 53000 点 `time_heals:temporal_backlash` 伤害，
死亡信息为「您在时序反噬造成的爆炸中迷失」。

**成就**：模组自带一套进度树，见下方「成就」小节。

**模型**：读取 `assets/time_heals/models/block/verdict_device_parts.json`
（Blockbench 导出的 Java 方块模型格式），替换该 JSON 与贴图即可换模型，无需改 Java。
中央水晶按 15°/秒自旋、上下浮动总行程 1 格。

### 6. 成就

基于本模组的通用触发器 `time_heals:event`，进度树：

| 进度 | 类型 | 条件 |
| --- | --- | --- |
| 倾家荡产 | task（根） | 首次获得时序裁决器 |
| 同归于尽 | challenge | 自毁的 1% 反噬把你的命一起带走 |
| 神器的终焉 | challenge | 裁决器击杀混沌守卫（53000 混沌伤害） |
| └ 谁在哭泣？ | goal | 目睹机器自毁、化为残骸 |
| &nbsp;&nbsp;└ 回收废品 | challenge | 用刷子刷开残骸、刷出报废的神龙权杖 |
| └ 1/700 | challenge | 拾取用不可破坏之剑合成后返还的 1 耐久之剑 |
| 14次精准斩击 | goal | 破晶阶段摧毁全部 14 颗混沌水晶 |

代码侧发放：

```java
TimeAdvancements.event(player, "event_name");          // 单个玩家
TimeAdvancements.eventNearby(level, pos, 10, "name");  // 范围内玩家
```

### 7. 创造标签页

创造模式物品栏新增独立标签页**时间工程**（`itemGroup.time_heals`），只放本模组注册的物品：
时序裁决器、裁决器残骸、报废的神龙权杖。

### 8. 内置指南

基于 GuideME，内容位于 `assets/time_heals/time_heals_guide/`：

```
index.md                    首页
items/time-weapons.md       五件套总览
items/time-sword.md         时间之剑
items/time-pickaxe.md       时间之镐
items/time-axe.md           时间之斧
items/time-shovel.md        时间之锹
items/time-hoe.md           时间之锄
items/time-crystal.md       时间水晶
items/time-upgrade-template.md  时间锻造模板
blocks/time-crystal-block.md    时间水晶块
blocks/2x-time-crystal-block.md 2 重压缩时间水晶块
blocks/verdict-device.md    时序裁决器
items/time-heals-items.md   本模组物品
effects/time-confusion.md   时间混乱
mechanics/chaos-damage.md   混沌级伤害
mechanics/time-acceleration.md  时间加速
```

悬停物品**长按 G**（GuideME 默认热键）即可打开对应页面。

> 注意：指南注册必须早于资源重载的 prepare 阶段，因此是在模组构造阶段调用
> `Guide.builder(...).build()`，不要改到 `FMLClientSetupEvent`。

## 配置

`config/time_heals-common.toml`：

```toml
# 能触发混沌级伤害/时间混乱的物品白名单
timeWeapons = ["kubejs:time_sword", "kubejs:time_pickaxe", "kubejs:time_axe",
               "kubejs:time_shovel", "kubejs:time_hoe"]

# 能触发「时间加速」的物品白名单（仅时间之剑）
accelerationWeapons = ["kubejs:time_sword"]

# 加速悬浮文字的可见半径（格）
accelerationDisplayRange = 5.0
```

## 构建

需要 **JDK 21** 与 Gradle（自带 wrapper 8.8）：

```bash
./gradlew build
```

产物：`build/libs/time_heals-1.2.3.jar`

### dev 运行约定

开发环境（`runClient`）只挂载少量核心模组，且**全部来自工程内 `devmods/`**：

- 整合包里不少 jar 带中文/emoji 前缀（如 `[玉 🔍] Jade-...`），其中 emoji 经 Windows
  启动参数传递时会丢字符，模组会被静默跳过；
- 因此约定：把需要的 jar 复制到 `devmods/` 并改成**纯英文文件名**，`build.gradle` 只引用：

```groovy
runtimeOnly fileTree('devmods') { include '*.jar' }
```

当前 `devmods/` 里挂的是：龙之进化 + BrandonsCore + CodeChickenLib、KubeJS + Rhino + Architectury、
GuideME、Jade、**JEI**（用于检查融合合成配方）。

`devmods/` 仅用于本地调试，不参与发布产物，已在 `.gitignore` 中排除。

## 多人游戏

时间混乱的 Mob 效果、快捷键与加速网络包都依赖本模组：
**服务端与所有客户端都需要安装**，否则加速请求无法发出、效果 ID 客户端也不识别。

## 已知限制

- 不注册任何物品，所有时间系物品来自 KubeJS；
- 时间加速只对「注册了 `BlockEntityTicker` 的方块实体」或「会随机刻的方块」生效；
- 加速状态仅存在于内存，服务器重启后失效，需要重新施加；
- 时序裁决器是一次性的，仪式结束即变为哭泣的黑曜石；
- 附近没有混沌守卫时，裁决器的锁定/攻击阶段会空转，但机器照样消耗；
- 裁决器的伤害写入为 53000；若你改过 DE 的 `guardianShield` / `guardianHealth` 配置，需要同步调整。

## 变更记录

### 1.2.3

- 修复：幻翼不响应时间混乱减速——其 `PhantomMoveControl` 使用自己的速度字段，不读取 `MOVEMENT_SPEED` 属性，现按层数直接修正飞行速度；
- 区分：第 II 层只冻结移动、保留 AI（仍可攻击）；第 III 层仍由 `noAi` 禁止攻击，并冻结移动。

### 1.2.2

- 新增：**时间侵蚀伤害归因到玩家** —— 记录最后一次用时间武器命中该生物的玩家，侵蚀致死时 `source.getEntity()` 能拿到人，FTB Quests 等按击杀来源检测的任务可正常计数；
- 改动：记录的攻击者离线或已死亡时，退化为目标 64 格内最近的玩家（与裁决器的启动者解析同一策略）；
- 未变：侵蚀仍绕过护甲/抗性/吸收/护盾，非致死的部分不产生受伤事件。

### 1.2.1

- 修复：裁决器造成的伤害没有击杀者，FTB Quests 的「击杀生物」任务检测不到混沌守卫；
- 改动：仪式启动时会记录启动玩家，裁决伤害归因到该玩家（离线时取附近最近玩家）。

### 1.2.0

- 新增：**时序裁决器**方块（`time_heals:verdict_device`），3×3 视觉、逻辑占 1 格；
- 新增：8 个不可见结构块，补齐 3×3 底座碰撞，随控制器自动放置/回收；
- 新增：完整仪式流程（破晶 → 蓄能 → 锁定 → 攻击 → 自毁），约 47 秒；
- 新增：破晶阶段四柱连接并摧毁混沌守卫的水晶；
- 新增：蓄能阶段四柱向核心汇聚能量束；
- 新增：锁定阶段追踪混沌守卫（岛上 256 格），攻击阶段造成混沌级伤害并可能处决；
- 新增：底盘进度槽（绿→红）与柱子 14 层常驻圆环（客户端绘制）；
- 新增：仪式音效与自定义字幕（时序裁决器：破晶/蓄能/锁定/攻击/裁决、混沌水晶：爆炸）；
- 新增：一次性消耗——手持 64 个时间水晶启动，结束后自毁为哭泣的黑曜石；
- 新增：指南「时序裁决器」「本模组物品」「成就」页面；
- 新增：仪式期间机器免疫挖掘与爆炸，Jade 显示「仪式进行中，无法破坏」；
- 新增：自毁后留下可刷的裁决器残骸，刷出报废的神龙权杖；
- 新增：自毁时 1% 时序反噬（53000 伤害 + 专属死亡信息）；
- 新增：7 条成就（倾家荡产 / 同归于尽 / 神器的终焉 / 谁在哭泣？/ 回收废品 / 1/700 / 14次精准斩击）；
- 新增：创造模式独立标签页「时间工程」；
- 新增：神龙级融合合成配方，按数据能源学 / Powah 的加载情况自动附加材料（四套互斥配方）；
- 模型读取 `assets/time_heals/models/block/verdict_device_parts.json`，替换该 JSON 与贴图即可换模型；
- 中央水晶：自旋 15°/秒、上下浮动总行程 1 格（周期 2 秒）。

### 1.1.0

- 新增：对**免疫 Mob 效果**的生物（凋零、末影龙）启用独立追踪器，
  移速削减、定身、剥夺 AI 与每秒侵蚀同样生效；
- 新增：Mixin 放行这两种 BOSS 的「时间混乱」效果，Jade 可正常显示；
- 新增：锁 AI 期间手动接管 BOSS 血条（凋零 `bossEvent`、末影龙 `dragonEvent`）；
- 新增：多部位实体识别（准星命中 `EnderDragonPart` 时取本体）；
- 原因：两者的 `addEffect` 恒返回 `false`，且血条依赖自身 AI tick 更新。

### 1.0.0

- 新增：时间混乱三层效果（移速/定身/剥夺 AI + 每秒真实伤害）；
- 新增：时间系列武器在龙之进化中判定为混沌级；
- 新增：时间加速（×2 → ×4 → 续时）与悬浮文字；
- 新增：GuideME 内置指南（14 页）与可改键快捷键；
- 新增：自定义音效事件与字幕。

## 许可证

AGPL-3.0-or-later，详见 [LICENSE](LICENSE)。
