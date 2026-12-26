# Передача работы: интеграция меча, рук и анимаций

## Текущая граница задачи

Работа относится только к этапу 2 `Combat System & Blade Mode`. Этап 3 не начинать. Пользователь остановил текущую реализацию и попросил подготовить передачу оставшихся задач. Следующий исполнитель должен сначала прочитать этот документ, затем продолжить с диагностики и исправлений, не считать этап завершённым.

## Текущее состояние репозитория

- Ветка `master`, HEAD на момент передачи: `4251f65` (`Implement stage two combat and blade mode`); `origin/master` указывал на тот же коммит.
- Рабочее дерево уже содержало незакоммиченные правки до остановки:
  - изменены `src/main/java/dev/bladecraft/combat/CombatInput.java`, `src/main/java/dev/bladecraft/mixin/PlayerModelMixin.java`, `src/main/java/dev/bladecraft/mixin/ServerLevelMixin.java`;
  - новые `WeaponController.java`, `WorldTimeScale.java`, `WeaponControllerTest.java`, `WorldTimeScaleTest.java`.
- В текущем ходе исходники не редактировались. Сохраняй эти изменения и проверяй `git status` перед любым редактированием или staging. Не включай их в чужой коммит и не откатывай.
- Статус `docs/PROJECT_STATUS.md` устарел относительно дерева: он указывает 15 JUnit-тестов и старый SHA-256 JAR. Предыдущий рабочий контекст сообщал о 20 JUnit и 10 Python-тестах после добавления контроллера и time scale, но в этом ходе результат заново не подтверждался. Запусти сборку и зафиксируй фактические значения.
- `./gradlew genSources` был запущен для изучения Minecraft 1.21.1, но завершился ошибкой блокировки mapped Minecraft JAR: его держал Java PID `37816` (процесс и назначение не установлены). Не завершай этот процесс наугад. Сначала установи его командную строку/владельца или исследуй классы read-only через `javap -c -p`; повтори `genSources`, когда файл свободен.
- Каталог сборки и установленный экземпляр: `%LOCALAPPDATA%\BladeCraft\test-instance`, Minecraft 1.21.1, Fabric Loader 0.16.10. Для установки используй `python tools/test_instance.py install`; скрипт работает только с отмеченным test instance и останавливается на неожиданных файлах в его `mods`.
- Инвентаризация Computer Use в этом ходе увидела окно Minecraft Launcher, но не игровое окно. Перед запуском нового клиента сначала безопасно проверь, нет ли активного клиента или процесса, использующего тестовый JAR.

## Материалы, которые следующий исполнитель обязан изучить

1. `AGENTS.md` и `README.md`.
2. `BLADECRAFT_ROADMAP.md`, `prompts/02_COMBAT_BLADE_MODE.md`.
3. `docs/PROJECT_STATUS.md`, `docs/ARCHITECTURE.md`, `docs/TEST_PLAN.md`, `docs/TEST_LAB.md`.
4. `src/main/java/dev/bladecraft/combat/` и `src/main/java/dev/bladecraft/mixin/` целиком, тесты в `src/test/java/dev/bladecraft/combat/`, конфигурацию `src/main/resources/bladecraft.mixins.json`.
5. Незакоммиченный diff и последние коммиты. Не начинать с переписывания физики: `SwordDynamics`, collision, `CombatEngine` и `BladeMode` уже имеют рабочие детерминированные части.

## Принятые наблюдения и диагностические гипотезы

Пользователь подтвердил, что ручное управление при удержании ЛКМ работает нормально. Резкий поворот камеры наблюдался только во время автоматизации Computer Use. Поэтому не менять ручную механику камеры и не считать этот результат её дефектом. Отдельно выяснить, как Computer Use передаёт удержание кнопки и координаты курсора при захваченном GLFW-курсоре Minecraft: фокус окна, режим relative/disabled cursor, задержка между нажатием и первым движением, длительность удержания и отпускание. Если инструмент не может достоверно эмулировать относительное движение, отметить это ограничение и не выдавать неудачный drag за игровой регресс.

