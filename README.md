# СВО (SVO)

RTS-мод для Minecraft Forge 1.20.1: управление солдатами, приказы, боевка и интеграция с TACZ.

## Стек

- Minecraft 1.20.1, Forge 47.4.32
- Java 17
- TACZ 1.20.1-1.2.0-hotfix2 (необязательная зависимость в игре)

## Сборка

```bash
./gradlew build
```

Для сборки нужен локальный Maven-артефакт TACZ `com.tacz:tacz-forge:1.20.1-1.2.0-hotfix2`
в `libs/maven` (в репозиторий не входит, см. `build.gradle`).

## Предметы

- `svo:soldier_spawner` — жетон солдата
- `svo:command_tablet` — планшет командира (RTS-режим)
- `svo:ammo_box` — коробка патронов (+60 патронов в запас солдата)

## Документация

- `docs/ROADMAP.txt` — этапы и пункты
- `docs/STAGE2_PLAN.md` — этап 2 (боевка + TACZ) и статус выполнения

## Лицензия

- Код мода — MIT (см. `LICENSE`).
- `LICENSE.txt` — текст LGPL 2.1 из Forge MDK.
