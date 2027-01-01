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

Цель по решениям пользователя: экранный удар, остановка о стены, скорость до контакта, Blade Mode, захват цели. Физическая система (масса, инерция, суставы, IK) не развивается; прежняя реализация остаётся в истории `master`. Работа в ветке `stage2/screen-stroke`.

| Статус | Результат |
|---|---|
| VERIFIED | Коммит `084ff1d` (стены, скорость, Blade Mode) прошёл `./gradlew clean build test` в GitHub Actions, run 24 |
| VERIFIED | Чистая логика, включая захват цели, проходит 34 JUnit-теста локально |
| NOT VERIFIED | Сборка с эффектом Blade Mode и захватом цели: код с типами Minecraft после `084ff1d` не компилировался |
| NOT VERIFIED | Проверки в клиенте по TEST_PLAN не зафиксированы: нет результатов по сценариям, скриншотов и логов. Пользователь сообщил, что версия `084ff1d` ему нравится |
| NOT VERIFIED | Автопроверка `trail`, `/bctest watch`, замедление на сервере и клиенте, GUI scale и изменение окна, ваниль вне удара |
| KNOWN LIMITATION | Урон обычного удара рассчитывается только в первом лице |
| KNOWN LIMITATION | Blade Mode только в одиночном мире без LAN; замедляется и игрок |
| KNOWN LIMITATION | Стена проверяется по острию, не по всей длине клинка |
| KNOWN LIMITATION | Захват выбирает любого видимого моба в 6 блоках, включая мирных |


## Этап 3 — IN PROGRESS

Работа ведётся по `prompts/03_VOXEL_ANATOMY.md`; актуальный отчёт — [STAGE3_ANATOMY_PROGRESS.md](STAGE3_ANATOMY_PROGRESS.md).

| Статус | Результат |
|---|---|
| VERIFIED | Независимое math-ядро: double-precision vectors, AABB, ray/surface query, нормализованное направление, дистанция, точка, нормаль, анатомическая область и материал |
| VERIFIED | `Transform3d` преобразует bounds по восьми углам; добавлен локальный geometry query |
| VERIFIED | `Plane3d` и `AnatomyGeometry.query(Plane3d)` дают запрос анатомических областей, пересекаемых плоскостью-кандидатом, без изменения геометрии |
| VERIFIED | `raycastSegment` подтверждает ближайший контакт по конечному отрезку только на занятых anatomy bounds; добавлены метрики узлов/листьев octree |
| VERIFIED | `javac 21` и ручной Java smoke harness прошли |
| NOT VERIFIED | JUnit/Gradle: Gradle 8.12.1 не скачивается из-за DNS (`services.gradle.org`) |
| NOT VERIFIED | Извлечение актуальных `ModelPart` cube/pose, анимационные трансформации, voxel occupancy, swept collision с толщиной клинка, интеграция с CombatEngine, Anatomy/Performance Lab и установленный Minecraft-клиент |
| BLOCKED | Git commit/push: передан ZIP без `.git` и настроенного remote |

Текущие профили остаются семантическими стартовыми envelopes и не являются точной геометрией рендер-модели. `Transform3d` — подготовительный math-контракт, не готовый ModelPart adapter. Skin Deep не используется как исходный код: предоставленный архив является modpack manifest, его технические принципы допустимы только как референс для самостоятельной реализации. Этап не готов к review.

### Этап 3 — итерация интеграции vanilla ModelPart

| Статус | Результат |
|---|---|
| IMPLEMENTED, NOT VERIFIED | Добавлен `VanillaModelAnatomy`: рекурсивный обход дерева `ModelPart`, применение актуальной pose каждого узла, чтение вершин кубов через узкие Mixin accessors, преобразование model pixels в entity-local units |
| IMPLEMENTED, NOT VERIFIED | Добавлена классификация semantic region по именам частей модели и material по registry id существа |
| NOT VERIFIED | Компиляция Minecraft/Mixin API и запуск клиента: Gradle wrapper не смог скачать Gradle 8.12.1 из-за DNS `services.gradle.org` |
| KNOWN LIMITATION | Экстрактор пока предоставляет консервативные AABB каждого преобразованного куба; для повёрнутых кубов AABB может захватывать пустое пространство около углов |
| NOT VERIFIED | Экстрактор пока не подключён к `BladeHits`/`CombatEngine`, не отображается в Anatomy Lab и не проверен на runtime-позах ванильных моделей |