Пользователь приложил игровые снимки:

- `C:\Users\dsus2\AppData\Local\BladeCraft\test-instance\screenshots\2026-12-27_00.24.54.png`
- `C:\Users\dsus2\AppData\Local\BladeCraft\test-instance\screenshots\2026-12-27_00.25.00.png`

На обоих виден HUD BladeCraft и меч в переднем плане; видимых рук, удерживающих рукоять, не различить. В первом кадре меч расположен слева от центра. Эти снимки подтверждают визуальную проблему, но сами по себе не доказывают, в каком именно режиме перспективы они сняты, и не являются доказательством отказа ручного ввода.

Предварительная карта потока:

```text
MouseHandler.onMove
  → MouseHandlerMixin копит x - xpos / y - ypos только при dynamics.isControlled()
  → CombatInput END_CLIENT_TICK читает keyAttack и SwordItem
  → WeaponController переводит ввод в целевую позицию/угол
  → SwordDynamics делает fixed-step интеграцию в предполагаемом player-local frame
  → CombatInput использует положение для world-space столкновений
  → ItemInHandRendererMixin вносит позицию/вращение в PoseStack первого лица
  → PlayerModelMixin отдельно меняет части модели игрока
```

Подтверждённое архитектурное расхождение, которое нужно устранить после сверки с исходниками Minecraft: `ItemInHandRendererMixin` сейчас применяет `SwordDynamics.position()` напрямую в `PoseStack` всего `renderHandsWithItems` как `translate(state.position().x() - .35, ... )`. Модельная позиция оружия таким образом попадает в стек, используемый камерой/первым лицом, без явной цепочки `Player Local → Camera/Hand Model → Weapon Local`. Параллельно `PlayerModelMixin` решает отдельную руку относительно жёстко заданных плеч и цели. Это объясняет риск разрыва между мечом и позой рук; не исправляй его случайным экранным X/Y/Z-смещением.

Проверить по decompile/bytecode Minecraft 1.21.1 конкретные точки: `ItemInHandRenderer.renderHandsWithItems`, `renderArmWithItem`, `renderPlayerArm`, `HumanoidModel.translateToHand`, `PlayerModel.setupAnim`, `MouseHandler.onMove/onPress/turnPlayer`, `Minecraft.startAttack/continueAttack`. Текущие mixins: `ItemInHandRendererMixin`, `PlayerModelMixin`, `MouseHandlerMixin`, `MinecraftMixin`; точки внедрения надо сверить с настоящим 1.21.1, не предполагать поведение по именам методов.

Система рук сейчас добавляет upper/forearm `ModelPart`-детей к рукам и рукавам в `PlayerModelMixin`. Она использует `ArmKinematics`, но связь кисти с реальной точкой привязки held item не оформлена отдельной моделью позы. Проверь оси и handedness по Minecraft model/player conventions: `CombatInput.worldPoint()` и `bladeAxisInWorld()` используют yaw-преобразование; исходная стойка `SwordDynamics` имеет X `+0.35`, а правое плечо в `PlayerModelMixin` задано X `+0.25`. Не меняй знаки до проверки координат модели и фактического вида в обеих перспективах.

Приоритет ванильной анимации тоже пока не решён полностью. `MinecraftMixin` гасит часть обычного цикла атаки при активном контроле, а `PlayerModelMixin` устанавливает модельную позу в `setupAnim` TAIL. Нужно по исходникам определить, какие ещё `swing/equip/mining` преобразования накладываются после этого. Подавлять только конфликтующие анимации и только пока Blade Control активен; после отпускания ЛКМ вернуть обычное поведение.

## Предлагаемая структура исправления

Сохраняй границы Input → Movement → Hand Pose → Weapon Transform → Animation Controller → Rendering. Физика не должна знать о `PoseStack`, а рендер не должен менять `SwordDynamics`.

