# EasyLevels

简单、高自定义的 Minecraft 职业等级插件。支持 Paper **1.18 - 1.21+**，兼容 **Folia**。

---

## 功能一览

- 无限自定义职业，每个职业一个 YAML 文件
- **12 种**经验获取方式（破坏/放置方块、击杀生物、钓鱼、合成、附魔、酿造、熔炼、交易、繁殖、剪羊毛、挤牛奶）
- **CraftEngine 兼容**：支持 CraftEngine 自定义方块和物品的经验获取
- 升级奖励：指令 / 金币(Vault) / 点券(PlayerPoints) / 属性加成 / 权限
- 可选降级机制：经验减少时自动降级并收回属性和权限
- 防刷冷却系统（击杀同一玩家、同一位置方块、以及各行为独立冷却）
- 存储：SQLite（单服）或 MySQL + Redis（群组跨服）
- PlaceholderAPI 变量支持
- 多语言（中/英），使用 **MiniMessage** 格式
- Folia 兼容（运行时检测 + 调度适配层）

---

## 依赖

| 依赖 | 必需 | 说明 |
|------|------|------|
| Paper 1.18+ | **必需** | 运行平台（不支持纯 Spigot） |
| Vault | 可选 | 金币奖励 |
| PlayerPoints | 可选 | 点券奖励 |
| PlaceholderAPI | 可选 | 变量支持 |
| CraftEngine | 可选 | 自定义方块/物品兼容 |

---

## 安装

1. 将 `EasyLevels-*.jar` 放入 `plugins/` 文件夹，启动服务器
2. 编辑 `plugins/EasyLevels/config.yml` 配置数据库等设置
3. 在 `plugins/EasyLevels/jobs/` 中添加或编辑职业配置
4. `/el reload` 重载

---

## 如何添加一个新职业

**只需三步：**

### 第一步：创建职业文件

在 `plugins/EasyLevels/jobs/` 目录下新建一个 `.yml` 文件。**文件名就是职业 ID**（不含 `.yml` 后缀）。

例如新建 `miner.yml`，职业 ID 就是 `miner`，对应权限节点为 `easylevels.jobs.miner`。

### 第二步：编写职业配置

```yaml
# plugins/EasyLevels/jobs/miner.yml

display-name: "<aqua>矿工"
description: "挖掘矿石获取经验"

max-level: 5

# 各等级所需的累计总经验
levels:
  1: 0
  2: 200
  3: 600
  4: 1200
  5: 2000

# 经验来源（12 种可选，按需填写，不需要的不写即可）
# 原版方块/物品：使用 Bukkit Material / EntityType 枚举名
# CraftEngine 自定义方块/物品：使用命名空间ID（如 "mynamespace:custom_ore"）
exp-sources:
  break-block:
    DIAMOND_ORE: 20
    DEEPSLATE_DIAMOND_ORE: 20
    IRON_ORE: 8
    COAL_ORE: 3
    "mynamespace:mythril_ore": 30       # CraftEngine 自定义方块示例

# 升级奖励（按等级配置，不需要的等级不写即可）
rewards:
  3:
    commands:
      - "give %player% iron_ingot 16"
    money: 200.0
    messages:
      - "<gold>恭喜升到 <yellow>3 <gold>级！获得 16 个铁锭！"
  5:
    commands:
      - "give %player% diamond 5"
    money: 1000.0
    points: 100
    attributes:
      GENERIC_MAX_HEALTH: 4.0
      GENERIC_ARMOR: 2.0
    permissions:
      - "easylevels.master.miner"
    messages:
      - "<gold>恭喜达到最高等级！获得属性加成和大师权限！"
```

### 第三步：给玩家权限并重载

1. 通过权限插件给玩家 `easylevels.jobs.miner` 权限（玩家拥有此权限后，该职业的经验获取才会生效）
2. 执行 `/el reload`

**一个玩家可以同时拥有多个职业权限，各职业独立计算经验和等级。**

---

## 12 种经验来源

在职业文件的 `exp-sources` 下配置。格式为 `物品/实体名: 经验值`。

