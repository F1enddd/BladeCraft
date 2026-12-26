# План проверки

| Проверка | Команда или действие | Ожидаемый результат |
|---|---|---|
| Сборка | `./tools/build-windows.ps1 clean build test` | JUnit, Python-тесты, проверка JAR и сборка datapack |
| Генерация | `python -m unittest discover -s tools -p "test_*.py" -v` | Совпадение функций, границ и числа сущностей |
| Production | `python tools/test_instance.py install`, затем `launch` | Строка `BladeCraft client initialized` |
| Карта | `/function bladecraft_lab:build`, затем `verify` | Сообщение `All seven Lab regions verified` |
| Осмотр | `scenario/anatomy`, затем `warp/anatomy` | Шесть образцов на постаментах |
| Нагрузка | `scenario/performance_<число>`, затем `warp/performance` | Количество совпадает с заданным |
| Research | `python tools/test_instance.py launch --environment research` | Совместная загрузка группы, проверка модели и меню Emotecraft |

Для команд без полного префикса используйте `/function bladecraft_lab:`. После задержки сценария число загруженных сущностей можно проверить через `/execute if entity @e[tag=bc_lab_performance]`. Тестировать следует в выделенном мире. Подробности приведены в [Test Lab](TEST_LAB.md).

Результаты, ограничения и ссылки на доказательства находятся в [статусе](PROJECT_STATUS.md).
