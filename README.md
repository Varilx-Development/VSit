<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/b26afd48dd742676bd98a2f68603aef2691a0454_0.webp" alt="VSit Logo" width="1000">
</p>

<p align="center">
  <a href="https://discord.gg/ZPyb9g6Gs4">
    <img src="https://img.shields.io/discord/1322873747535040512" alt="Discord">
  </a>
  <a href="https://github.com/Varilx-Development/VSit/actions/workflows/build.yml">
    <img src="https://img.shields.io/github/actions/workflow/status/Varilx-Development/VSit/build.yml?branch=main" alt="Build Status">
  </a>
  <a href="https://github.com/Varilx-Development/VSit/releases">
    <img src="https://img.shields.io/github/v/release/Varilx-Development/VSit" alt="Latest Release">
  </a>
  <a href="https://github.com/Varilx-Development/VSit/blob/main/LICENSE">
    <img src="https://img.shields.io/github/license/Varilx-Development/VSit" alt="MIT License">
  </a>
</p>

<p align="center">
  <a href="https://modrinth.com/plugin/vsit">
    <img src="https://raw.githubusercontent.com/vLuckyyy/badges/main/avaiable-on-modrinth.svg" alt="Available on Modrinth" />
  </a>
</p>

---

# VSit

**VSit** is a lightweight, fully customizable sitting and crawling plugin for **Paper** and **Purpur** servers (**Minecraft 1.21 – 26.4.1**, single universal JAR).
Developed by **Veylor Development** and used on [Veylor.NET](https://veylor.net).

---

## Features

- Sit using `/sit` or by clicking stairs, carpets, and slabs
- Sit on other players (with configurable height and cooldown; sneak to eject)
- **Crawl mode**: Use `/crawl` to crawl with configurable auto-stop triggers (jump, sneak, damage, vertical movement)
- Empty hand requirement option for sitting and crawling
- Per-world blocklist for blocks, players, and crawling
- Full [MiniMessage](https://docs.advntr.dev/minimessage/format.html) language customization (set any message to `""` to silence it)
- Permissions support and live config reload with `/sit reload`

---

## Compatibility

| Platform | Minecraft Versions | Java |
|----------|--------------------|------|
| Paper / Purpur | `1.21` – `1.21.11` | Java 21+ |
| Paper / Purpur | `26.1` – `26.4.1` | Java 25+ |

---

## Permissions

| Permission          | Description                                      |
|---------------------|--------------------------------------------------|
| `vsit.sit`          | Allows the user to sit                           |
| `vsit.toggle`       | Allows players to toggle block sitting (`/sit toggle`) |
| `vsit.crawl`        | Allows the user to crawl                         |
| `vsit.crawl.toggle` | Allows players to toggle crawling (`/crawl toggle`) |
| `vsit.reload`       | Allows reloading the plugin configuration        |

---

## Commands

- `/sit` – Sit on the block below you
- `/sit toggle` – Enable/disable clicking blocks to sit for yourself
- `/sit reload` – Reload configuration and language files (admin / console)
- `/crawl` – Enter/exit crawling mode
- `/crawl toggle` – Enable/disable crawling for yourself
- `/crawl stop` – Stop crawling

### Preview

| `/sit` Command | Sitting on Carpets & Stairs | Sitting on Players |
|----------------|-----------------------------|---------------------|
| ![slashsit](https://github.com/Varilx-Development/VSit/blob/main/assets/slashsit.gif?raw=true) | ![carpets](https://github.com/Varilx-Development/VSit/blob/main/assets/carpets.gif?raw=true) | ![players](https://github.com/Varilx-Development/VSit/blob/main/assets/OtherPlayers.gif?raw=true) |

---

## Configuration

`config.yml` and `lang/en.yml` / `lang/de.yml` are generated automatically on first start. Set any message in `lang/*.yml` to `""` to disable that message completely without sending blank lines.

---

## Support & Community

- **Discord:** [discord.gg/ZPyb9g6Gs4](https://discord.gg/ZPyb9g6Gs4)
- **Support Veylor Development:** [Patreon](https://www.patreon.com/Veylor) · [veylor.net/donate](https://veylor.net/donate)
- **License:** MIT