- 原版物品/方块：使用 [Bukkit Material](https://hub.spigotmc.org/javadocs/bukkit/org/bukkit/Material.html) 或 [EntityType](https://hub.spigotmc.org/javadocs/bukkit/org/bukkit/entity/EntityType.html) 枚举名（如 `WHEAT`、`ZOMBIE`）
- CraftEngine 自定义内容：使用命名空间 ID（如 `"mynamespace:custom_block"`），需用引号包裹

| YAML 键名 | 说明 | 键值格式 | 示例 |
|-----------|------|---------|------|
| `break-block` | 破坏方块 | `材料名: 经验` | `WHEAT: 5` |
| `place-block` | 放置方块 | `材料名: 经验` | `WHEAT_SEEDS: 1` |
| `kill-entity` | 击杀生物 | `实体名: 经验` | `ZOMBIE: 10` |
| `feed-animal` | 繁殖动物 | `实体名: 经验` | `COW: 3` |
| `fish` | 钓鱼 | `材料名/自定义ID/any: 经验` | `COD: 5` |
| `craft` | 合成物品 | `材料名/any: 经验` | `BREAD: 3` |
| `enchant` | 附魔 | `材料名/any: 经验` | `any: 15` |
| `brew` | 酿造 | `any: 经验` | `any: 10` |
| `smelt` | 熔炼（熔炉取出） | `材料名/any: 经验` | `BAKED_POTATO: 2` |
| `trade` | 村民交易 | `any: 经验` | `any: 8` |
| `shear` | 剪羊毛 | `实体名: 经验` | `SHEEP: 2` |
| `milk` | 挤牛奶 | `COW: 经验` | `COW: 2` |

> `any` 表示不区分具体类型，只要触发该行为就给经验。

---

## CraftEngine 兼容

安装 [CraftEngine](https://github.com/Xiao-MoMi/craft-engine) 后，EasyLevels 会自动检测并启用兼容。

在职业配置的 `exp-sources` 中，使用 CraftEngine 的命名空间 ID（`namespace:path` 格式）即可：

```yaml
exp-sources:
  break-block:
    WHEAT: 5                              # 原版方块
    "mynamespace:magic_crop": 15          # CraftEngine 自定义方块
  fish:
    COD: 5                                # 原版鱼
    "customfishing:carp_fish": 12         # CraftEngine 自定义鱼
  craft:
    BREAD: 3                              # 原版物品
    "mynamespace:magic_bread": 20         # CraftEngine 自定义物品
  place-block:
    "mynamespace:seed_block": 2           # CraftEngine 自定义方块
```

**规则：**
- 含 `:` 的 key 会被识别为 CraftEngine 自定义 ID
- 不含 `:` 的 key 按原版 Material 枚举名处理
- 两种可以在同一个配置中混用
- CraftEngine 未安装时，自定义 ID 的配置会被自动忽略，不会报错

---

## 奖励系统

在职业文件的 `rewards` 下按等级配置。每个等级可包含以下字段（全部可选）：

```yaml
rewards:
  5:  # 达到 5 级时
    commands:       # 以控制台身份执行的指令列表，支持 %player% / {player} / {level} / PAPI 变量
      - "give %player% diamond 5"
    money: 500.0    # Vault 金币
    points: 50      # PlayerPoints 点券
    attributes:     # 属性加成（增量，会累加到 baseValue 上）
      GENERIC_MAX_HEALTH: 2.0
    permissions:     # 授予的权限节点
      - "easylevels.vip.farmer"
    messages:        # 发送给玩家的消息（MiniMessage 格式）
      - "<gold>恭喜升级！"
```

**重要语义：**
- `commands` / `money` / `points` / `messages`：升级时**一次性**发放，降级时**不会收回**
- `attributes`：升级时**增加** baseValue，降级时**扣减**回来。跨服时根据等级和配置**重新计算增量**并应用（增量模式，不依赖快照）
- `permissions`：升级时授予，降级时撤回。加入服务器时根据当前等级重新计算授予

---

## MiniMessage 消息格式

所有语言文件和 rewards 中的 messages 使用 [MiniMessage](https://docs.advntr.dev/minimessage/format.html) 格式。

### 常用标签

| 标签 | 效果 | 示例 |
|------|------|------|
| `<green>` | 绿色文字 | `<green>获得经验！` |
| `<yellow>` | 黄色文字 | `<yellow>100` |
| `<red>` | 红色文字 | `<red>错误！` |
| `<gold>` | 金色文字 | `<gold>恭喜！` |
| `<gray>` | 灰色文字 | `<gray>[前缀]` |
| `<bold>` | 粗体 | `<bold>重要</bold>` |
| `<italic>` | 斜体 | `<italic>提示</italic>` |
| `<rainbow>` | 彩虹渐变 | `<rainbow>彩虹文字</rainbow>` |
| `<gradient:red:blue>` | 渐变色 | `<gradient:red:blue>渐变</gradient>` |
| `<color:#FF5555>` | HEX 颜色 | `<color:#FF5555>自定义颜色` |
| `<hover:show_text:'提示'>` | 悬浮文字 | `<hover:show_text:'详情'>悬浮</hover>` |
| `<click:run_command:'/el'>` | 点击执行 | `<click:run_command:'/el'>点我</click>` |

### 语言文件示例

```yaml
# plugins/EasyLevels/lang/zh.yml
prefix: "<gray>[<green>EasyLevels<gray>] "
exp-gain-actionbar: "<green>+{amount} 经验 <gray>({job})"
level-up: "{prefix}<gold>恭喜！你的 <yellow>{job} <gold>职业升到了 <yellow>{level} <gold>级！"
```

### 插件变量

在消息中使用 `{xxx}` 格式的插件内部变量：

| 变量 | 说明 |
|------|------|
| `{prefix}` | 前缀（自动插入） |
| `{player}` | 玩家名称 |
| `{job}` | 职业显示名称 |
| `{level}` | 等级 |
| `{amount}` | 数量 |

PlaceholderAPI 的 `%xxx%` 变量也可以在消息中混用。

`rewards.commands` 也支持 PlaceholderAPI 变量。例如：

```yaml
commands:
  - "chunkworld fish add %chunkworld_world% carp_fish 10"
```

---

## 指令

所有指令需要 `easylevels.admin` 权限（默认 OP）。主命令 `/easylevels`，别名 `/el`。

| 指令 | 说明 |
|------|------|
| `/el reload` | 重载所有配置 |
| `/el jobs <职业> <玩家> exp add <数量>` | 增加经验 |
| `/el jobs <职业> <玩家> exp reduce <数量>` | 减少经验 |
| `/el jobs <职业> <玩家> exp set <数量>` | 设置经验 |
| `/el jobs <职业> <玩家> level add <数量>` | 增加等级 |
| `/el jobs <职业> <玩家> level reduce <数量>` | 减少等级 |
| `/el jobs <职业> <玩家> level set <数量>` | 设置等级 |

所有指令支持 Tab 自动补全。

---

## 权限

| 权限 | 说明 | 默认 |
|------|------|------|
| `easylevels.admin` | 管理员指令 | OP |
| `easylevels.jobs.<职业ID>` | 允许玩家在该职业获取经验 | 无 |

---

## PlaceholderAPI 变量

| 变量 | 说明 |
|------|------|
| `%easylevels_jobs_number%` | 已加入的职业数量 |
| `%easylevels_jobs_<职业ID>_level%` | 指定职业等级 |
| `%easylevels_jobs_<职业ID>_exp%` | 指定职业当前经验 |
| `%easylevels_jobs_<职业ID>_nextexp%` | 距下一级还需经验（满级显示 `MAX`） |

---

## 配置文件详解

### config.yml

```yaml
# 数据库配置
database:
  type: "sqlite"           # sqlite 或 mysql
  # 以下仅 mysql 模式需要
  host: "localhost"
  port: 3306
  database: "easylevels"
  username: "root"
  password: "password"
  table-prefix: "el_"     # 群组服使用相同前缀共享数据
  pool-size: 10

# Redis（仅 mysql 模式有效，群组服建议开启）
redis:
  enabled: false
  host: "localhost"
  port: 6379
  password: ""
  database: 0
  key-prefix: "easylevels:"
  ttl-minutes: 10          # 玩家缓存 TTL
  renew-seconds: 60        # 在线续期周期

# 防刷冷却（秒）
cooldown:
  enable-kill-same-player: true
  kill-same-player: 300
  enable-break-same-block: true
  break-same-block: 60
  # 以下行为默认关闭，按需开启
  milk:
    enabled: false
    seconds: 300
  place-block:
    enabled: false
    seconds: 1
  fish:
    enabled: false
    seconds: 1
  trade:
    enabled: false
    seconds: 1
  craft:
    enabled: false
    seconds: 1
  enchant:
    enabled: false
    seconds: 1
  smelt:
    enabled: false
    seconds: 1
  brew:
    enabled: false
    seconds: 10
  breed:
    enabled: false
    seconds: 1
  shear:
    enabled: false
    seconds: 1

settings:
  save-interval: 300       # 自动保存间隔（秒）
  language: "en"           # en / zh
  allow-level-down: true   # 是否允许降级
  debug: false

sound:
  exp-gain:
    enabled: true
    type: "ENTITY_EXPERIENCE_ORB_PICKUP"
    volume: 1.0
    pitch: 1.0
  level-up:
    enabled: true
    type: "ENTITY_PLAYER_LEVELUP"
    volume: 1.0
    pitch: 1.0
```

---

## 数据存储与同步

### 单服模式（SQLite 或 MySQL）

- 玩家加入：异步读取数据库 → 写入内存 → 根据等级配置计算属性增量并应用
- 运行中：经验/等级变更先改内存 → 异步写数据库
- 退出/关服：同步 flush 数据

### 群组模式（MySQL + Redis）

- 玩家加入：优先读 Redis 缓存，miss 则读 MySQL 并回写 Redis
- 属性恢复：根据玩家等级和 rewards 配置**重新计算属性增量**并应用（增量模式，不依赖属性快照）
- Redis 仅用于缓存等级/经验数据和跨服交接（带 TTL），不使用 Pub/Sub 或分布式锁
- 在线玩家定期续期 TTL，退出后 Redis 缓存自然过期

> **属性跨服原理**：每次玩家加入时，插件遍历该玩家所有职业的当前等级，累加所有已达到等级的 rewards 中配置的属性增量，直接应用到玩家的 `baseValue` 上。这确保了只要各服务器的职业配置一致，属性就能正确恢复，不会受到其他插件的影响。

---

## Folia 支持

- 已支持 Folia（运行时自动检测）
- 所有涉及玩家实体的操作（属性/权限/消息）会切到对应实体线程执行

---

## 构建

```bash
./gradlew shadowJar
```

产物：`build/libs/EasyLevels-{version}.jar`（含 Kotlin stdlib、HikariCP、Jedis，均已 relocate）
