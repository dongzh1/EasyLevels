# EasyLevels

简单、高自定义的 Minecraft 职业等级插件。支持 Spigot/Paper **1.18 - 1.21+**。

## Folia 支持（重要）

- ✅ 已支持 Folia（通过运行时检测 + 反射调度适配层）。
- 在 Folia 上，所有涉及玩家实体（属性/权限/消息）的逻辑都会切到对应实体线程执行，避免线程违规。
- 注意：Folia 不存在传统“主线程”概念，请不要把本插件的内部方法（如 addExp / setExp）在异步线程直接调用；如需二开，请使用 Folia 的 entity scheduler 或调用本插件提供的调度适配（若你在源码环境）。

几分钟内即可配置出完整的职业等级体系：自定义职业、经验来源、等级经验表、升级奖励。

---

## 功能一览

- 无限自定义职业，每个职业独立配置文件
- **12 种**经验获取方式
- 升级奖励：指令 / 金币 / 点券 / 属性加成 / 权限
- 降级机制：可选自动降级并收回属性和权限
- 防刷冷却：击杀同一玩家、同一位置方块破坏
- **单服**：SQLite 或 MySQL 持久化
- **群组**：MySQL + Redis（Redis 仅做缓存与跨服交接，不使用 Pub/Sub，不使用分布式锁）
- PlaceholderAPI 变量，语言文件也支持 PAPI
- `&` 颜色码 + HEX 颜色 `&#RRGGBB`

---

## 依赖

| 依赖 | 必需 | 说明 |
|------|------|------|
| Vault | 可选 | 金币奖励 |
| PlayerPoints | 可选 | 点券奖励 |
| PlaceholderAPI | 可选 | 变量支持 |

**数据库模式：**
- **单服**：SQLite 或 MySQL（二选一）
- **群组服**：MySQL + Redis（Redis 做缓存与 TTL 续期）

---

## 安装

1. 放入 `plugins` 文件夹，启动服务器
2. 编辑 `plugins/EasyLevels/config.yml` 配置数据库
3. 编辑 `plugins/EasyLevels/jobs/` 中的职业配置
4. `/el reload` 重载

---

## 指令

所有指令需要 `easylevels.admin` 权限（默认 OP）。别名：`/el`。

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
| `easylevels.jobs.<职业ID>` | 加入指定职业 | 无 |

玩家拥有 `easylevels.jobs.<职业ID>` 权限后，该职业的经验获取对该玩家生效。可同时拥有多个职业。

---

## PAPI 变量

| 变量 | 说明 |
|------|------|
| `%easylevels_jobs_number%` | 已加入的职业数量 |
| `%easylevels_jobs_<职业ID>_level%` | 指定职业等级 |
| `%easylevels_jobs_<职业ID>_exp%` | 指定职业当前经验 |
| `%easylevels_jobs_<职业ID>_nextexp%` | 距下一级还需经验（满级显示 `MAX`） |

---

## 配置文件

### config.yml

```yaml
database:
  type: "sqlite"              # sqlite（单服）或 mysql（群组/单服）
  # 以下仅 mysql 模式需要
  host: "localhost"
  port: 3306
  database: "easylevels"
  username: "root"
  password: "password"
  table-prefix: "el_"        # 群组服使用相同前缀共享数据
  pool-size: 10

redis:
  enabled: false              # 仅 mysql 模式下有效，群组服建议开启
  host: "localhost"
  port: 6379
  password: ""
  database: 0
  key-prefix: "easylevels:"
  ttl-minutes: 10             # 玩家缓存 TTL（分钟）
  renew-seconds: 60           # 在线续期周期（秒）

sync:
  attribute-scan-enabled: false
  attribute-scan-seconds: 300

cooldown:
  kill-same-player: 300
  break-same-block: 60

settings:
  save-interval: 300
  language: "en"             # en / zh
  allow-level-down: true
  show-exp-message: true
  debug: false
```

### lang

语言文件位于 `plugins/EasyLevels/lang/<code>.yml`，通过 `config.yml` 的 `settings.language` 选择（如 `en` / `zh`）。

所有消息均可自定义。

**变量格式：**
- 插件内部变量使用 `{xxx}` 格式：`{prefix}` `{player}` `{job}` `{level}` `{amount}`
- PAPI 变量使用 `%xxx%` 格式：`%player_name%` `%vault_eco_balance%` 等
- 两种格式互不冲突，可以在同一条消息中混用

**语言切换：**
- 修改 `plugins/EasyLevels/config.yml` 中 `settings.language`（例如 `en` / `zh`）
- 执行 `/el reload` 生效

**颜色支持：** `&a`（颜色码）、`&#FF5555`（HEX，1.16+）、`&l`（粗体）等

### jobs/*.yml

文件名 = 职业 ID（如 `farmer.yml` → ID 为 `farmer`，权限为 `easylevels.jobs.farmer`）。

```yaml
display-name: "&a农夫"
description: "种植和收获作物的职业"

# 各等级累计总经验
levels:
  1: 0
  2: 100
  3: 300
  4: 600
  5: 1000

max-level: 5

exp-sources:
  break-block:
    WHEAT: 5
  # ... 12 种来源，见下方

rewards:
  5:
    commands:
      - "give %player% diamond 5"
    money: 500.0
    points: 50
    attributes:
      GENERIC_MAX_HEALTH: 2.0
    permissions:
      - "easylevels.vip.farmer"
    messages:
      - "&6恭喜升级！"
```

---

## 奖励系统（重要语义）

### attributes

- `jobs/*.yml` 中 `rewards.<level>.attributes` 的值是 **add_value**：即对 `AttributeInstance.baseValue` 做增量加减。
- 插件会在“属性发生变化后”立即读取玩家身上的 **最终 baseValue**，生成一份“属性快照”存入 DB/Redis。
- 跨服 Join 时，会用快照对齐玩家的 baseValue（保证换服后属性一致）。

### permissions

- 权限奖励 **不做快照存储**。
- 升级/降级时：按配置授予/撤回。
- Join 时：根据当前等级把 `1..level` 的 permissions 计算出来并授予。

---

## 数据库与同步

### 单服模式（SQLite 或 MySQL）

- Join：异步读 DB（jobs + 属性快照）→ 写入内存缓存 → 主线程对齐玩家属性
- 运行中：经验/等级变更先改内存 → 异步写 DB
- 升级/降级导致属性变化：立即生成属性快照（读取 baseValue）并异步写 DB
- Quit：异步 flush（jobs + 属性快照）→ 清理内存

### 群组模式（MySQL + Redis）

- Join：优先读 Redis（jobs + attrs）；miss 则读 MySQL 并写回 Redis（带 TTL）
- 运行中：经验/等级变更写 Redis + 内存，并异步写 MySQL
- 属性变化：立即生成属性快照写 Redis，并异步写 MySQL
- Quit：异步 flush 到 MySQL；Redis 由 TTL 自然过期（在线续期确保不丢）

---

## 构建

```bash
./gradlew shadowJar
```

产物：`build/libs/EasyLevels-{version}.jar`（含 Kotlin stdlib、HikariCP、Jedis，均已 relocate）
