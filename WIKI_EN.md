# EasyLevels Wiki

> This document can be used as a GitHub Wiki page or Spigot resource description.

---

## 1. Overview

EasyLevels is a Minecraft Jobs/Leveling plugin for Paper/Spigot 1.18 - 1.21+ with Folia support.

Core concepts:
- Each **job** has its own EXP sources and level table
- Players can have **multiple jobs** at the same time
- Level changes grant or revoke **rewards**

---

## 2. Installation

1. Put `EasyLevels-*.jar` into `plugins/`
2. Start the server once (generates default configs)
3. Configure `plugins/EasyLevels/config.yml`
4. Configure jobs in `plugins/EasyLevels/jobs/*.yml`
5. Run `/el reload`

---

## 3. File Structure

```
plugins/EasyLevels/
  config.yml              # Main configuration
  jobs/
    farmer.yml            # One file per job (file name = job ID)
    miner.yml
    ...
  lang/
    en.yml                # English messages
    zh.yml                # Chinese messages
  data.db                 # Only when using SQLite
```

---

## 4. Adding a New Job

Create a new `.yml` file in `plugins/EasyLevels/jobs/`. The file name (without `.yml`) becomes the job ID.

Example: `hunter.yml` → job ID `hunter`, permission `easylevels.jobs.hunter`

### Complete Job Template

```yaml
display-name: "&cHunter"
description: "Hunt mobs for experience"

max-level: 10

# Cumulative total EXP required for each level
levels:
  1: 0
  2: 100
  3: 300
  4: 600
  5: 1000
  6: 1500
  7: 2200
  8: 3000
  9: 4000
  10: 5500

# EXP sources - only include the types you need
exp-sources:
  # Break blocks (Bukkit Material names)
  break-block:
    SPAWNER: 50

  # Place blocks
  place-block:
    TORCH: 1

  # Kill entities (Bukkit EntityType names)
  kill-entity:
    ZOMBIE: 10
    SKELETON: 12
    CREEPER: 15
    ENDER_DRAGON: 500

  # Breed animals
  feed-animal:
    COW: 3
    SHEEP: 3

  # Fishing (material of caught item, or "any")
  fish:
    COD: 5
    SALMON: 7
    any: 3

  # Crafting
  craft:
    DIAMOND_SWORD: 20
    any: 1

  # Enchanting
  enchant:
    any: 15

  # Brewing (only supports "any")
  brew:
    any: 10

  # Smelting (furnace extraction)
  smelt:
    IRON_INGOT: 3
    GOLD_INGOT: 5

  # Villager trading (only supports "any")
  trade:
    any: 8

  # Shearing
  shear:
    SHEEP: 2

  # Milking
  milk:
    COW: 2

# Rewards - only define levels that have rewards
rewards:
  5:
    commands:
      - "give %player% diamond 5"
    money: 500.0
    points: 50
    attributes:
      GENERIC_MAX_HEALTH: 2.0
    permissions:
      - "easylevels.vip.hunter"
    messages:
      - "&6Congratulations on level &e5&6!"
  10:
    commands:
      - "give %player% diamond_block 1"
    money: 1000.0
    points: 100
    attributes:
      GENERIC_MAX_HEALTH: 4.0
      GENERIC_ATTACK_DAMAGE: 1.0
      GENERIC_MOVEMENT_SPEED: 0.01
    permissions:
      - "easylevels.master.hunter"
    messages:
      - "&6Max level reached!"
```

After creating the file:
1. Grant players the `easylevels.jobs.hunter` permission
2. Run `/el reload`

---

## 5. EXP Source Types Reference

| YAML Key | Trigger | Key Format | Cooldown Config Key |
|----------|---------|------------|-------------------|
| `break-block` | Breaking a block | Bukkit Material | `break-same-block` |
| `place-block` | Placing a block | Bukkit Material | `place-block` |
| `kill-entity` | Killing an entity | Bukkit EntityType | `kill-same-player` (PvP only) |
| `feed-animal` | Breeding animals | Bukkit EntityType | `breed` |
| `fish` | Catching fish | Bukkit Material or `any` | `fish` |
| `craft` | Crafting an item | Bukkit Material or `any` | `craft` |
| `enchant` | Enchanting an item | Bukkit Material or `any` | `enchant` |
| `brew` | Brewing finishes | `any` only | `brew` |
| `smelt` | Extracting from furnace | Bukkit Material or `any` | `smelt` |
| `trade` | Villager trade | `any` only | `trade` |
| `shear` | Shearing entity | Bukkit EntityType | `shear` |
| `milk` | Milking cow | `COW` | `milk` |