## Этап 3 — Voxel Anatomy (рабочая итерация: кубическая поверхностная вокселизация)

| Статус | Результат |
|---|---|
| VERIFIED | Добавлены `VoxelCell`, `VoxelizationResult`, `CubicSurfaceVoxelizer`; каждый voxel — отдельный axis-aligned куб с одинаковой длиной рёбер |
| VERIFIED | Поверхностная вокселизация выполняется по треугольникам актуального snapshot, SAT-тестом triangle/AABB; пустой объём внутри общего bounds не заполняется автоматически |
| VERIFIED | Каждая ячейка сохраняет `AnatomyRegion` и `AnatomyMaterial`; результат разреженный, не создаёт Minecraft Block/Entity |
| VERIFIED | Java 21 `javac` компиляция математического ядра прошла; ручной smoke-test: 15 кубических ячеек, 25 проверенных кандидатов, пустой объём не заполнен |
| NOT VERIFIED | JUnit-тесты нового voxelizer не запускались: Gradle 8.12.1 wrapper не смог разрешить `services.gradle.org` (UnknownHostException) |
| NOT VERIFIED | Minecraft/Fabric runtime, производительность на настоящих моделях и визуализация в Anatomy Lab |
| KNOWN LIMITATION | Это поверхностные кубические voxels, а не заполненная внутренняя анатомическая масса. Полное заполнение объёма и семантика внутренних тканей требуют отдельной модели и не выводятся из внешней render mesh автоматически |
| KNOWN LIMITATION | Размер куба задаётся явно в координатах snapshot; voxelization ограничена `maxCandidates`, чтобы не допустить неконтролируемого расхода памяти |

Новые классы: `anatomy/VoxelCell.java`, `VoxelizationResult.java`, `CubicSurfaceVoxelizer.java`. API: `AnatomyGeometry.voxelizeSurface(voxelSize, maxCandidates)`. Новые тесты: `CubicSurfaceVoxelizerTest`.

Git commit/push: NOT VERIFIED — предоставленный проект получен ZIP-архивом без `.git`; remote недоступен из этой рабочей среды.


### Этап 3 — локальная адаптивная кубическая вокселизация

| Статус | Результат |
|---|---|
| VERIFIED | Добавлен `AdaptiveCubicSurfaceVoxelizer`: грубая кубическая сетка по поверхности, рекурсивное деление только ячеек, пересекающих focus area |
| VERIFIED | Каждая emitted cell остаётся axis-aligned cube; refinement делит все три оси пополам одновременно |
| VERIFIED | Сохранены `AnatomyRegion` и `AnatomyMaterial`; дедупликация ячеек внутри одного региона/материала |
| VERIFIED | Добавлен candidate budget, учитывающий coarse и refinement SAT проверки |
| VERIFIED | Java 21 compilation pure geometry core прошла; adaptive smoke: 21 ячейка, 49 SAT-кандидатов, присутствуют coarse size 1.0 и refined size 0.25, все ячейки кубические |
| NOT VERIFIED | JUnit новых тестов не запускался: Gradle wrapper заблокирован DNS (`services.gradle.org`, UnknownHostException) |
| NOT VERIFIED | Визуализация кубов в Anatomy Lab и проверка Minecraft runtime |
| KNOWN LIMITATION | Фокусная область задаётся в координатах текущего `AnatomyGeometry` snapshot. Клиентский код пока должен передавать её в той же системе координат |
| KNOWN LIMITATION | Адаптивность пока пространственная и основана на focus bounds, а не на факте подтверждённого попадания: вызов метода должен быть сделан только после narrow-phase подтверждения контакта |


### Этап 3 — детализация после подтверждённого контакта

| Статус | Результат |
|---|---|
| IMPLEMENTED, NOT VERIFIED | Добавлен `AnatomyContactVoxelizer`: адаптивная детализация вызывается через явный подтверждённый `AnatomyGeometry.Contact`, а не по одному broad-phase AABB |
| IMPLEMENTED, NOT VERIFIED | Проверяется принадлежность контакта переданному immutable geometry snapshot; чужой/устаревший contact отвергается |
| IMPLEMENTED, NOT VERIFIED | Focus AABB строится вокруг точной точки контакта; результат связывает contact, focus bounds и sparse voxelization |
| IMPLEMENTED, NOT VERIFIED | Добавлены JUnit-тесты hit/refinement, miss, stale snapshot и invalid radius |
| NOT VERIFIED | JUnit/Gradle и Minecraft runtime: Gradle wrapper по-прежнему не может скачать дистрибутив в этой среде |
| KNOWN LIMITATION | Это интеграционный API уровня geometry core. Он ещё не вызывается из `BladeHits`/`CombatEngine`, не отображает кубы и не выполняет разрезание |