| Файл | Работа следующего исполнителя |
|---|---|
| `combat/CombatInput.java` | Оставить оркестратором Minecraft-ввода, модели, контактов и Blade Mode. Чётко обрабатывать отпускание, отсутствие меча/игрока и потерю фокуса. Не менять ручное управление камерой без воспроизводимого ручного дефекта. |
| `combat/WeaponController.java` | Сохранить pure input-to-target адаптер. Проверить состояние press/hold/release и то, что запись тестовой последовательности даёт детерминированный результат. Не смешивать рендер сюда. |
| `combat/AttackInputState.java` (новый, если нужна модель событий) | Чистая модель кнопки ЛКМ, наличия меча, фокуса окна и переходов press/hold/release/focus-lost. Подходит для автотестов без физического удержания мыши. Не вводить второй input путь в production. |
| `mixin/MouseHandlerMixin.java` | Только если диагностика докажет необходимость: подключить события кнопки/потери фокуса и движение. Сохранять ручную передачу мыши. Любой захват движения и отмену поворота камеры привязывать к фактическому active state, с тестами быстрого click-release и focus loss. |
| `combat/PlayerSpace.java` (новый) | Pure преобразования между player-local/world и, при необходимости, camera frame; явно документировать handedness, yaw convention и единицы. В `CombatInput` использовать общую реализацию вместо повторяющихся матриц. |
| `combat/WeaponTransform.java` (новый) | Чистое описание grip pivot и weapon-local трансформации, построенное из движения меча и pose frame. Не добавлять произвольные view offsets; переводить одну и ту же позу в first-person и world/model rendering. |
| `combat/HandPose.java` (новый) | Поза плеча/локтя/кисти, рассчитанная от shoulder anchors до реальных точек хвата `WeaponTransform`. 1H: одна активная рука и естественная свободная рука. 2H: обе кисти на назначенных точках рукояти. Вынести pure вычисления из mixin. |
| `combat/ArmKinematics.java` | Оставить solver или минимально исправить, если тесты показывают проблему reach/side. Проверить длины звеньев, недостижимую цель и стабильный выбор стороны локтя. |
| `combat/BladeAnimationController.java` (новый) | Приоритет активной позы над только теми vanilla swing/mining/equip-переходами, которые конфликтуют. Состояние ограничить окном активного Blade Control и гарантированно восстанавливать vanilla после release/focus loss. |
| `mixin/ItemInHandRendererMixin.java` | После проверки source убрать прямое перемещение всего первого-person `PoseStack` сырыми `dynamics.position`. Интегрировать оружие у настоящей hand anchor в точке `renderArmWithItem`/`renderPlayerArm` либо подходящей проверенной точке. Руки и предмет должны получить согласованную позу, не скрываться вне кадра. |
| `mixin/PlayerModelMixin.java` | Применять ту же `HandPose` к third-person `PlayerModel`; восстановить vanilla rotations/body pose после release; не оставлять `body.yRot` из предыдущего кадра. Удалить лишний параметр `ignored` в `bladecraft$applyArm`, если он действительно не используется. Проверить rig/UV на slim и wide моделях и не добавлять детей повторно. |
| `mixin/MinecraftMixin.java` | Согласовать подавление обычной атаки с `BladeAnimationController`; после release стандартные атаки и анимации должны полностью восстановиться. |
| `resources/bladecraft.mixins.json` | Зарегистрировать только реально нужные новые mixins. Проверить required injection на реальном клиенте. |
| `src/test/java/dev/bladecraft/combat/*Test.java` | Добавить чистые тесты input/focus/release; yaw и round-trip преобразований; weapon grip point; IK one/two-hand; animation priority/recovery. Добавить regression tests для detached/left weapon and vanilla-state restore. Уже существующие deterministic traces сохранить. |
| `src/test/resources/trajectories/` | Добавить небольшой фиксированный trace fixture с направлениями, амплитудами/скоростями, press/hold/release. Прогон должен не требовать desktop input и сравнивать точное или tolerance-based состояние контроллера. |
| `docs/ARCHITECTURE.md` | Обновить карту данных/coordinate frames и точки Minecraft rendering, только после проверки реального кода. |
| `docs/TEST_PLAN.md` | Описать независимые ручной, Computer Use и программный сценарии, включая оба хвата, два вида, вращение игрока и восстановление vanilla animation. |
| `docs/PROJECT_STATUS.md` | Записать фактическое состояние, точные результаты сборки/игры, limitation Computer Use, SHA-256 собранного и установленного JAR и ссылки на новые доказательства. Оставить Stage 2 `IN PROGRESS`, пока критерии не пройдены. |