---

## 6. Reward Semantics

### commands
- Executed as console
- `%player%` is replaced with the player's name
- Granted on level-up only, **not revoked** on level-down

### money / points
- Vault economy and PlayerPoints
- Granted on level-up only, **not revoked** on level-down

### messages
- Sent to the player
- Supports `{player}`, `{job}`, `{level}` variables and PlaceholderAPI
- Sent on level-up only

### attributes
- **Additive** to `AttributeInstance.baseValue`
- On level-up: adds the configured value
- On level-down: subtracts the configured value
- After changes, the plugin snapshots the player's final baseValues to DB/Redis
- On cross-server join: the snapshot is applied to keep attributes consistent

### permissions
- Granted on level-up, **revoked on level-down**
- On server join: re-computed from `1..currentLevel` rewards
- **Not** stored as snapshots

---

## 7. Storage Modes

### SQLite (single server)

Set `database.type: "sqlite"` in `config.yml`. Data is stored in `plugins/EasyLevels/data.db`.

### MySQL (single server or network)

Set `database.type: "mysql"` and configure connection details.

### MySQL + Redis (network / cross-server)

Enable Redis in `config.yml`:

```yaml
database:
  type: "mysql"

redis:
  enabled: true
  host: "localhost"
  port: 6379
```

- MySQL is the source of truth
- Redis is used as cache with TTL (no Pub/Sub, no distributed locks)
- Online players' cache is renewed periodically
- All servers must share the same MySQL database and `table-prefix`

---

## 8. Cooldown System

Cooldowns prevent EXP farming abuse. Configure in `config.yml`:

```yaml
cooldown:
  # PvP kill cooldown (enabled by default)
  enable-kill-same-player: true
  kill-same-player: 300       # seconds

  # Same-location block break cooldown (enabled by default)
  enable-break-same-block: true
  break-same-block: 60        # seconds

  # Other actions (disabled by default, enable as needed)
  milk:
    enabled: false
    seconds: 300
  place-block:
    enabled: false
    seconds: 1
  fish:
    enabled: false
    seconds: 1
  # ... (trade, craft, enchant, smelt, brew, breed, shear)
```

**Cooldown detection keys:**
- `kill-same-player`: attacker UUID + victim UUID
- `break-same-block`: player UUID + block location + material
- `milk` / `shear`: player UUID + entity UUID
- `brew`: brewing stand location
- `trade`: player UUID + villager UUID
- Others: player UUID + action type

---

## 9. Commands & Permissions

### Commands

| Command | Description |
|---------|-------------|
| `/el reload` | Reload all configs |
| `/el jobs <job> <player> exp add/reduce/set <amount>` | Manage player EXP |
| `/el jobs <job> <player> level add/reduce/set <amount>` | Manage player level |

### Permissions

| Permission | Description | Default |
|-----------|-------------|---------|
| `easylevels.admin` | Admin commands | OP |
| `easylevels.jobs.<jobId>` | Enable EXP gain for a job | None |

### PlaceholderAPI

| Placeholder | Description |
|------------|-------------|
| `%easylevels_jobs_number%` | Number of joined jobs |
| `%easylevels_jobs_<jobId>_level%` | Job level |
| `%easylevels_jobs_<jobId>_exp%` | Job current EXP |
| `%easylevels_jobs_<jobId>_nextexp%` | EXP to next level (`MAX` at cap) |

---

## 10. FAQ

### Config changes not taking effect
Run `/el reload` after editing any config file.

### Network mode not working
- `database.type` must be `mysql`
- `redis.enabled: true`
- MySQL and Redis must be reachable from all servers
- All servers must use the same `table-prefix`

### Attributes wrong after server switch
- Ensure all servers have identical job configs
- If other plugins modify the same attributes, enable attribute scanning:
  ```yaml
  sync:
    attribute-scan-enabled: true
    attribute-scan-seconds: 300
  ```

---

## 11. Build

```bash
./gradlew shadowJar
```

Output: `build/libs/EasyLevels-{version}.jar`
