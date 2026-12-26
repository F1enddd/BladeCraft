# BladeCraft

Клиентский мод Minecraft Java. На этапе 1 доступны минимальный мод, воспроизводимая сборка и разметка Test Lab. Игровая механика следующих этапов отсутствует.

## Сборка

Нужны JDK 21 и Python 3.10+. На Windows используйте

```powershell
./tools/build-windows.ps1 clean build test
```

Скрипт временно назначает ASCII-диск для Gradle, если путь содержит кириллицу. Это обходит наблюдавшуюся ошибку загрузки тестовых классов Gradle на Windows. На остальных платформах используйте `./gradlew clean build test`. JAR находится в `build/libs/`.

```powershell
./tools/build-windows.ps1 runClient
```

## Отдельный игровой экземпляр

На Windows скрипт использует каталог `%LOCALAPPDATA%/BladeCraft/test-instance`. Он скачивает публичные файлы Minecraft и Fabric, использует проверенные файлы из стандартного кеша только для чтения и запускает клиент в офлайн-режиме для одиночной игры. Учётные данные не используются.

```powershell
python tools/test_instance.py prepare
python tools/test_instance.py install
python tools/test_instance.py launch
```

Перед `install` соберите JAR. Команда заменяет содержимое только `mods` отмеченного экземпляра. При первом запуске создайте отдельный мир с разрешёнными командами. Закройте мир и клиент, затем установите карту в этот мир.

```powershell
python tools/test_instance.py lab --world "BladeCraft Lab"
python tools/test_instance.py launch
```

В мире выполните `/function bladecraft_lab:build`. Команда размечает семь площадок в районе X от 0 до 216, Z от 0 до 24, Y 100 и переносит игрока на первую. Используйте её только в выделенном тестовом мире. Повторный запуск перестраивает площадки.

## Документы

- [Roadmap](BLADECRAFT_ROADMAP.md) задаёт долгосрочные границы.
- [Совместимость и исследование](docs/COMPATIBILITY.md)
- [Архитектура](docs/ARCHITECTURE.md)
- [План проверки](docs/TEST_PLAN.md)
- [Статус этапа](docs/PROJECT_STATUS.md)
- [Порядок работы с заданиями](prompts/)

Следующий этап требует явного принятия текущего этапа пользователем.
