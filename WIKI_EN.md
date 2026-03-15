# EasyLevels Wiki / 使用手册（中英双语）

> 这份文档可以直接复制到 GitHub Wiki / Spigot 资源页。
> This document is intended to be copy-pasted into a GitHub Wiki / Spigot resource page.

---

## 1. 概述 / Overview

**中文：**
EasyLevels 是一个 Minecraft 职业等级插件。

核心概念：
- 每个 **职业（job）** 都有自己的经验来源与“经验→等级”表。
- 玩家可以同时拥有 **多个职业**。
- 等级变化会发放或收回 **奖励（rewards）**。

**English:**
EasyLevels is a Minecraft Jobs/Leveling plugin.

Core idea:
- Each **job** has its own EXP sources and an EXP→level table.
- Players can have **multiple jobs** at the same time.
- Level changes grant or revoke **rewards**.

---

## 2. 安装 / Installation

**中文：**
1. 将 `EasyLevels-*.jar` 放入 `plugins/`。
2. 启动服务器一次。
3. 配置 `plugins/EasyLevels/config.yml`。
4. 配置职业：`plugins/EasyLevels/jobs/*.yml`。
5. 执行 `/el reload` 使配置生效。

**English:**
1. Put `EasyLevels-*.jar` into `plugins/`.
2. Start the server once.
3. Configure `plugins/EasyLevels/config.yml`.
4. Configure jobs in `plugins/EasyLevels/jobs/*.yml`.
5. Run `/el reload`.

---

## 3. 文件结构 / Files & Folders

**中文：**首次启动后通常会生成：

**English:** after first start, you will typically see:

```
plugins/EasyLevels/
  config.yml
  jobs/
    farmer.yml
    miner.yml
    ...
  lang/
    en.yml
    zh.yml
  data.db                  # 仅 sqlite / only when using sqlite
```

### 3.1 语言选择 / Language selection

**中文：**在 `config.yml` 中选择语言：

**English:** choose language in `config.yml`:

```yml
settings:
  language: "en"   # en / zh
```

- **中文：**语言文件位于 `plugins/EasyLevels/lang/<code>.yml`。若目标语言文件不存在，插件会自动从 jar 内释放。
- **English:** language files are stored at `plugins/EasyLevels/lang/<code>.yml`. If missing, the plugin auto-extracts it from the jar.

重载生效 / Reload to apply:

```
/el reload
```

---

## 4. 数据库模式 / Storage modes

### 4.1 单服模式（SQLite / MySQL）/ Single server (SQLite / MySQL)

**中文：**
- SQLite 最简单（本地 `data.db`）。
- 也支持单服使用 MySQL。

**English:**
- SQLite is simplest (local `data.db`).
- MySQL is also supported for single-server setups.

### 4.2 群组模式（MySQL + Redis）/ Network mode (MySQL + Redis)

**中文：**当你有多个服务器（如 lobby + survival + minigame）并且希望职业数据与属性一致时使用。

- MySQL 是最终数据源（source of truth）。
- Redis 仅用于：
  - **缓存**（jobs + 属性快照）
  - **跨服交接**（带 TTL 的缓存续期）
- 不使用 Pub/Sub。
- 不使用分布式锁。

**English:** recommended when you run multiple servers and want job data / attributes to be consistent.

- MySQL is the source of truth.
- Redis is used as:
  - a **cache** (jobs + attribute snapshot)
  - a **handoff** mechanism between servers with TTL renewal
- No Pub/Sub.
- No distributed locks.

---

## 5. 职业配置（jobs/*.yml）/ Jobs configuration (jobs/*.yml)

**中文：**每个文件名就是职业 ID：
- `farmer.yml` → jobId = `farmer`
- 该职业生效权限：`easylevels.jobs.farmer`

**English:** each file name is the job id:
- `farmer.yml` → jobId = `farmer`
- permission: `easylevels.jobs.farmer`

示例 / Example:

