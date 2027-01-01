# План проверки

| Проверка | Команда или действие | Ожидаемый результат |
|---|---|---|
| Сборка | `./tools/build-windows.ps1 clean build test` | JUnit, Python-тесты, проверка JAR и сборка datapack |
| Траектория штриха | JUnit `ScreenStrokeTest` | Точка идёт за мышью 1:1, останавливается у краёв окна, при упоре не копит точки; направление берётся из последнего отрезка (окно привязано к голове записи), микро-дрожь не меняет направление; после отпускания запись затухает |
| Ориентация клинка | JUnit `BladeFollowTest` | Экранные координаты точно переводятся в пространство камеры при фиксированном FOV руки 70°; клинок жёсткий, остриё на виртуальной точке, ось y экрана отражается |
| След | JUnit `TrailGeometryTest` | Лента тянется по пути, сужается и гаснет к хвосту, нулевые сегменты пропускаются, истёкшие точки не рисуются |
| Автопроверка в игре | `python tools/test_instance.py launch --combat-checks --combat-mode trail` | Штрих ведётся теми же точками входа, что и настоящая мышь: ведёт точку вправо/вниз/по диагонали, направление совпадает с отрезком (dot ≥ 0.9), камера не вращается, остриё проецируется в виртуальную точку (≤ 1 px), след затухает; завершается `trail PASS` |
| Настоящая мышь | В выделенном test instance выполнить `/bctest watch`, затем удерживать ЛКМ с мечом и вести мышь | Лаборатория пишет настоящие mouse down/move/up и состояние штриха в `logs/latest.log` (`BC-WATCH`), камера при штрихе неподвижна |
| Ваниль вне штриха | Вручную: без меча кликнуть по блоку/сущности, покрутить камеру, открыть меню | Штатное поведение: атака, ломание, камера, экраны; мод ничего не перехватывает |
| След и меч в игре | Вручную: с мечом удерживать ЛКМ и вести мышь, отпустить | Яркая узкая лента за точкой, сужается и быстро гаснет; меч первого лица идёт по экранному пути, после отпускания возвращается к обычному виду |
| GUI scale / окно | Вручную: изменить GUI Scale и размер окна во время штриха | След и меч остаются на экранном пути, точка не выходит за края |
| Генерация | `python -m unittest discover -s tools -p "test_*.py" -v` | Совпадение функций, границ и числа сущностей |
| Production | `python tools/test_instance.py install`, затем `launch` | Строка `BladeCraft client initialized`, миксины применены без ошибок |
| Карта | `/function bladecraft_lab:build`, затем `verify` | Сообщение `All seven Lab regions verified` |
| Осмотр | `scenario/anatomy`, затем `warp/anatomy` | Шесть образцов на постаментах |
| Нагрузка | `scenario/performance_<число>`, затем `warp/performance` | Количество совпадает с заданным |
| Research | `python tools/test_instance.py launch --environment research` | Совместная загрузка группы, проверка модели и меню Emotecraft |

### Blade Mode, стены и скорость (ручная проверка)

| Действие | Ожидаемый результат |
|---|---|
| `R`, затем наблюдать за мобом | Мир замедлен, камера неподвижна, счётчик 0/6 |
| Нарисовать зигзаг | Прямые отрезки с острыми углами и белыми узлами |
| Отрезки по одному зомби | Цвет идёт от белого или жёлтого к красному |
| `R` | Время нормальное, удары идут по порядку, урон проходит по каждому отрезку |
| Шестой отрезок и отпускание ЛКМ | Исполнение начинается само |
| Смерть, смена предмета, выход из мира во время планирования | Скорость мира восстановлена (`/tick query`) |
| Открытый в LAN мир и сервер | Blade Mode не включается |
| Зажать ЛКМ рядом с мобом, отойти и убить цель | Камера плавно держит ближайшего моба и переходит на следующего |
| `V`, затем зажать ЛКМ | Камера неподвижна, выводится «Захват цели: выключен» |
| `R` в разных GUI Scale | Затемнение и рамка на весь экран, при исполнении вспышка |
| Вести клинок в стену и вдоль неё | Остриё останавливается и скользит |
| Медленно войти в хитбокс и ускориться внутри | Урона нет; быстрый вход снаружи наносит урон |

Для команд без полного префикса используйте `/function bladecraft_lab:`. После задержки сценария число загруженных сущностей можно проверить через `/execute if entity @e[tag=bc_lab_performance]`. Тестировать следует в выделенном мире. Подробности приведены в [Test Lab](TEST_LAB.md).

