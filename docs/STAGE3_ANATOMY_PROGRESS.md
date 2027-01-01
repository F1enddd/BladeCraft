# Этап 3 — Voxel Anatomy: промежуточный отчёт

## Выполнено в текущей рабочей копии

- Добавлено независимое от Minecraft math-ядро `dev.bladecraft.anatomy`: double-precision vector, AABB, slab ray intersection.
- Добавлен контракт `AnatomyGeometry`: narrow-phase запрос по списку актуальных геометрических частей возвращает ближайший контакт, точку, нормаль, анатомическую область и материал.
- Добавлены расширяемые семантические профили для гуманоидов, скелетов, криперов, пауков, железного голема и базовый профиль четвероногого существа.
- Добавлен sparse adaptive octree: subdivision выполняется только для листьев, пересекающих подтверждённую область контакта; повторный запрос той же глубины не размножает листья.
- Добавлены JUnit-тесты для промаха, попадания и ближайшей области, нормали, профилей и локальности subdivision.

## Важные ограничения текущей реализации

- Профильные AABB — семантические стартовые envelopes, а не точная геометрия ванильной модели. Их нельзя использовать как окончательное подтверждение попадания по рендер-модели.
- `AnatomyGeometry` уже принимает posed boxes, но extraction кубов `ModelPart` и применение текущих pose/transform ещё не подключены.
- Sparse octree пока хранит пространственные ячейки; occupancy/voxelization реальной поверхности и локальный материал по кубам модели ещё не подключены.
- Нет интеграции с `CombatEngine`, поэтому текущий vanilla урон не изменён и пустой участок entity bounding box ещё не отфильтровывается в бою.
- Нет клиентского Anatomy/Performance Lab сценария и игрового runtime-теста.

## Исследование сторонних материалов

- `limb-by-limb-main` содержит LGPL-3.0 и исходники под `fr.limbbylimb`. На текущем этапе его функциональность расчленения/ragdoll не переносится: это будущие этапы. Авторство и URL будут внесены в NOTICE при фактическом заимствовании кода.
- `skin-deep-mode-0.5V.zip` — CurseForge modpack manifest, не исходники Skin Deep. Manifest указывает Minecraft 26.3 / Fabric 0.20.1. Он не даёт исходного кода или лицензии самого мода. Его можно использовать как визуально-технический референс; код не копируется. Воксельное представление BladeCraft реализуется самостоятельно.

## Проверки

- VERIFIED: `javac 21` компилирует все новые production-классы пакета `dev.bladecraft.anatomy`.
- NOT VERIFIED: JUnit suite — Gradle wrapper не смог скачать Gradle 8.12.1 из-за отсутствия DNS/сети (`UnknownHostException: services.gradle.org`).
- NOT VERIFIED: полная сборка/remap JAR, Fabric/Minecraft integration, installed-client test, GUI behavior, performance/memory measurements.
- BLOCKED: Git commit/push — предоставленный ZIP не содержит `.git`; `git status` и `git remote` подтверждают отсутствие репозитория и настроенного remote. Нельзя безопасно создать commit/push из этого архива.

Статус этапа: IN PROGRESS. Не READY FOR REVIEW.

## Итерация 2 — posed geometry query foundation

- `AnatomyGeometry.raycast` теперь нормализует направление и возвращает физическую дистанцию, точку, нормаль поверхности, направление луча, анатомическую область и материал.
- `Bounds3d` возвращает корректную гранную нормаль для slab intersection; луч, начавшийся внутри геометрического объёма, сообщает первую поверхность выхода. Нулевое направление и некорректная дистанция отклоняются.
- Добавлен `Transform3d`: translation + scale + Euler X/Y/Z; преобразование AABB использует все восемь углов и формирует консервативную world AABB. Это фундамент для pose snapshots, но не замена иерархии `ModelPart`.
- Добавлен `AnatomyGeometry.query(area)` для локальных запросов геометрии, не создающих попадание или урон сами по себе.
- Добавлены JUnit-кейсы для нормализованного направления/дистанции, выхода луча из объёма, некорректного направления, преобразования повёрнутых bounds и локального spatial query.

### Проверки итерации 2

