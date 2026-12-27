# План проверки

| Проверка | Команда или действие | Ожидаемый результат |
|---|---|---|
| Сборка | `./tools/build-windows.ps1 clean build test` | JUnit, Python-тесты, проверка JAR и сборка datapack |
| Детерминированная траектория | JUnit `DeterministicTrajectoryTest` и `src/test/resources/trajectories/basic_sweep.csv` | Два повторных прогона дают одинаковые положения и ориентации |
| Фильтр ввода | JUnit `WeaponControllerTest.mouseFilterDampensSmallAlternatingNoiseButKeepsFastFlicksResponsive` и `subpixelMouseNoiseDoesNotMoveTheSword` | Небольшой чередующийся шум ослаблен; быстрый flick остаётся отзывчивым; субпиксельный шум не двигает меч |
| Направление удара | JUnit `StrikeDirectionRegressionTest` и `SwordDynamicsTest` | Горизонтальный/вертикальный/диагональный взмах ведёт остриё в направлении мыши; клинок не ложится боком; ролл кромки не накапливается; кромка не вырождается |
| Blade Mode траектория | JUnit `BladeModeDrawTrajectoryTest`, `BladeModeLoopSimulationTest`, `InGameScenarioSimulationTest` | Нарисованный мышью штрих = предпросмотр = исполненный удар; полный цикл 12 этапов с контактом и допустимой скоростью урона; wall/combat достигают целей той же геометрией |
| Управление и направления | `python tools/test_instance.py launch --combat-checks --combat-mode poses` | Test Lab проверяет горизонталь, вертикаль, диагональ, смену направления, возврат, 6 сочетаний перспективы и хвата; завершает `poses PASS` |
| Реальная мышь | В выделенном test instance выполнить `/bctest watch`, затем удерживать ЛКМ и двигать мышь в разные стороны | Лаборатория пишет нативные mouse down/move/up, состояние захвата, ротацию камеры и состояние меча в `logs/latest.log` |
| Хват | Переключить `G` с мечом в руке и повторить проводку | Поза второй руки видима, двуручный меч разгоняется медленнее |
| Стена | Удерживать ЛКМ и провести меч через collider стены | Скорость клинка отклоняется или гаснет |
| Автотест стены | `python tools/test_instance.py launch --combat-checks --combat-mode wall` | Клинок регистрирует контакт с тестовым block collider, после проверки блоки площадки восстановлены |
| Автотест попадания | `python tools/test_instance.py launch --combat-checks --combat-mode combat` | Swept-контакт отправляет ванильные attack packets; здоровье тестового скелета уменьшается |
| Blade Mode | `python tools/test_instance.py launch --combat-checks --combat-mode blade` | Запись длится 10 секунд, мир заморожен, сохраняется нарисованный мышью путь острия; затем порядок точек быстро проигрывается по нарисованной линии и режим возвращается в READY (`blade PASS`) |
| Обычный урон | Разместить моба на Combat Arena и провести подтверждённым ударом | Контакт проходит узкую swept-проверку, сервер применяет обычный урон Minecraft |
| Зачарование | Выдать меч через `/give` с выбранным стандартным зачарованием | Оценка учитывает Sharpness, Smite и Bane of Arthropods; сервер сохраняет ванильный расчёт урона |
| Перспектива | Повторить ввод в первом и третьем лице | Предмет первого лица перемещается; модель игрока показывает управляемую позу в третьем лице |
| Генерация | `python -m unittest discover -s tools -p "test_*.py" -v` | Совпадение функций, границ и числа сущностей |
| Production | `python tools/test_instance.py install`, затем `python tools/test_instance.py launch --combat-checks --combat-mode poses` | Проверяется установленный production JAR в Minecraft 1.21.1 / Fabric Loader 0.16.10; строка `poses PASS` подтверждает прогон |
| Карта | `/function bladecraft_lab:build`, затем `verify` | Сообщение `All seven Lab regions verified` |
| Осмотр | `scenario/anatomy`, затем `warp/anatomy` | Шесть образцов на постаментах |
| Нагрузка | `scenario/performance_<число>`, затем `warp/performance` | Количество совпадает с заданным |
| Research | `python tools/test_instance.py launch --environment research` | Совместная загрузка группы, проверка модели и меню Emotecraft |

Для команд без полного префикса используйте `/function bladecraft_lab:`. После задержки сценария число загруженных сущностей можно проверить через `/execute if entity @e[tag=bc_lab_performance]`. Тестировать следует в выделенном мире. Подробности приведены в [Test Lab](TEST_LAB.md).

Результаты, ограничения и ссылки на доказательства находятся в [статусе](PROJECT_STATUS.md).
