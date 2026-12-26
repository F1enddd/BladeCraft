# План проверки

| Проверка | Команда или действие | Результат |
|---|---|---|
| Java и сборка | `./tools/build-windows.ps1 clean build test` | JUnit, проверка метаданных JAR и сборка datapack |
| Карта и правила запуска | `python -m unittest discover -s tools -p "test_*.py" -v` | Сверка генерации, семь площадок, правила выбора библиотек |
| Dev-клиент | `./tools/build-windows.ps1 runClient` | Строка `BladeCraft client initialized` в журнале |
| Production | `python tools/test_instance.py install`, затем `launch` | Мод загружен из выделенного `mods` |
| Карта | Установить datapack в выделенный мир и выполнить `/function bladecraft_lab:build` | Семь подписанных площадок, перенос на первую |
| Регрессия карты | `/function bladecraft_lab:verify` | Через 3 секунды сообщение `All seven Lab regions verified` |

После запуска проверить журнал `logs/latest.log` выделенного экземпляра. В мире осмотреть площадки и сохранить снимок клавишей F2. Для повторной установки закрыть клиент. Действия с миром выполняются только в выделенном экземпляре.

Координаты площадок по X начинаются с 0 и увеличиваются на 32. Каждая площадка занимает 25 × 25 блоков на Y 100. Порядок соответствует roadmap.