- VERIFIED: `javac 21` компилирует все классы `dev.bladecraft.anatomy`.
- VERIFIED: отдельный Java smoke harness прошёл проверки направления/нормали/дистанции, ray-from-inside и преобразования повёрнутого AABB (`Anatomy smoke checks PASS`).
- NOT VERIFIED: JUnit и полная Gradle-сборка — wrapper требует Gradle 8.12.1, скачивание заблокировано DNS (`services.gradle.org`).
- NOT VERIFIED: интеграция с `ModelPart`, текущие анимационные pose и игровые попадания. Transform3d пока является математическим контрактом; реальный vanilla model adapter ещё не подключён.
- NOT VERIFIED: установленный Minecraft-клиент, Anatomy/Performance Lab, скриншоты и измерения памяти.
- BLOCKED: commit/push — архив не содержит `.git` и remote.


## Итерация 3 — segment/plane query и измеримость sparse tree

- Добавлен `Plane3d`: нормализованная плоскость через точку и нормаль, signed distance и точный тест пересечения плоскости с AABB по проекционному радиусу.
- `AnatomyGeometry.query(Plane3d)` возвращает только анатомические части, пересекаемые кандидатом-плоскостью. Это геометрический запрос для будущего Cutting Engine; геометрия не изменяется и рассечение не имитируется.
- Добавлен `raycastSegment(start, end)` — конечный запрос по центральной линии движения клинка. Он подтверждает контакт только по занятым anatomy bounds и возвращает ближайший контакт. Толщина клинка и swept-volume collision пока не моделируются.
- `AdaptiveVoxelTree` теперь предоставляет `nodeCount()` и приблизительную оценку структурной памяти по заданному бюджету байт на узел; повторное subdivision той же области/глубины проверено на идемпотентность.
- Добавлены JUnit-кейсы для конечного сегмента (hit/miss/нулевая длина), запроса плоскости, нормализации/нулевой нормали и метрик дерева.

### Проверки итерации 3

- VERIFIED: `javac --release 21` компилирует весь пакет `dev.bladecraft.anatomy`.
- VERIFIED: отдельный Java 21 harness подтвердил segment hit, нормаль контакта, plane query и стабильность повторного subdivision (`Anatomy checks PASS; nodes=73, leaves=64`).
- NOT VERIFIED: JUnit и Gradle build — wrapper по-прежнему не может разрешить `services.gradle.org` (DNS/сеть недоступны в среде).
- NOT VERIFIED: настоящие Minecraft `ModelPart`/cube extraction и pose hierarchy; `AnatomyGeometry` получает уже подготовленные bounds и пока не подключён к Minecraft runtime.
- NOT VERIFIED: swept collision с толщиной клинка, voxel occupancy поверхности, Anatomy/Performance Lab, combat integration, установленный клиент и визуальная проверка.
- BLOCKED: Git commit/push — рабочая копия получена ZIP-архивом без `.git` и remote.

Статус этапа остаётся `IN PROGRESS`; этап 3 не готов к review.

## Итерация 4 — surface mesh вместо подтверждения попадания по AABB

- Добавлен `Triangle3d`: двухстороннее пересечение луча с треугольником (Möller–Trumbore), точка контакта, дистанция и ориентированная против направления луча нормаль.
- `AnatomyGeometry.Part` теперь может хранить triangle surface mesh; AABB используется только как broad-phase. Для mesh-backed частей попадание подтверждается исключительно треугольниками, поэтому пустые области внутри envelope не становятся попаданиями.
- `VanillaModelAnatomy` теперь триангулирует полигоны кубов `ModelPart` и сохраняет реальные преобразованные вершины, а не только enclosing AABB. Вложенные части получают полный путь иерархии для семантической классификации.
- Добавлены unit-тесты для попадания в треугольник, промаха внутри его AABB и запрета подтверждать mesh-hit по одному envelope.

### Проверки итерации 4

- NOT VERIFIED: JUnit/Gradle и Mixin compile — среда не подтвердила доступность Gradle distribution и Minecraft dependencies.
- NOT VERIFIED: корректность accessor field names против runtime remap и запуск Fabric client.
- NOT VERIFIED: актуальность pose в момент snapshot — метод должен вызываться после `setupAnim`/`translateAndRotate` на render thread; полноценный renderer hook и cache ещё не подключены.
- KNOWN LIMITATION: vanilla cube surface описывает только внешнюю оболочку render-модели, не внутреннюю анатомию; triangle mesh не является внутренней voxel occupancy.
- KNOWN LIMITATION: region classifier опирается на имена узлов модели; нестандартные модели могут возвращать `UNKNOWN` и требуют профиля.


