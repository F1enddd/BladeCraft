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
| VERIFIED | Чистая сборка прошла 39 JUnit и 10 Python-тестов. Проверены инерция, быстрый/плавный ввод, отсутствие повторных колебаний после импульса, интерполяция направления между игровыми тиками, столкновения, оба хвата и Blade Mode |
| VERIFIED | Последняя сборка установлена в выделенный test instance. Test Lab `poses PASS`: шесть сочетаний перспективы и хвата, горизонтальные/вертикальные/диагональные удары, камера осталась на yaw −180°/pitch 25°. `blade PASS`: 18 записанных поз, 594 замороженных тика integrated server, воспроизведение и возврат в READY |
| VERIFIED | `src/test/resources/trajectories/basic_sweep.csv` повторно воспроизводится идентичными состояниями |
| VERIFIED | SHA-256 production JAR совпал с установленным JAR: `BDF979CFEB30257433AA49360E83508FBFF85AD75FB31E7E9EBD472AC7DCDC33` |
| NOT VERIFIED | Реальный drag мышью через Computer Use и субъективная плавность на устройстве пользователя. Захват окна Minecraft вернул кадр Яндекс Браузера, а активация/обновление окна завершилось ошибкой; Test Lab `watch` остановился при потере фокуса |
| NOT VERIFIED | Столкновение со стеной и нанесение обычного урона мобу в игровом клиенте |
| KNOWN LIMITATION | Текущие `poses` и `blade` используют повторяемые синтетические события Test Lab. Они проверяют игровую интеграцию и состояние, но не заменяют реальный ввод мышью |

Этап остаётся `IN PROGRESS`. Для обычного урона мод отправляет серверу стандартную атаку Minecraft. Вектор клинка подтверждается swept-проверкой по текущему vanilla AABB сущности; этап не добавляет анатомическую геометрию, рассечение или ragdoll.

`CombatInput` перехватывает первое нажатие ванильного `startAttack` для меча в активном одиночном мире. Возврат к штатным действиям отделён от визуального смешивания. Для устранения визуальных скачков направление удара теперь интерполируется между client ticks, а движение использует критическое демпфирование. Остаются нативная проверка мышью, контакт со стеной и подтверждение обычного урона мобу.

Скриншоты текущих направлений: [горизонталь](evidence/stage2-control-horizontal-latest.png), [диагональ](evidence/stage2-control-diagonal-latest.png), [план Blade Mode](evidence/stage2-blade-plan.png), [воспроизведение](evidence/stage2-blade-playback.png). Логи: [Test Lab poses](evidence/stage2-control-poses-runtime.log), [Blade Mode](evidence/stage2-blade-runtime.log).