Перед `trail` выключите захват клавишей `V` или уберите мобов: сценарий проверяет неподвижную камеру.

Синтетический сценарий `trail` прогоняет реальные клиентские точки входа и рендер, но не заменяет проверку настоящей мышью; обе проверки обязательны.

Результаты, ограничения и ссылки на доказательства находятся в [статусе](PROJECT_STATUS.md).


### Этап 3 — кубическая поверхностная вокселизация

| Проверка | Команда или действие | Ожидаемый результат |
|---|---|---|
| Форма ячейки | JUnit `CubicSurfaceVoxelizerTest.createsAxisAlignedCubesForSurface` | Все ячейки имеют равные X/Y/Z рёбра, размер равен `voxelSize`; регион и материал сохраняются |
| Пустое пространство | `doesNotFillEmptySpaceInsidePartBounds` | Поверхностные треугольники создают кубические ячейки только рядом с поверхностью; пустая часть общего bounds не превращается в сплошной объём |
| Бюджет | `enforcesCandidateBudget` | Чрезмерная детализация завершается явной ошибкой до неконтролируемого выделения памяти |
| Ручной smoke | Создать `AnatomyGeometry` с одним треугольником и вызвать `voxelizeSurface(0.25, 1000)` | Непустой sparse-набор кубических ячеек; для эталонного треугольника ожидается 15 ячеек |
| Minecraft runtime | После сборки отобразить `VoxelizationResult.cells()` как wireframe/solid cube debug primitives | Кубы одинакового размера, следуют поверхности модели; никаких Minecraft Entity на ячейку |


### Локальная адаптивная кубическая вокселизация

| Проверка | Ожидаемый результат |
|---|---|
| `AdaptiveCubicSurfaceVoxelizerTest.refinesOnlyNearFocusAndKeepsEveryCellCubic` | В focus area появляются меньшие кубы, вне focus сохраняются крупные; каждая ячейка имеет одинаковые рёбра |
| `preservesAnatomyAndMaterialOnRefinedCells` | Все дочерние ячейки сохраняют анатомическую область и материал исходной поверхности |
| `respectsCandidateBudget` | Превышение лимита завершается явной ошибкой |
| Ручной Java smoke | Для эталонной поверхности есть coarse 1.0 и fine 0.25 cells; все клетки кубические |


### Детализация от подтверждённого контакта

| Проверка | Ожидаемый результат |
|---|---|
| `AnatomyContactVoxelizerTest.confirmedSurfaceContactTriggersLocalRefinement` | Точный surface contact запускает локальную adaptive voxelization; результат содержит тот же контакт и только кубические ячейки |
| `missDoesNotProduceContactOrVoxelization` | Промах narrow-phase не создаёт контакт и не может запустить детализацию |
| `rejectsContactFromAnotherSnapshot` | Контакт от другой/устаревшей геометрии отвергается |
| `rejectsInvalidFocusRadius` | Нулевой или отрицательный радиус отклоняется |


### Этап 3 — anatomy snapshot cache

| Проверка | Действие | Ожидаемый результат |
|---|---|---|
| Snapshot reuse | Несколько запросов `snapshotCached` для той же сущности в одном render frame | Один проход извлечения ModelPart; все запросы получают тот же immutable snapshot |
| Frame refresh | Запросить snapshot той же сущности с новым render-frame ID | Геометрия переснимается с текущей интерполированной позой |
| Entity invalidation | Вызвать `VanillaModelAnatomy.invalidateSnapshot(entity)` | Следующий запрос пересоздаёт snapshot |
| World cleanup | Вызвать `VanillaModelAnatomy.clearSnapshots()` при смене мира | Кэш очищен; старые snapshot не удерживаются |
| Exact hit integration | Проверить контакт клинка с поверхностью ModelPart и пустой участок entity AABB | Пока NOT IMPLEMENTED: `BladeHits` использует swept AABB; до подключения posed mesh результат не считается проверкой этапа 3 |


### Stage 3 — sampled triangle-surface sweep query
- Added `AnatomyGeometry.raycastSurfaceOnly(...)`: it ignores bounds-only fixture parts and only accepts intersections with extracted triangles.
- Added `AnatomySweepQuery`: deterministic temporal samples and blade lanes cast the blade's per-lane movement segment against the posed triangle mesh. Returned contacts include temporal and along-blade fractions.
- Broad-phase part bounds only prune triangle work; an empty region inside an enclosing AABB cannot become a confirmed contact.
- This is a sampled narrow-phase approximation, not an exact continuous swept-volume solver. It is not yet wired into `BladeHits`; live model snapshot capture and coordinate-space alignment must be verified before that integration.
- Tests added for a surface hit, empty broad-phase area, bounds-only rejection, and invalid sampling.