## Итерация: детализация от подтверждённого контакта

Добавлен `AnatomyContactVoxelizer`. Он принимает `AnatomyGeometry.Contact`, проверяет, что контакт принадлежит именно переданному snapshot (защита от устаревшей позы/чужой геометрии), строит focus AABB вокруг точной точки контакта и запускает адаптивную поверхностную вокселизацию. Таким образом, broad-phase bounds сами по себе не запускают детализацию: сначала вызывающая сторона обязана получить контакт через narrow-phase `raycast`/`raycastSegment`.

Новый результат `ContactVoxelization` сохраняет контакт, focus area и `VoxelizationResult`. Координаты focus area остаются в системе координат snapshot; преобразование из world/entity space должен выполнить вызывающий код.

Проверки добавлены: подтверждённый контакт запускает refinement; miss не создаёт контакт/результат; контакт из другого snapshot отвергается; некорректный радиус отклоняется.

Статус проверки этой итерации: исходный код и тесты добавлены, но JUnit/Gradle и Minecraft runtime остаются NOT VERIFIED из-за недоступности загрузки Gradle и отсутствия игрового запуска в этой среде.


## Итерация 4 — render-frame snapshot cache

- Добавлен `AnatomySnapshotCache`: один immutable anatomy snapshot на сущность и render frame, с повторным использованием при нескольких collision-запросах в одном кадре.
- Ключи сущностей хранятся через `WeakHashMap`, поэтому кэш не удерживает удалённые сущности только из-за наличия записи.
- `VanillaModelAnatomy.snapshotCached(...)` предоставляет точку входа для получения кэшированного снимка; добавлены явные методы инвалидации одной сущности и очистки при смене мира.
- Используется именно render-frame ID, а не game tick: поза модели может меняться между кадрами из-за интерполяции, даже если игровой tick ещё не изменился.
- Добавлены JUnit-кейсы на повторное использование в кадре, пересоздание в следующем кадре, инвалидацию и некорректные входы.

### Проверки итерации 4

- VERIFIED: `javac 21` компилирует все классы математического пакета, включая `AnatomySnapshotCache`.
- VERIFIED: отдельный Java smoke harness прошёл сценарии reuse внутри кадра, refresh между кадрами и invalidate.
- NOT VERIFIED: JUnit/Gradle и Fabric remap — Gradle distribution недоступен из среды выполнения.
- NOT VERIFIED: вызов `snapshotCached` из реального render/collision pipeline. Точка интеграции подготовлена, но `BladeHits` всё ещё использует swept entity AABB; exact posed mesh пока не влияет на vanilla attack.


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


## Confirmed-contact processing bridge (source update; runtime verification pending)

- Removed the F8 voxel overlay path from the living-entity render tail. The previous overlay was not providing reliable visible output and could trigger expensive voxelization while rendering; F8 no longer starts that work.
- Kept live posed-geometry publication for narrow-phase queries.
- `BladeHits` now retains the actual `AnatomySweepQuery.SweepContact` instead of reducing it to a boolean.
- On an admitted hit against a published anatomy snapshot, `AnatomyHitProcessor` emits a small vanilla critical-particle confirmation at the exact surface point and schedules contact-local adaptive voxel refinement on a daemon worker.
- The latest refinement result is retained per entity for the subsequent cutting stage. This is not a wound, severed limb, or completed dismemberment.
- NOT VERIFIED: Gradle/Fabric compile, particle visibility, worker load, and actual local refinement results in Minecraft. These must be checked in the user's test instance.

## Итерация: исправление захвата модели (30.12.2026)

Исправлены дефекты прежней версии:
- вершины `ModelPart` брались в пикселях без деления на 16 (геометрия в 16 раз больше модели);
- `AgeableListModel` (гуманоиды, четвероногие, курица, лошадь, волк) не захватывался, удар шёл по hitbox;
- Blade Mode выбирал цели по hitbox;
- тонкая конечность могла пройти между шестью лучами клинка;
- `zombified_piglin` получал материал свиньи.

