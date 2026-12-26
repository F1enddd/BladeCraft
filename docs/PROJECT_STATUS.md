# Статус проекта

## Этап 1 — ACCEPTED

Пользователь подтвердил принятие этапа 1 и разрешил перейти к этапу 2.

| Статус | Результат |
|---|---|
| VERIFIED | Чистая сборка Gradle, JUnit, Python-тесты, проверка production JAR и сборка datapack |
| VERIFIED | Minecraft 1.21.1 на Java 21 загрузил установленный BladeCraft с Fabric Loader 0.16.10 |
| VERIFIED | В одиночном мире построены семь площадок. Проверка контрольных блоков и табличек вывела `All seven Lab regions verified` |
| VERIFIED | В игре осмотрены образцы Anatomy Lab и стойки брони. Проверена очистка предметов внутри площадок |
| VERIFIED | Сценарий 100 существ вернул `Test passed, count: 100`. Остальные количества проверены тестами генератора |
| VERIFIED | Отдельный research-клиент с Loader 0.19.3 загрузил BladeCraft, Fabric API, GeckoLib, Critters, Emotecraft, Architectury и YACL. В мире наблюдались выдра и предпросмотр Emotecraft |
| VERIFIED | Caliko собран из исходников с четырьмя успешными тестами. JOML собран из исходников задачей `jar` |
| VERIFIED | SHA-256 production JAR совпал с установленными копиями в обеих средах |
| NOT VERIFIED | Все варианты нагрузки в игре, длительные замеры CPU/GPU, все анимации сторонних существ, повторная загрузка сохранённых сторонних сущностей |
| NOT VERIFIED | Другие версии Minecraft, загрузчики и ОС, совместимость будущих миксинов и самостоятельная сборка остальных кандидатов |
| KNOWN LIMITATION | По уточнению пользователя выбор тестового меча с зачарованием предполагается через стандартную команду `give`. Отдельная система не требуется |
| KNOWN LIMITATION | Первая исследовательская загрузка с Loader 0.16.10 не прошла. На 0.19.3 клиент загрузился, но GeckoLib сообщил об ошибке разбора `sit` с `easeinoutsine`, а Critters сообщил об отсутствии data fixer |
| KNOWN LIMITATION | Удаление сущностей затрагивает загруженные чанки. Для очистки лежащих предметов предусмотрена отдельная команда с границами площадок |
| KNOWN LIMITATION | Windows-сборка использует временный ASCII-диск при кириллице в пути. Офлайн-клиент может сообщать о недоступности сетевых служб Mojang |

## Доказательства

- [Проверка production](evidence/lab-check.log) и [сценарии](evidence/lab-scenarios.log)
- [Anatomy Lab](evidence/lab-anatomy.png) и [Armor Lab](evidence/lab-armor.png)
- [Исследовательский запуск](evidence/research-check.log), [первый отказ](evidence/research-loader-failure.log), [модель выдры](evidence/research-otter.png) и [меню Emotecraft](evidence/research-emote-menu.png)
- [Сборки библиотек](evidence/source-builds.log)
- [Каталог](MOD_RESEARCH.md), [команды лаборатории](TEST_LAB.md) и [план проверки](TEST_PLAN.md)

SHA-256 JAR `34ca9d131faf5321653a9c63ff8928c3c4187454c3fe8f14bd524b020ed95cba`.

## Среды и Git

Production и research находятся в отдельных каталогах `%LOCALAPPDATA%/BladeCraft/test-instance` и `%LOCALAPPDATA%/BladeCraft/research-instance`. Моды исследования в production не устанавливались. Миры и настройки сохранены.

Удалённый репозиторий — [F1enddd/BladeCraft](https://github.com/F1enddd/BladeCraft), ветка `master`. Публикация изменений этапа проверяется через `git ls-remote`.

## Этап 2 — IN PROGRESS

Пользователь подтвердил, что этап реализует только игровые механики Minecraft. Этап 3 не начат.

| Статус | Результат |
|---|---|
| VERIFIED | Детерминированная fixed-step динамика с массой хвата, инерцией, ограничениями позиции и углов; отпускание возвращает меч в стойку без скачка |
| VERIFIED | 15 JUnit-тестов проверяют оба хвата, возврат, столкновение, solver двух звеньев, AABB/swept geometry, запись и исполнение Blade Mode, угол/скорость/материал и зачарованные оценки |
| VERIFIED | `src/test/resources/trajectories/basic_sweep.csv` повторно воспроизводится идентичными состояниями |
| VERIFIED | Чистые `clean build test`: JUnit и все 10 Python-тестов проходят |
| VERIFIED | JAR установлен в выделенный production test instance с Fabric API 0.116.19+1.21.1; Minecraft 1.21.1 и Fabric Loader 0.16.10 запустили BladeCraft и вошли в одиночный мир |
| NOT VERIFIED | Интерактивная проверка движения мышью, фиксации камеры, обоих хватов, стены, обычного попадания, третьего лица, preview и замедления времени |
| NOT VERIFIED | Ключевые игровые скриншоты и подтверждение положения рук в настоящем мире |
| KNOWN LIMITATION | Проверка окна Minecraft через computer-use остановилась физической клавишей Escape. Запуск подтверждён логом, но ввод в игре и визуальные состояния не проверены |

Этап остаётся `IN PROGRESS`. Для обычного урона мод отправляет серверу стандартную атаку Minecraft. Вектор клинка подтверждается swept-проверкой по текущему vanilla AABB сущности; этап не добавляет анатомическую геометрию, рассечение или ragdoll.

Текущая работа приостановлена по запросу пользователя после выявления проблем интеграции рендера и автоматизации. Подробный handoff с точками входа, диагностическими наблюдениями и оставшимися проверками находится в [STAGE2_HANDOFF.md](STAGE2_HANDOFF.md). Счётчик тестов и SHA-256 ниже относятся к более раннему состоянию и требуют повторной проверки перед итоговым отчётом.

Ключевой лог установки и входа в мир: [stage2-startup.log](evidence/stage2-startup.log). SHA-256 production JAR: `5ee56e4ff05ac885d7c7eb5b7b64208a3fe044af964e36cf43e4470c32f56899`.