## Этап 3 — IN PROGRESS

| Статус | Результат |
|---|---|
| VERIFIED | Математическое ядро анатомии, surface mesh raycast, кубическая surface voxelization и локальная адаптивная детализация проходят `javac 21` и доступные smoke-проверки |
| VERIFIED | `AnatomyContactVoxelizer` запускает локальную детализацию только от подтверждённого контакта и проверяет принадлежность snapshot |
| VERIFIED | `AnatomySnapshotCache` повторно использует posed snapshot в пределах render frame и обновляет его при смене кадра |
| NOT VERIFIED | Полная Gradle/Fabric сборка и JUnit: Gradle wrapper не может разрешить `services.gradle.org` в среде выполнения |
| NOT VERIFIED | Snapshot cache ещё не вызван из `BladeHits`/render pipeline; vanilla боевой контакт пока использует swept entity AABB |
| NOT VERIFIED | Визуализация анатомических вокселей в игре и тест в Minecraft 1.21.1 |
| BLOCKED | Git commit/push: исходный ZIP не содержит `.git` и remote |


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


## Stage 3 — render-pose publication bridge

- Added `AnatomyRenderCapture`, a render-thread orchestration entry point that caches a posed mesh and publishes it to `AnatomyTargetRegistry`.
- Added `VanillaModelAnatomy.snapshot(root, entityTypeId, modelToWorld)` to compose the active entity-render pose with the ModelPart hierarchy without mutating the caller's PoseStack.
- The capture API requires the real renderer matrix at the model render call; it intentionally does not approximate entity yaw, renderer scale, or model translation.
- **Not yet complete:** no LivingEntityRenderer mixin currently calls this API. Until that hook is added, ordinary gameplay still falls back to the existing AABB path for entities without published snapshots.


## Stage 3 — shared render-frame identity

- Added `AnatomyFrameClock`; the existing `GameRendererMixin` advances it from the `renderLevel` depth-clear redirect.
- `BladeHits` now looks up anatomy snapshots by the current rendered-frame ID rather than `level.getGameTime()`. This fixes the prior frame-ID/tick-ID mismatch that would have caused valid renderer snapshots to be treated as stale.
- `BladeHits.ANATOMY` now references the same registry owned by the shared `AnatomyRenderCapture`.
- **Still not complete:** no living-entity model hook calls `captureAndPublish`; this change only makes the frame/registry plumbing consistent once a real model hook is added.


## Stage 3 — living entity renderer capture hook (source integration)

- Added `LivingEntityRendererAccessor` to read the renderer's active `EntityModel`.
- Added `LivingEntityRendererMixin`, injecting immediately before `EntityModel.renderToBuffer` so `setupAnim` has already updated the model hierarchy and the live renderer `PoseStack` is still active.
- The hook publishes world-space posed geometry through the shared `AnatomyRenderCapture` into the same `AnatomyTargetRegistry` queried by `BladeHits`.
- Registered both mixins in `bladecraft.mixins.json`.
- **Verification limitation:** exact 1.21.1 intermediary/mapping descriptors and the `EntityModel.root()` API have not been confirmed by a Gradle compile or runtime launch in this environment. If the injection target descriptor differs, Mixin's required injection will fail at startup. Runtime validation is mandatory before calling this playable.


## Stage 3 — renderer hook review corrections

- Corrected the `EntityModel.renderToBuffer` invocation descriptor to the five-argument 1.21.1 shape (PoseStack, VertexConsumer, packedLight, packedOverlay, color).
- Corrected coordinate space: the living-entity renderer PoseStack is camera-relative, while `BladeHits` sweeps in absolute world coordinates. Capture now adds the active camera world position to extracted vertices.
- Removed the extra 1/16 scale from extraction. Vanilla `ModelPart.Cube` vertex positions are already converted from model pixels to model units; applying another scale would collapse the geometry.
- **Still requires Gradle compile/runtime confirmation** against the exact Loom 1.9.2 + official 1.21.1 mappings in this project.


