# EasyLevels (English)

A simple but highly customizable Minecraft **Jobs/Leveling** plugin for **Spigot/Paper 1.18 - 1.21+**.

## Folia support (important)

- ✅ Folia is supported (runtime detection + reflection-based scheduler adapter).
- On Folia, all player-entity operations (attributes / permissions / messages) are executed on the correct entity thread to avoid thread violations.
- Note: Folia has no single “main thread”. If you are developing against this plugin, do not call its internal APIs from async threads; use entity/global schedulers.

You can build a complete jobs leveling system in minutes: custom jobs, EXP sources, level tables, and level-up rewards.

- Chinese README: `README.md`
- English Wiki / Manual: `WIKI_EN.md`

---

## Features

- Unlimited custom jobs (1 YAML per job)
- **12** EXP source types (block break, mob kill, fishing, crafting, etc.)
- Level rewards:
  - Commands
  - Vault money
  - PlayerPoints points
  - Attribute bonuses
  - Permissions
- Optional level-down (revoke rewards when EXP decreases)
- Anti-farming cooldowns (kill same player, break same block location, and more)
- Storage:
  - **Single server**: SQLite or MySQL
  - **Network**: MySQL + Redis (Redis is used as cache + handoff with TTL; no Pub/Sub, no distributed locks)
- PlaceholderAPI support (including in language messages)
- Color support: `&` codes and HEX colors (`&#RRGGBB`, 1.16+)

---

## Dependencies

| Plugin | Required | Notes |
|--------|----------|------|
| Vault | Optional | Money rewards |
| PlayerPoints | Optional | Points rewards |
| PlaceholderAPI | Optional | Placeholders in messages |

---

## Quick Start

1. Put the jar into your `plugins/` folder and start the server.
2. Edit `plugins/EasyLevels/config.yml` (database / redis / settings).
3. Edit job configs in `plugins/EasyLevels/jobs/`.
4. Run `/el reload` to apply changes.

---

## Language

Language files live in:

```
plugins/EasyLevels/lang/<code>.yml
```

Select language in `plugins/EasyLevels/config.yml`:

```yml
settings:
  language: "en"   # en / zh
```

Then run `/el reload` to hot-switch.

---

## Commands

All commands require `easylevels.admin` (default: OP). Alias: `/el`.

| Command | Description |
|---------|-------------|
| `/el reload` | Reload all configs |
| `/el jobs <job> <player> exp add <amount>` | Add EXP |
| `/el jobs <job> <player> exp reduce <amount>` | Reduce EXP |
| `/el jobs <job> <player> exp set <amount>` | Set EXP |
| `/el jobs <job> <player> level add <amount>` | Add levels |
| `/el jobs <job> <player> level reduce <amount>` | Reduce levels |
| `/el jobs <job> <player> level set <amount>` | Set level |

---

## Permissions

| Permission | Description | Default |
|-----------|-------------|---------|
| `easylevels.admin` | Admin commands | OP |
| `easylevels.jobs.<jobId>` | Enable EXP gain for a job | None |

A player gains EXP for a job only when they have `easylevels.jobs.<jobId>`.

---

## Build

```bash
./gradlew shadowJar
```

Output: `build/libs/EasyLevels-{version}.jar`
