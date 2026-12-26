# Статус проекта

## Этап 1 — READY FOR REVIEW

Дата проверки 26 декабря 2026 года. Этап ожидает решения пользователя. Этап 2 не начат.

| Статус | Результат |
|---|---|
| VERIFIED | Чистая сборка Gradle 8.12.1, JUnit, 5 Python-тестов, проверка production JAR и сборка datapack |
| VERIFIED | Dev-клиент Minecraft 1.21.1 с Fabric Loader 0.16.10 загрузил BladeCraft 0.1.0 |
| VERIFIED | Production JAR установлен в отдельный экземпляр и загружен обычным клиентом на Java 21 |
| VERIFIED | В одиночном мире построена карта. Функция проверки подтвердила блок пола и табличку каждой из семи площадок |
| VERIFIED | SHA-256 установленного JAR совпал с результатом чистой сборки |
| NOT VERIFIED | Другие версии Minecraft, NeoForge, Forge, другие ОС и сторонние библиотеки в комбинации |
| KNOWN LIMITATION | На Windows путь проекта с кириллицей вызвал ошибку загрузки тестового класса Gradle. Временный ASCII-диск в `tools/build-windows.ps1` устранил её |
| KNOWN LIMITATION | Офлайн-клиент может сообщать о тайм-ауте сетевых служб Mojang. Одиночный мир загрузился и проверка карты прошла |
| VERIFIED | Приватный репозиторий [F1enddd/BladeCraft](https://github.com/F1enddd/BladeCraft) создан. Коммит `912b9eb` отправлен и подтверждён через `git ls-remote` |

## Доказательства

- [Выдержка журнала production-клиента](evidence/production-check.log)
- [Снимок Combat Arena](evidence/combat-arena.png)
- SHA-256 JAR `34ca9d131faf5321653a9c63ff8928c3c4187454c3fe8f14bd524b020ed95cba`.
- Выделенный экземпляр находится в `%LOCALAPPDATA%/BladeCraft/test-instance`. Мир называется `BladeCraft Lab`.
- Команды `/function bladecraft_lab:build` и `/function bladecraft_lab:verify` проверены в мире. Проверка выводит `All seven Lab regions verified`.

## Git

Коммит реализации `5306ec2930063cebd5ec12f456747e86d3c6b8ec`. Remote `origin` указывает на приватный репозиторий проекта. Удалённая ветка `master` подтверждена на коммите `912b9eb639b7fdfc41cefa4909d52e18d38379d4`. Релиз не создавался.