### Stage 3 — narrow-phase bridge (latest)

- Added `AnatomyTargetRegistry`, a tick-scoped render-to-combat bridge for immutable world-space anatomy snapshots.
- `BladeHits` now uses `AnatomySweepQuery` when a current-tick snapshot is published; the entity AABB remains broad-phase only in that path.
- If no snapshot is available, the existing AABB collision path remains as a compatibility fallback. No vanilla renderer currently publishes snapshots, so ordinary gameplay still follows the fallback until the model-capture hook is completed.
- Added registry tests for frame scoping, invalidation, clearing, and null validation.
- NOT VERIFIED: Fabric compile, Minecraft runtime, and actual renderer publication. This is an integration seam, not yet end-to-end anatomy collision.

### Этап 3 — проверка в клиенте

F8-оверлей удалён. Результат удара виден в action bar и в `latest.log` (`Blade contact: ...`).

| Проверка | Действие | Ожидаемый результат |
|---|---|---|
| Запуск | Зайти в мир | Нет ошибок Mixin; при первом мобе рядом `Anatomy capture active: type=..., regions=[...]` без одних `UNKNOWN` |
| Области | Ударить зомби в голову, торс, руку, ногу | Action bar называет соответствующую область, частицы на поверхности |
| Пустота | Провести мечом вплотную рядом с головой, не задевая модель | Нет урона и сообщения |
| Модели | Скелет, крипер, корова, паук, железный голем, детёныш зомби | Есть область, нет `HITBOX (no model surface)` |
| Blade Mode | Линия мимо модели внутри hitbox | Цель не выбирается |
| Производительность | 20 мобов рядом | Нет заметных просадок |

### Повреждения по частям тела (этап 3, ручная проверка)

Нажать `N` (подсветка) и `B` (проверка скорости выключена).

| Действие | Ожидаемый результат |
|---|---|
| Провести клинком по руке зомби | Красные воксели только полосой там, где прошёл клинок; в сообщении `right_arm` или `left_arm` |
| Дать зомби идти, поворачиваться, поднимать руки | Полоса остаётся на том же месте руки |
| Провести мимо головы внутри хитбокса | Нет сообщения и урона |
| Два разных паучьих участка: нога и брюшко | Разные имена частей; брюшко — `ABDOMEN` |
| Повторить взмах рядом с прежним | Число `voxels` растёт |
| Детёныш, крипер, скелет, корова, железный голем | Полоса лежит на поверхности модели |
| Blade Mode, отрезок по мобу | После исполнения на мобе осталась полоса |
| `scenario/performance_<число>`, взмахи в толпе | Нет заметных рывков; записать FPS и память (F3) |

### Этап 4 — Cutting Lab (ручная проверка, ещё не проводилась)

`/function bladecraft_lab:warp/cutting`, между сценариями `reset/cutting`. `B` выключает проверку скорости, `N` показывает удалённые воксели.

| № | Действие | Ожидаемый результат |
|---|---|---|
| 1 | Неглубоко задеть руку зомби | Выемка с красным срезом, рука на месте |
| 2 | Рубить руку с разной глубиной и скоростью | Мелкий удар оставляет выемку, глубокий быстрый отделяет кусок ниже разреза |
| 3 | Горизонтальный, вертикальный и косой удары | Срез идёт по удару, сквозь модель не видно |
| 4 | Голова, торс, нога зомби; нога паука; тело коровы | Режется в месте удара |
| 5 | Два слабых удара в одно место | Второй доводит разрез |
| 6 | Разрезать культю ещё раз | Отделяется следующий кусок |
| 7 | Взмах по пустоте на месте отрубленной руки, в том числе в Blade Mode | Нет попадания |
| 8 | Дать зомби идти и поворачиваться; отойти дальше 8 блоков; убить | Раны остаются на частях, не восстанавливаются, видны в анимации смерти |
| 9 | Скелет, железный голем | Кость режется труднее; голем получает только борозду |
| 10 | Детёныш, hat и второй слой, броня | Записать расхождения слоёв |
| 11 | `scenario/performance_10` и `_25`, взмахи в толпе | Записать FPS, рывки, память (F3) |
| 12 | Регресс: штрих, камера, захват, Blade Mode, стены | Как в этапах 2–3 |
| 13 | Лог запуска | Нет ошибок Mixin |
