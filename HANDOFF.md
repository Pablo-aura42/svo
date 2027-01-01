# SVO — HANDOFF (контекст для любой модели)
Обновлено: 2027-01-01

## Проект
- Мод «СВО» (modid: svo) — RTS в Minecraft по образцу Reign of Nether, сеттинг: современность
- Forge 1.20.1 (47.4.32), JDK 17 (Temurin 17.0.21.1). НИКОГДА не JDK 8
- Интеграция с TACZ: юниты стреляют оружием TACZ (мягкая зависимость, без TACZ мод работает)
- Путь: ~/IdeaProjects/SVO, пакет com.svo.mod
- Версия мода: 2.9.3 (последняя цифра = число фиксов в рамках пункта)
- Jar: build/libs/svo-2.9.3.jar
- Git: github.com/Pablo-aura42/svo, ветка main, последний коммит 61811fe (Stage 2.10)
- План и статус: docs/ROADMAP.txt, docs/STAGE2_PLAN.md

## Статус
- Этап 1 (MVP: движение по клику) — ВЫПОЛНЕН
- Этап 2 (боевка + TACZ) — ВЫПОЛНЕН ПОЛНОСТЬЮ, включая п.2.10 «Проверка»
- Этап 3 (управление и интерфейс) — СЛЕДУЮЩИЙ: 3.1 рамка выделения (фактически есть в RtsCommandScreen),
  3.2 группы 1–9, 3.3 UI-панель, 3.4 миникарта
- Этапы 4–6 (экономика, лоадауты/грейды, генералы) — не начаты

## Сделано (подтверждено сборкой/тестами/игрой)
- RTSSoldierEntity, MoveToClickGoal, ModNetwork + MoveToPacket, SoldierSpawnerItem, CommandTabletItem,
  RTSSoldierRenderer (модель игрока), ModEntities, атрибуты через onEntityAttributeCreation
- TACZ (2.1–2.9): выдача оружия (m4a1 по умолчанию; m4a1/ak47/ai_awp/glock_17), приказ атаки огнестрелом,
  AI прицеливания с баллистикой (computeAimPitch/computeAimYaw), стрельба/перезарядка/патроны (магазин + запас),
  анимации, звуки, урон/союзники, синхронизация и сохранение в NBT
- RTS-камера: WASD освобождены; стрелки панорамируют; edge pan у краёв экрана (зона 8 GUI-пикселей);
  зажатое колесо мыши + движение — camera grip как в Dota (тянешь влево — камера вправо); колесо — зум
- Фикс наводки: знак pitch в RTSSoldierEntity.computeAimPitch (положительный pitch — вниз)
- П.2.10: TaczCompat.isLoaded() проверяет классы API TACZ (TimelessAPI, IGunOperator, IGun, GunItemBuilder);
  при несовместимом TACZ интеграция отключается с warning, солдаты воюют в ближнем бою
- SvoGameTests: combatFlowWithTacz, fallbackWithoutTacz; в build.gradle флаг -PwithoutTacz (TACZ compileOnly),
  тесты и их структура исключены из релизного jar
- docs/STAGE2_PLAN.md содержит историю этапов 2.1–2.10; docs/ROADMAP.txt обновлён (2.10 ВЫПОЛНЕНО)

## Проверки
- С TACZ (dev): `All 2 required tests passed :)`
- Без TACZ: `./gradlew runGameTestServer -PwithoutTacz` → `All 2 required tests passed :)`
- С подменным несовместимым TACZ (jar с modId=tacz без классов API): warning + отключение TACZ,
  `All 2 required tests passed :)` (подменный jar удалён из run/mods)
- В игре: мод проверялся в реальном клиенте через PrismLauncher (инстанс «1.20.1 Forge», flatpak),
  jar 2.9.3 установлен; для применения нужен перезапуск игры.
- `./gradlew runClient` отдельно НЕ использовался — клиентская проверка идёт через PrismLauncher,
  автотесты через runGameTestServer.
- Особенность dev-теста: runGameTestServer после `All N required tests passed :)` не завершается сам
  (висит на остановке сервера) — гасить по таймауту; результат смотреть в run/logs/latest.log.

## Команды
- Сборка jar: `cd ~/IdeaProjects/SVO && ./gradlew renameJar --no-daemon --console=plain`
- Гейм-тест с TACZ:
  `JAVA_TOOL_OPTIONS="-Dmixin.env.remapRefMap=true -Dmixin.env.refMapRemappingFile=/tmp/opencode/srg2official.srg" timeout 280 ./gradlew runGameTestServer --no-daemon --console=plain`
- Гейм-тест без TACZ: `timeout 150 ./gradlew runGameTestServer -PwithoutTacz --no-daemon --console=plain`
- Установка: `build/libs/svo-2.9.3.jar` копируется в mods:
  - Prism: `/home/eblan/.var/app/org.prismlauncher.PrismLauncher/data/PrismLauncher/instances/1.20.1 Forge/minecraft/mods/`
  - CurseForge: `/home/eblan/Documents/curseforge/minecraft/Instances/1/mods/`
  - Desktop: `/home/eblan/Desktop/` (копия для удобства)
  Старые jar из mods удалить.

## Среда (критично)
- Ubuntu 24.04 noble, fish shell, юзер eblan
- РФ: JetBrains (451), maven.minecraftforge.net, build.lwjgl.org, библиотеки Mojang — блокировки/таймауты
- Cloudflare WARP в PROXY-режиме: SOCKS5 127.0.0.1:40000
- gradle.properties: systemProp.socksProxyHost=127.0.0.1, systemProp.socksProxyPort=40000;
  старых http.proxy-строк быть не должно; после правок ./gradlew --stop
- Prism Launcher 12 (flatpak), инстанс «1.20.1 Forge»: Settings → Proxy → SOCKS5 127.0.0.1:40000
- Логи игры Prism: `/home/eblan/.var/app/org.prismlauncher.PrismLauncher/data/PrismLauncher/instances/1.20.1 Forge/minecraft/logs/latest.log`
- Загрузки кэшируются один раз → дальше офлайн
- TACZ локальный артефакт в libs/maven; для dev-тестов srg-ремап `/tmp/opencode/srg2official.srg`
- IDEA 2026.3.2 в /opt; zerotier apt-репо удалён (451); Amnezia PPA — запасной VPN

## Правила для агента
- JDK 17. «Forge требует JDK 8 для mappings» — галлюцинация прошлой модели
- Верить логам и артефактам, не пересказам. Compile ≠ MVP
- API проверять по official mappings 1.20.1, методы не выдумывать
- На Fabric не переезжать: сеть лечится прокси, переезд не помогает
- Делать бекапы перед изменениями; версия мода: последняя цифра = число фиксов
- Не выдумывать факты/фиксы; если идея плохая — говорить сразу; отвечать кратко