```yml
display-name: "&aFarmer"
description: "Grow and harvest crops"

# 各等级累计总经验 / Total EXP required for each level (cumulative)
levels:
  1: 0
  2: 100
  3: 300

max-level: 3

exp-sources:
  break-block:
    WHEAT: 5

rewards:
  3:
    commands:
      - "give %player% diamond 3"
    money: 500.0
    points: 50
    attributes:
      GENERIC_MAX_HEALTH: 2.0
    permissions:
      - "easylevels.vip.farmer"
    messages:
      - "&6Level up!"
```

---

## 6. 奖励语义（重要）/ Rewards semantics (important)

### 6.1 attributes（增量 + 快照）/ attributes (add_value + snapshot)

**中文：**在 `rewards.<level>.attributes` 中：
- 数值语义为 **add_value（增量）**：对 `AttributeInstance.baseValue` 做加减。
- 当属性发生变化后，插件会读取玩家身上的 **最终 baseValue**，生成 **属性快照** 存入 DB/Redis。
- 跨服 Join 时会应用快照，保证换服后属性一致。

**English:** in `rewards.<level>.attributes`:
- Values are treated as **add_value** (delta) to `AttributeInstance.baseValue`.
- After attribute changes, the plugin reads the player's **final baseValue** and stores an **attribute snapshot** (DB/Redis).
- When a player joins another server, the plugin applies the snapshot to keep attributes consistent.

### 6.2 permissions（计算，不做快照）/ permissions (computed, not snapshotted)

**中文：**
- 权限奖励 **不做快照存储**。
- 升级/降级时：按配置授予/撤回。
- Join 时：根据当前等级遍历 `1..level` 的奖励，计算并授予。

**English:**
- Permission rewards are **not** stored as snapshots.
- On level up/down: grant/revoke immediately.
- On join: permissions are computed by iterating `1..level` rewards.

---

## 7. 冷却系统 / Cooldown system

**中文：**冷却用于防刷经验。

**English:** cooldowns help prevent EXP farming.

在 `config.yml` 中 / In `config.yml`:
- 大多数行为在 `cooldown.<action>.enabled` + `cooldown.<action>.seconds`

Examples:

```yml
cooldown:
  milk:
    enabled: true
    seconds: 300

  place-block:
    enabled: true
    seconds: 1
```

---

## 8. 指令 / 权限 / 变量 / Commands / Permissions / Placeholders

- Commands: see `README_EN.md` (English) / `README.md` (中文)

权限 / Permissions:
- Admin: `easylevels.admin`
- Job: `easylevels.jobs.<jobId>`

PlaceholderAPI:

| Placeholder | 说明 / Description |
|------------|--------------------|
| `%easylevels_jobs_number%` | 已加入职业数量 / Number of joined jobs |
| `%easylevels_jobs_<jobId>_level%` | 指定职业等级 / Job level |
| `%easylevels_jobs_<jobId>_exp%` | 指定职业经验 / Job EXP |
| `%easylevels_jobs_<jobId>_nextexp%` | 距离下一级经验（满级 `MAX`）/ EXP to next level (`MAX`) |

---

## 9. 常见问题 / FAQ / Troubleshooting

### Q1：我改了配置但没生效 / I changed configs but nothing changed

执行 / Run:

```
/el reload
```

### Q2：群组模式不生效 / Network mode is not working

Checklist:
- `database.type` must be `mysql`
- `redis.enabled: true`
- MySQL and Redis must be reachable from all servers

### Q3：跨服后属性不对 / Attributes look wrong after switching servers

**中文：**
- 确保所有子服使用相同 jobs 配置。
- 若有其他插件也在改同一套 Attribute，建议开启属性扫描：

**English:**
- Ensure all servers have the same job configs.
- If other plugins also change the same attributes, consider enabling attribute scan:

```yml
sync:
  attribute-scan-enabled: true
```

---

## 10. 构建 / Build

```bash
./gradlew shadowJar
```