Если конкретную часть нельзя надежно внедрить без проверки render source, сначала сделать маленький эксперимент в test instance и сохранить результат. Не создавать альтернативную Test Lab: использовать `/function bladecraft_lab:scenario/combat`, `/function bladecraft_lab:reset/combat`, `/function bladecraft_lab:warp/combat` и стандартный `/give` для выбора меча/зачарования.

## Тесты и доказательства, которые ещё нужны

### Автоматические тесты без ручного удержания ЛКМ

- `Input`: press → hold → release; короткий press/release между ticks; меч не в main hand; focus lost во время удержания; повторный focus gain не оставляет control stuck.
- `Movement`: продолжить существующие deterministic tests, проверить оба хвата и что отпущенный меч плавно возвращается.
- `PlayerSpace/WeaponTransform`: yaw `0/90/180/-90`, перенос игрока, round-trip world↔local, положение grip относительно shoulder anchor и ориентацию при повороте камеры/персонажа.
- `HandPose/IK`: обе длины звеньев, достижимость цели, 1H свободная рука и 2H обе руки на рукояти; переход хватов без NaN/teleport.
- `AnimationController`: при active control подавляются только перечисленные конфликтующие пути; после release/focus loss vanilla анимации возвращаются.
- Regression: меч не оказывается смещён влево из-за перепутанной handedness; руки не исчезают; weapon pivot и кисти совпадают в обеих перспективах.
- `./tools/build-windows.ps1 clean build test --console=plain`; записать фактическое число JUnit/Python и hash JAR.

### Реальный Minecraft

1. Собрать JAR, проверить его metadata и SHA-256, установить в выделенный test instance, открыть существующий мир `BladeCraft Lab` и `/function bladecraft_lab:scenario/combat`.
2. Отдельно выполнить ручной тест A из задания: удержать ЛКМ, провести в направлениях, отпустить. Результат камеры и оружия записать отдельно.
3. Через Computer Use проверить фокус окна и относительное движение в захваченном Minecraft курсоре. Сначала наблюдать в Test Lab без активной атаки; затем выполнять короткую задержку после press перед движением, непрерывный hold и явный release; отдельно проверить большой/малый ход и разные направления. Записывать, что именно передал инструмент, и не приписывать camera jerk ручному управлению.
4. Проверить first-person и third-person, 1H/2H (`G`), вращение/перемещение игрока, release, обычную ванильную анимацию после release, отсутствие mining/swing конфликтов во время control.
5. Сохранить новые ключевые снимки first-person и third-person в `docs/evidence/` (не подменять их прежними кадрами). Записать лог запуска и точный SHA-256 установленного JAR.
6. После проверки закрыть только тестовый клиент штатно. Не менять другие Minecraft instances, пользовательские сохранения, настройки или чужие моды.

Если Computer Use снова приводит к движению камеры, остановить автоматическую серию, заново снять состояние окна и выполнить повтор после проверки focus/cursor/press interval. Не менять поведение ручного ввода только ради прохождения CUA. Если UI API не даёт относительное движение при grabbed cursor, отметить CUA как `BLOCKED` и оставить automated pure trace + ручной игровой тест раздельными доказательствами.

## Git и завершение

Перед началом сверить `git status`; сохранить все ранее опубликованные коммиты и незакоммиченные исходники. На каждое законченное логическое исправление: подходящие тесты → узкий коммит → push без force → `git ls-remote` и проверка конкретного SHA. Не публиковать Release. Финальный статус этапа ставить `READY FOR REVIEW` только после фактической проверки всех критериев из задания и раздельной фиксации ручных/CUA результатов. Следующий этап запрещён до явного принятия пользователем.
