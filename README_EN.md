# EasyLevels (English)

A simple but highly customizable Minecraft **Jobs/Leveling** plugin for **Paper/Spigot 1.18 - 1.21+** with **Folia** support.

---

## Features

- Unlimited custom jobs (one YAML file per job)
- **12** EXP source types (block break/place, mob kill, fishing, crafting, enchanting, brewing, smelting, trading, breeding, shearing, milking)
- Level rewards: commands / Vault money / PlayerPoints / attribute bonuses / permissions
- Optional level-down mechanic (revokes attributes and permissions on EXP loss)
- Anti-farming cooldown system
- Storage: SQLite (single server) or MySQL + Redis (network)
- PlaceholderAPI support
- Multi-language (en / zh), `&` color codes and HEX `&#RRGGBB`
- Folia compatible (runtime detection + scheduler adapter)

---

## Dependencies

| Plugin | Required | Notes |
|--------|----------|-------|
| Vault | Optional | Money rewards |
| PlayerPoints | Optional | Points rewards |
| PlaceholderAPI | Optional | Placeholder support |

---

## Quick Start

1. Put `EasyLevels-*.jar` into `plugins/`, start the server
2. Edit `plugins/EasyLevels/config.yml`
3. Add or edit job configs in `plugins/EasyLevels/jobs/`
4. Run `/el reload`

---

## How to Add a New Job

**Three simple steps:**

### Step 1: Create a job file

Create a new `.yml` file in `plugins/EasyLevels/jobs/`. **The file name is the job ID** (without `.yml`).

For example, `miner.yml` creates a job with ID `miner` and permission node `easylevels.jobs.miner`.

### Step 2: Write the job config

```yaml
# plugins/EasyLevels/jobs/miner.yml

display-name: "&bMiner"
description: "Mine ores to gain experience"

max-level: 5

# Cumulative total EXP required for each level
levels:
  1: 0
  2: 200
  3: 600
  4: 1200
  5: 2000

# EXP sources (pick from 12 types, only include what you need)
exp-sources:
  break-block:
    DIAMOND_ORE: 20
    DEEPSLATE_DIAMOND_ORE: 20
    IRON_ORE: 8
    COAL_ORE: 3

# Level rewards (only define levels that have rewards)
rewards:
  3:
    commands:
      - "give %player% iron_ingot 16"
    money: 200.0
    messages:
      - "&6Congratulations on reaching level &e3&6!"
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
      - "&6Max level reached! Attribute bonuses and master permission granted!"
```

### Step 3: Grant permissions and reload

1. Give players the `easylevels.jobs.miner` permission via your permissions plugin (EXP gain only works when the player has this permission)
2. Run `/el reload`

**A player can have multiple job permissions at once — each job tracks EXP and level independently.**

---

## 12 EXP Source Types

Configure under `exp-sources` in job files. Keys are [Bukkit Material](https://hub.spigotmc.org/javadocs/bukkit/org/bukkit/Material.html) or [EntityType](https://hub.spigotmc.org/javadocs/bukkit/org/bukkit/entity/EntityType.html) enum names.

| YAML Key | Description | Key Format | Example |
|----------|-------------|------------|---------|
| `break-block` | Break blocks | `MATERIAL: exp` | `WHEAT: 5` |
| `place-block` | Place blocks | `MATERIAL: exp` | `WHEAT_SEEDS: 1` |
| `kill-entity` | Kill entities | `ENTITY_TYPE: exp` | `ZOMBIE: 10` |
| `feed-animal` | Breed animals | `ENTITY_TYPE: exp` | `COW: 3` |
| `fish` | Fishing | `MATERIAL/custom_id/any: exp` | `COD: 5` |
| `craft` | Crafting | `MATERIAL/any: exp` | `BREAD: 3` |
| `enchant` | Enchanting | `MATERIAL/any: exp` | `any: 15` |
| `brew` | Brewing | `any: exp` | `any: 10` |
| `smelt` | Smelting (furnace) | `MATERIAL/any: exp` | `BAKED_POTATO: 2` |
| `trade` | Villager trading | `any: exp` | `any: 8` |
| `shear` | Shearing | `ENTITY_TYPE: exp` | `SHEEP: 2` |
| `milk` | Milking | `COW: exp` | `COW: 2` |

> `any` means any item/entity of that action type grants EXP.

---

## Reward System

Configure under `rewards` in job files, keyed by level. All fields are optional:

```yaml
rewards:
  5:
    commands:        # Console commands, supports %player% / {player} / {level} / PAPI placeholders
      - "give %player% diamond 5"
    money: 500.0     # Vault money
    points: 50       # PlayerPoints
    attributes:      # Attribute bonuses (additive to baseValue)
      GENERIC_MAX_HEALTH: 2.0
    permissions:     # Permission nodes to grant
      - "easylevels.vip.farmer"
    messages:        # Messages sent to player
      - "&6Level up!"
```

**Semantics:**
- `commands` / `money` / `points` / `messages`: granted **once** on level-up, **not revoked** on level-down
- `attributes`: added to baseValue on level-up, subtracted on level-down. Synced across servers via attribute snapshots
- `permissions`: granted on level-up, revoked on level-down. Re-computed on server join

`rewards.commands` also supports PlaceholderAPI values. Example:

```yaml
commands:
  - "chunkworld fish add %chunkworld_world% carp_fish 10"
```

---

## Commands

All commands require `easylevels.admin` (default: OP). Main command: `/easylevels`, alias: `/el`.

| Command | Description |
|---------|-------------|
| `/el reload` | Reload all configs |
| `/el jobs <job> <player> exp add <amount>` | Add EXP |
| `/el jobs <job> <player> exp reduce <amount>` | Reduce EXP |
| `/el jobs <job> <player> exp set <amount>` | Set EXP |
| `/el jobs <job> <player> level add <amount>` | Add levels |
| `/el jobs <job> <player> level reduce <amount>` | Reduce levels |
| `/el jobs <job> <player> level set <amount>` | Set level |

All commands support tab completion.

---

## Permissions

| Permission | Description | Default |
|-----------|-------------|---------|
| `easylevels.admin` | Admin commands | OP |
| `easylevels.jobs.<jobId>` | Enable EXP gain for a job | None |

---

## PlaceholderAPI Placeholders

| Placeholder | Description |
|------------|-------------|
| `%easylevels_jobs_number%` | Number of joined jobs |
| `%easylevels_jobs_<jobId>_level%` | Job level |
| `%easylevels_jobs_<jobId>_exp%` | Job current EXP |
| `%easylevels_jobs_<jobId>_nextexp%` | EXP to next level (`MAX` at max level) |

---

## Configuration

See `config.yml` for all options. Key sections:

- **database**: `sqlite` or `mysql` with connection settings
- **redis**: cache layer for MySQL network mode (no Pub/Sub, no distributed locks)
- **sync**: optional attribute scanning to detect changes by other plugins
- **cooldown**: anti-farming cooldowns per action type
- **settings**: save interval, language, level-down toggle, debug mode

Language files are in `plugins/EasyLevels/lang/<code>.yml`.

---

## Build

```bash
./gradlew shadowJar
```

Output: `build/libs/EasyLevels-{version}.jar` (includes relocated Kotlin stdlib, HikariCP, Jedis)