## 1.21.1 mapping review — model root compatibility

- Confirmed from 1.21.1 mappings that `LivingEntityRenderer<T, M>` exposes `render(T, float, float, PoseStack, MultiBufferSource, int)` and the model invocation is `renderToBuffer(PoseStack, VertexConsumer, int, int, int)`.
- Confirmed `ModelPart` exposes `cubes`, `children`, and `translateAndRotate`; cube polygon field is `polygons`, polygon field is `vertices`, and vertex field is `pos`.
- Found and fixed a compile-time API assumption: base `EntityModel` does not expose `root()` in 1.21.1. The capture now branches for `HierarchicalModel.root()` and `ListModel.parts()`. Unknown model families are deliberately not published, preserving fallback rather than publishing partial geometry.
- This is mapping/source review, not a substitute for Gradle compile or runtime verification.

### Stage 3 — in-game anatomy voxel debug overlay (new implementation; runtime pending)

- Added `AnatomyDebugRenderer`, an opt-in wireframe overlay that voxelizes the actual captured posed triangle surface at 0.125 world-unit cube size and draws each occupied cube with `RenderType.lines` in the living-entity render pass.
- Added `F8` toggle in `KeyboardHandlerMixin`; it displays an action-bar ON/OFF message. Existing R/V/G controls are unchanged.
- Colors are assigned by `AnatomyRegion` (head red, torso green, arms blue/cyan, legs purple/teal, unknown white). This exposes current path-based region classification rather than claiming anatomical correctness for every model.
- Voxelization is limited to 250,000 SAT candidates and drawing to at most 12,000 sampled cells. Rebuild occurs every other rendered frame while debug mode is enabled; the displayed overlay can trail animation by one frame. It is not active unless F8 is enabled.
- **NOT VERIFIED:** this new renderer has not been compiled against the user's Windows Gradle cache or launched in Minecraft in this environment (Gradle distribution download is blocked here by DNS). Need run `RUN-BLADECRAFT-DIAGNOSTICS.bat`, then press F8 in the isolated client near a zombie/skeleton/creeper. Check logs for Mixin/render errors and visually compare cube outlines to the model.
- **KNOWN LIMITATION:** only `HierarchicalModel` and `ListModel` renderers are currently captured. Unsupported model families are intentionally skipped. Region names may resolve to UNKNOWN for models whose child names are not semantic.
- Frame identity hardening for the debug/capture path: `AnatomyFrameClock.beginFrame()` now runs from an explicit `@Inject` at `GameRenderer.renderLevel` HEAD, separately from the existing depth-clear redirect. This avoids coupling snapshot freshness to the `RenderSystem.clear` invocation mapping.

### Этап 3 — 30.12.2026

Захват поверхности переписан (см. [отчёт](STAGE3_ANATOMY_PROGRESS.md)). Компиляция `javac` и тесты вне игры — VERIFIED; Gradle и клиент — NOT VERIFIED.

### Этап 3 — воксели в координатах части тела (30.12.2026)

| Статус | Результат |
|---|---|
| VERIFIED | Вне игры: компиляция `javac` 21, 103 JUnit и 12 Python-тестов ([отчёт](STAGE3_ANATOMY_PROGRESS.md)) |
| NOT VERIFIED | Gradle build, миксины, клиент, Anatomy/Performance Lab, FPS и память в игре |
| BLOCKED | Commit/push: в архиве только ссылка на git worktree |

Статус этапа: IN PROGRESS.

## Этап 4 — IN PROGRESS

Движок рассечения реализован и проверен модульными тестами; сборка с Minecraft и игровые проверки не выполнены. Отчёт: [STAGE4_CUTTING_ENGINE_PROGRESS.md](STAGE4_CUTTING_ENGINE_PROGRESS.md).

## Этап 4.1 — IN PROGRESS

Столкновения клинка, тестовый режим, отбрасывание, эффекты и прицеливание. Сборка с Minecraft и игровые проверки не выполнены. Отчёт: [STAGE4_1_PROGRESS.md](STAGE4_1_PROGRESS.md).

## Этап 4.2 — IN PROGRESS

Согласование траектории, столкновений и удаления вокселей; профили мечей. Gradle-сборка и игровые проверки не выполнены. Отчёт: [STAGE4_2_PROGRESS.md](STAGE4_2_PROGRESS.md).