VERIFIED (вне игры): все исходники `src/main` компилируются `javac` против mapped Minecraft 1.21.1 (mixin-аннотации и часть библиотек заменены заглушками); 83 JUnit и 12 Python-тестов проходят, в том числе на настоящих ванильных моделях; цели инъекций сверены с байткодом.
Замеры (серверная JVM, 1 ядро, гуманоид): захват 0.02 мс, 8 шагов sweep 0.13 мс, локальная вокселизация около 12 мс в фоновом потоке, 348 ячеек.

NOT VERIFIED: Gradle build/remap, применение миксинов, поведение в клиенте, скриншоты, Anatomy/Performance Lab.
BLOCKED: commit/push из среды разработки (нет доступа к remote).
KNOWN LIMITATION: внешние слои (шерсть овцы, броня, одежда) не входят в поверхность; модели вне `LivingEntityRenderer` (в т. ч. дракон Края, GeckoLib) идут по hitbox; совместимость с Sodium не проверена; `AnatomyProfiles` не участвуют в контакте, отдельной основы профиля боссов и профилей всех животных нет.

Статус: IN PROGRESS до проверки в клиенте.

## Итерация: попадания по конечностям и запуск из папки с кириллицей (30.12.2026)

Исправлено:
- короткий луч клинка, целиком лежащий внутри габаритов части модели, отбрасывался до проверки треугольников (`Bounds3d.overlapsSegment`);
- сообщалась только первая задетая область; теперь все области одного взмаха (`RIGHT_ARM + TORSO`, пауза до 0,35 с);
- пауза между ударами (13 тиков) скрывала и сообщение о касании; теперь она ограничивает только урон;
- клавиша B отключает проверку скорости (по умолчанию включена), в этом режиме засчитывается и неподвижный клинок;
- `RUN-BLADECRAFT-DIAGNOSTICS.bat`: сборка идёт через `tools/build-windows.ps1` (временный ASCII-диск). Причина сбоя по логам: `ClassNotFoundException` в задаче `test`.

VERIFIED (вне игры): компиляция `main` и `labClient` `javac` 21 против mapped Minecraft 1.21.1 с заглушками; 90 JUnit и 12 Python-тестов; поток `build-windows.ps1` в PowerShell 7 с заглушками `subst` и `gradlew`.
NOT VERIFIED: Gradle build, Windows PowerShell 5.1 с настоящим `subst`, поведение в клиенте.
BLOCKED: commit/push (в архиве только ссылка на git worktree).
Статус: IN PROGRESS.

## Итерация: воксели в координатах части тела (30.12.2026)

Сделано: идентичность и поза части в снимке; разрез по объёму вдоль всего пути клинка; хранение повреждений на мобе и учёт их при следующих ударах; профили по именам частей (паук, курица, черепаха, рога, боссы wither и warden); костная сердцевина конечностей; подсветка по `N`; запись пути и в исполнении Blade Mode.

VERIFIED (вне игры): `javac` 21 против mapped Minecraft 1.21.1; 103 JUnit (из них новые на настоящих ванильных кубах и позах) и 12 Python-тестов. JOML 1.10.5, brigadier и DataFixerUpper взяты с GitHub, authlib, logging, GLFW, Fabric и Mixin заменены заглушками.
Замеры (серверная JVM, 1 ядро), захват и один кадр взмаха через всё тело: гуманоид 0,03 и 0,11 мс (320 вокселей), паук 0,04 и 0,40 мс (1320), железный голем 0,02 и 0,24 мс (670). Захват измерен без миксинов и без ванильного `renderToBuffer`. Память: около 30 байт на воксель, максимум около 1,5 МБ на моба.

NOT VERIFIED: Gradle build/remap, применение миксинов (в том числе новых инъекций в `ModelPart.compile` и `LivingEntityRenderer.render`), поведение и подсветка в клиенте, Anatomy/Performance Lab, память и FPS в игре, Sodium.
BLOCKED: commit/push.
KNOWN LIMITATION: прорезь не видна без `N` и не меняет модель (этап 4); урон не сохраняется при выходе из мира и смене измерения; у гуманоидов слой `hat` копит урон отдельно от `head`; внешние слои других мобов не входят; Blade Mode записывает путь видимого клинка, даже если сервер отклонил удар по дальности.
Статус: IN PROGRESS до проверки в клиенте.
