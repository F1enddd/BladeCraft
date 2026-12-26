# Совместимость и исследование

Дата проверки 26 декабря 2026 года. Единственная проверенная игровая комбинация — Minecraft Java 1.21.1, Fabric Loader 0.16.10, Java 21. Выбор консервативной базы позволяет начать с широко используемой ветки 1.21.1. Это не заявление о поддержке более новых версий.

## Загрузчики

| Вариант | Minecraft / Java | Сборка | Решение |
|---|---|---|---|
| Fabric | 1.21.1 / 21 | Loom 1.9.2, Gradle 8.12.1 | VERIFIED. Клиентская точка входа и отдельный production-запуск проверены |
| NeoForge | 1.21.1 / 21 | ModDevGradle или NeoGradle, ветка 21.1 | NOT VERIFIED. Подходит для отдельного адаптера, требует другой среды и запуска |
| Forge | 1.21.1 / 21 | ForgeGradle, ветка 52.x | NOT VERIFIED. Отдельная цепочка сборки и API увеличивают стоимость сопровождения |

Fabric выбран из-за небольшой базовой конфигурации и прямой клиентской точки входа. Документация для сравнения — [Fabric](https://docs.fabricmc.net/1.21.1/develop/getting-started/creating-a-project), [NeoForge](https://docs.neoforged.net/docs/1.21.1/gettingstarted/), [Forge](https://docs.minecraftforge.net/en/1.21.x/gettingstarted/), [Gradle и Java](https://docs.gradle.org/8.12.1/userguide/compatibility.html).

## Зафиксированная комбинация

| Компонент | Версия или координаты | Область | Лицензия / условия |
|---|---|---|---|
| Minecraft | 1.21.1 | Runtime и development | [Minecraft EULA](https://www.minecraft.net/eula) |
| Fabric Loader | net.fabricmc:fabric-loader:0.16.10 | Runtime и development | [Apache-2.0](https://github.com/FabricMC/fabric-loader/blob/master/LICENSE) |
| MixinExtras | 0.4.1, поставляется с Loader | Runtime через Loader | [MIT](https://github.com/LlamaLad7/MixinExtras/blob/master/LICENSE) |
| Loom | fabric-loom 1.9.2 | Development | [MIT](https://github.com/FabricMC/fabric-loom/blob/dev/1.20/LICENSE) |
| Gradle | wrapper 8.12.1 | Development | [Apache-2.0](https://github.com/gradle/gradle/blob/master/LICENSE) |
| JDK | Temurin 21.0.9 | Development и runtime | [OpenJDK GPLv2 с Classpath Exception](https://adoptium.net/about/) |
| JUnit | org.junit:junit-bom:5.11.4 | Development, тесты | [EPL-2.0](https://github.com/junit-team/junit5/blob/main/LICENSE.md) |
| Mojang mappings | official 1.21.1 | Development | Условия Microsoft в выводе Loom. Полные mappings не распространяются |
| Python | 3.10+ | Development, подготовка экземпляра | [PSF](https://docs.python.org/3/license.html) |

Fabric API не требуется текущему моду. В production установлен только BladeCraft и компоненты самого Loader. Проверена комбинация целиком, включая установленный JAR и datapack. Версии инструментов закреплены в Gradle-файлах. Клиентская проверка выполнена на Windows x64.

## Кандидаты для будущих этапов

Версии ниже служат ориентирами исследования. Ни один кандидат из таблицы не добавлен в runtime. Совместное использование этих модов не проверено.

| Кандидат | Проверенные сведения | Вывод |
|---|---|---|
| [Limb by Limb](https://github.com/sh4de0/limb-by-limb) | Исходники LGPL-3.0, изучены `LimbRagdoll` и клиентские классы; [0.4.2 для 1.21.1 Fabric](https://www.curseforge.com/minecraft/mc-mods/limb-by-limb/files/10573799) | Полезен для сравнения представлений частей и физики. Код не заимствован |
| [Realistic Dismemberment](https://www.curseforge.com/minecraft/mc-mods/realistic-dismemberment) | [MIT по странице проекта](https://www.curseforge.com/minecraft/mc-mods/realistic-dismemberment/license), выпуск 1.0.0 для 26.2 Fabric. Исходный репозиторий не найден. В публичном JAR изучены сигнатуры `Slicer`, `ModelWalk`, `PieceBody` | Разделяет обход модели, сетевые события и физические части. Для 1.21.1 совместимость не подтверждена |
| [Ragdollified Amputation](https://www.curseforge.com/minecraft/mc-mods/ragdollified-amputation) | 0.1.1 beta для 26.2, требует Ragdollified. Исходники доступны по запросу, [ограничительная лицензия](https://www.curseforge.com/minecraft/mc-mods/ragdollified-amputation/license) | Только описание API. Код не получен и не использован |
| [Ragdollified](https://github.com/Raiiiden/Ragdollified) | Просмотрены публичные `RagdollBodyFactory` и соседние классы. Собственная ограничительная лицензия разрешает просмотр | Не копировать и не форкать без отдельного разрешения |
| [Ragdolls](https://modrinth.com/mod/ragdolls) | ARR, источник не указан. В публичном JAR 1.2.2 для 1.21.10–1.21.11 Fabric изучены сигнатуры реестра моделей, суставов и основы ragdoll | API ориентирован на регистрацию моделей. Для 1.21.1 не подтверждён, код не включён |
| [Physics Mod](https://github.com/haubna/PhysicsMod) | [Проект](https://modrinth.com/mod/physicsmod) распространяется как ARR. Публичный репозиторий содержит `VanillaRagdollHook` и материалы интеграции, исходники ядра не найдены | Не закладывать обязательную зависимость от закрытого ядра |
| [GeckoLib](https://github.com/bernie-g/geckolib) | MIT, 4.9.6 опубликована для 1.21.1. Изучен `AnimationController`. Поддерживает ключевые кадры и контроллеры | Возможен для моделей сущностей. Процедурную кинематику потребуется проектировать отдельно |
| [Player Animator](https://github.com/KosmX/minecraftPlayerAnimator) / [Player Animation Library](https://github.com/KosmX/fabricPlayerAnimation) | MIT, для Fabric 1.21.1 опубликована 2.0.4. Изучен mixin модели игрока | Возможная интеграция с моделью игрока. Проверить конфликтующие изменения рендера до подключения |
| [Caliko](https://github.com/FedUni/caliko) | MIT, Java FABRIK, изучен `FabrikChain3D` | Кандидат для прототипа IK. Собственное решение для коротких цепей также стоит измерить |
| [Minie](https://github.com/stephengold/Minie) | Java-обвязка Bullet для jMonkeyEngine, BSD-3-Clause для Java-кода, отдельные условия для native-компонентов | Возможна интеграция через адаптер. Размер native-библиотек и загрузку на платформах нужно измерить |
| [JOML](https://github.com/JOML-CI/JOML) | MIT, присутствует в библиотеках Minecraft | Базовая математика без дополнительной runtime-копии |

Для воксельной геометрии сравниваются разреженный octree, плоские массивы локальных ячеек и BVH. [Пример SVO](https://github.com/AdamYuan/SparseVoxelOctree) ориентирован на GPU и не является готовой Java-библиотекой для Minecraft. Выбор структуры откладывается до измерений памяти, обхода и обновления изменённой области.

## Тестирование и итерации

[Fabric testing](https://github.com/FabricMC/fabric-docs/blob/main/versions/1.21.1/develop/automatic-testing.md) описывает Fabric Loader JUnit и GameTest. Сейчас обычный JUnit проверяет независимые метаданные, Python проверяет генерацию карты, Gradle проверяет содержимое production JAR. Для тестов игрового API потребуется Loader JUnit или GameTest и отдельная проверка в клиенте.

Loom `runClient` используется для разработки. Java HotSwap в отладчике подходит для изменений тел методов. Изменения структуры классов, mixin и ресурсов могут требовать перезапуска клиента. Специальный hot reload пока не подключён.

## Несколько версий

Предпочтительный путь — общая независимая логика и небольшие адаптеры Minecraft API. Для каждой новой версии нужны отдельные закреплённые версии mappings и загрузчика, сборка и запуск установленного JAR. Пока поддерживается только 1.21.1.

Анализ публичных исходников и сигнатур не означает разрешения копировать код. Чужой код в проект не включён. Для будущего заимствования проверяются лицензия конкретного файла, условия зависимостей и требования к распространению.
