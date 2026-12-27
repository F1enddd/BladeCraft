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
| VERIFIED | Направление удара: ось клинка следует собственной физике меча (импульс взмаха + накопленная цель); горизонтальный взмах не укладывает клинок боком и не копит ролл. Регрессия `StrikeDirectionRegressionTest` |
| VERIFIED | Кромка ведёт рез в плоскости взмаха: новый канал roll цели запястья из `WeaponTransform.swingTipVelocity`/`rollForEdge`; отклонение кромки от направления реза 0.4-6° на кардинальных ударах, обратный взмах проворачивает запястье в бэкхенд без кувырков. Регрессия `verticalStrokeRollsTheEdgeIntoTheCutPlane`, `leftwardStrokeTurnsTheWristTowardTheBackhandCutWithoutTumbling` |
| VERIFIED | Диагональные удары у верхней мёртвой точки: лимиты наклона больше не доходят до полюса параметризации elevation/yaw (ANGLE_MAX.x 0.45, ANGLE_MIN.x -2.08), ранее удар вверх-вправо схлопывался в чисто вертикальный. Регрессия `sustainedDiagonalStrokeKeepsBothComponentsNearTheTop` |
| VERIFIED | Отзывчивость: импульс взмаха достигает углового состояния тем же тиком (`fastStrokeReachesTheBladeWithinOneClientTick`); жёсткость пружин и фильтр не менялись - направление чинилось причиной, а не скоростью |
| VERIFIED | Blade Mode «перо = остриё»: нарисованная мышью траектория, предпросмотр и воспроизведение - один путь; у границы досягаемости запястье дозапрокидывается на перо, перо покоится на границе без дрожания (`penRestsOnTheReachBoundaryWithoutJitterAndStaysReachable`) |
| VERIFIED | Фантомный импульс при захвате курсора устранён: `MouseHandlerMixin` пропускает первый `onMove` (`ignoreFirstMove`), как и ваниль для камеры |
| VERIFIED | Устойчивая кромка: базис кромки не вырождается ни в одной позе (`downThenHorizontalStrokeNeverDegeneratesTheEdge`, PoseIntegrationTest) |
| VERIFIED | Blade Mode записывает нарисованную мышью траекторию острия на плоскости удара; полный цикл 12 этапов с контактом и скоростью урона (`BladeModeDrawTrajectoryTest`, `BladeModeLoopSimulationTest`) |
| VERIFIED | Чистая сборка: 66 JUnit и 10 Python-тестов, production JAR и datapack Test Lab |
| VERIFIED | Симуляции игровых сценариев той же геометрией: `wall` достигает block collider, `combat` достигает скелета с допустимой скоростью удара (`InGameScenarioSimulationTest`) |
| NOT VERIFIED | Прогон в Minecraft на выделенном test instance (poses/wall/combat/blade) для этой сборки; требуется запуск `tools/test_instance.py` на Windows-машине пользователя |
| NOT VERIFIED | Нативный drag мышью через Computer Use и субъективная плавность на устройстве пользователя |
| NOT VERIFIED | Причина "резкого прыжка камеры вниз" в автотестах: статический анализ 1.21.1 не находит механизма (ваниль обнуляет накопленные дельты каждый кадр, блокировка камеры включается тем же кадром, что и ЛКМ); сценарий `poses` проходит с жёсткой проверкой камеры. Требуется воспроизведение с `/bctest watch` логом |
| BLOCKED | Push в GitHub: в Linux-среде разработки нет учётных данных remote (https-аутентификация недоступна). Локально готовы 4 коммита (`5ff23c7`, `3fed2ca`, `58ebbfb`, `b3b06e2`) впереди `origin/master` (`4d563ea`); отправить `git push origin master` с машины, где настроены учётные данные, и сверить `git ls-remote` |
| KNOWN LIMITATION | Автотесты сценариев `poses`, `wall`, `combat`, `blade` используют синтетические события Test Lab; они не заменяют реальный ввод мышью |
| KNOWN LIMITATION | В крайних углах конверта удара перо честно останавливается у границы досягаемости руки - предпросмотр показывает фактическую линию удара |

Этап остаётся `IN PROGRESS`. Для обычного урона мод отправляет серверу стандартную атаку Minecraft. Вектор клинка подтверждается swept-проверкой по текущему vanilla AABB сущности; этап не добавляет анатомическую геометрию, рассечение или ragdoll.

`CombatInput` перехватывает первое нажатие ванильного `startAttack` для меча в активном одиночном мире. Возврат к штатным действиям отделён от визуального смешивания. Мышь питает три канала: сглаженные цели хвата и запястья (pitch/yaw), сырые импульсы броска и канал roll кромки из плоскости взмаха, поэтому замах начинается тем же тиком, кромка ведёт рез, а инерция остаётся в fixed-step пружине. Ось клинка следует физике меча; `MouseMotionFilter` ослабляет только мелкие чередующиеся дельты. Blade Mode записывает траекторию острия, нарисованную мышью на плоскости удара (перо = остриё, у границы досягаемости запястье дозапрокидывается на перо), и исполняет её кинематически с контактами и уроном. Субъективная плавность ещё не подтверждена нативным движением мыши.

Скриншоты: [горизонталь](evidence/stage2-control-horizontal-latest.png), [диагональ](evidence/stage2-control-diagonal-latest.png), [стена после фильтра](evidence/stage2-filter-wall.png), [удар после фильтра](evidence/stage2-filter-combat.png), [план Blade Mode после фильтра](evidence/stage2-filter-blade-plan.png), [воспроизведение после фильтра](evidence/stage2-filter-blade-playback.png). Логи предыдущих успешных запусков: [poses](evidence/stage2-control-poses-runtime.log), [Blade Mode](evidence/stage2-blade-runtime.log), [стена](evidence/stage2-wall-runtime.log).
