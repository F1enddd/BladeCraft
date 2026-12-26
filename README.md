# BladeCraft

Клиентский мод Minecraft Java. Этап 1 подготовил основу мода, Test Lab и изолированную исследовательскую среду. Этап 2 добавляет прямое управление виртуальным мечом, инерционную модель, хваты, столкновения, процедурные позы, обычные серверные атаки и Blade Mode.

## Этап 2 — текущие клавиши

- Удерживайте ЛКМ с мечом в основной руке и двигайте мышью. Камера при этом фиксируется, а меч двигается относительно персонажа.
- Отпустите ЛКМ, чтобы меч инерционно вернулся в стойку.
- Нажмите `G`, чтобы переключить одноручный и двуручный хват.
- Нажмите `V`, удерживайте ЛКМ и проведите траекторию. Нажмите `V` ещё раз для быстрого воспроизведения. Планирование ограничено восемью записанными сегментами.
- Для тестового оружия используйте обычную команду `/give`, выбрав меч и стандартное зачарование.

Blade Mode замедляет серверное время в одиночной игре. Цветовая траектория оценивает потенциальную тяжесть; сервер применяет обычные правила Minecraft для фактического урона.

## Сборка

Нужны JDK 21 и Python 3.10+. На Windows

~~~powershell
./tools/build-windows.ps1 clean build test
~~~

Скрипт временно назначает ASCII-диск для Gradle, если путь содержит кириллицу. На остальных платформах используйте `./gradlew clean build test`. JAR находится в `build/libs/`.

Для разработки доступен `./tools/build-windows.ps1 runClient`.

## Production

Выделенный экземпляр находится в `%LOCALAPPDATA%/BladeCraft/test-instance`. Скрипт получает публичные файлы Minecraft и Fabric и запускает одиночный клиент в офлайн-режиме. Учётные данные не используются.

~~~powershell
python tools/test_instance.py prepare
python tools/test_instance.py install
python tools/test_instance.py launch
~~~

Сначала создайте отдельный мир с разрешёнными командами. Закройте клиент и установите datapack в этот мир.

~~~powershell
python tools/test_instance.py lab --world "BladeCraft Lab"
python tools/test_instance.py launch
~~~

В мире выполните `/function bladecraft_lab:build`, затем `/function bladecraft_lab:help`. Команды и последствия сброса описаны в [Test Lab](docs/TEST_LAB.md).

## Research

Исследовательский экземпляр находится в `%LOCALAPPDATA%/BladeCraft/research-instance`. Он использует отдельные миры, настройки, моды и Fabric Loader 0.19.3. Production остаётся на Loader 0.16.10.

~~~powershell
python tools/test_instance.py prepare --environment research
python tools/test_instance.py research-mods --environment research
python tools/test_instance.py launch --environment research
~~~

Перед установкой соберите JAR и закройте соответствующий клиент. Скрипт проверяет SHA-512 модов и оставляет неизвестные файлы в `mods` нетронутыми, останавливая установку при их обнаружении. Версии закреплены в [манифесте](test-lab/research-mods.json). Результаты и ограничения описаны в [каталоге](docs/MOD_RESEARCH.md).

## Документы

- [Roadmap](BLADECRAFT_ROADMAP.md)
- [Архитектура](docs/ARCHITECTURE.md)
- [Совместимость](docs/COMPATIBILITY.md)
- [Исследование](docs/MOD_RESEARCH.md)
- [Test Lab](docs/TEST_LAB.md)
- [План проверки](docs/TEST_PLAN.md)
- [Статус этапа](docs/PROJECT_STATUS.md)
- [Задания](prompts/)

Этап 3 не начат. Следующий этап требует отдельного принятия текущего этапа пользователем.
