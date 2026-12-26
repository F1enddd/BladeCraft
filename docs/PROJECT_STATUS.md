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
| VERIFIED | Чистая сборка прошла 41 JUnit и 10 Python-тестов. Проверены динамика, фильтр мыши, подавление мелкого шума, быстрый ввод, интерполяция и направления ударов |
| VERIFIED | Предыдущая сборка до фильтра мыши прошла Test Lab `poses PASS` для шести сочетаний перспективы и хвата. После нового фильтра полный сценарий поз пока не подтвердился: первый прогон прерван потерей фокуса на 213-м тике, повторный остановлен пользователем до начала сценария |
| VERIFIED | Последняя сборка установлена в выделенный test instance. После фильтра мыши `blade PASS`: 18 поз, 596 замороженных тиков integrated server, ноль разрешённых игровых тиков, воспроизведение и возврат в READY |
| VERIFIED | После фильтра мыши Test Lab `wall PASS`: 22 контакта клинка с block collider, 30 удержанных тиков; временные блоки восстановлены |
| VERIFIED | После фильтра мыши Test Lab `combat PASS`: два стандартных attack packet уменьшили здоровье скелета с 20 до 10.08; нет ванильного swing или mining |
| VERIFIED | `src/test/resources/trajectories/basic_sweep.csv` повторно воспроизводится идентичными состояниями |
| VERIFIED | SHA-256 production JAR совпал с установленным JAR: `A4654254B63F2941377E9E86B66AA55D6293CFF11996E02B0014CC91122B945B` |
| NOT VERIFIED | Реальный drag мышью через Computer Use и субъективная плавность на устройстве пользователя. Захват окна Minecraft вернул кадр Яндекс Браузера, а активация/обновление окна завершилось ошибкой; Test Lab `watch` остановился при потере фокуса |
| NOT VERIFIED | Полный `poses PASS` на последней сборке с фильтром мыши и повторяемый нативный drag через Computer Use |
| KNOWN LIMITATION | `poses`, `blade`, `wall` и `combat` используют повторяемые синтетические события Test Lab. Они проверяют игровую интеграцию и состояние, но не заменяют реальный ввод мышью |

Этап остаётся `IN PROGRESS`. Для обычного урона мод отправляет серверу стандартную атаку Minecraft. Вектор клинка подтверждается swept-проверкой по текущему vanilla AABB сущности; этап не добавляет анатомическую геометрию, рассечение или ragdoll.

`CombatInput` перехватывает первое нажатие ванильного `startAttack` для меча в активном одиночном мире. Возврат к штатным действиям отделён от визуального смешивания. Направление удара интерполируется между client ticks, движение использует критическое демпфирование, а `MouseMotionFilter` ослабляет мелкие чередующиеся дельты и сохраняет быстрый ответ на крупный flick. Субъективная плавность всё ещё не подтверждена нативным движением мыши.

Скриншоты: [горизонталь](evidence/stage2-control-horizontal-latest.png), [диагональ](evidence/stage2-control-diagonal-latest.png), [стена после фильтра](evidence/stage2-filter-wall.png), [удар после фильтра](evidence/stage2-filter-combat.png), [план Blade Mode после фильтра](evidence/stage2-filter-blade-plan.png), [воспроизведение после фильтра](evidence/stage2-filter-blade-playback.png). Логи предыдущих успешных запусков: [poses](evidence/stage2-control-poses-runtime.log), [Blade Mode](evidence/stage2-blade-runtime.log), [стена](evidence/stage2-wall-runtime.log).
