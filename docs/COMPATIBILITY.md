# Совместимость

Проверенная основа — Minecraft Java 1.21.1, Fabric Loader 0.16.10, Java 21 на Windows x64. Production JAR загружается в отдельном клиенте. Сборка и тесты также проходят в GitHub Actions на Linux. Другие версии Minecraft и запуск на других ОС не проверялись.

| Компонент | Версия | Назначение |
|---|---|---|
| Minecraft | 1.21.1 | Клиент и одиночный мир |
| Fabric Loader | 0.16.10 | Production |
| Fabric Loader | 0.19.3 | Research |
| Fabric Loom | 1.9.2 | Разработка и remap |
| Gradle | 8.12.1 | Сборка |
| JDK | 21 | Сборка и запуск |
| JUnit | 5.11.4 | Тесты |
| Python | 3.10+ | Генерация карты и подготовка экземпляров |

Условия использования Minecraft определяет [EULA](https://www.minecraft.net/eula). Fabric Loader распространяется под [Apache-2.0](https://github.com/FabricMC/fabric-loader/blob/master/LICENSE), Loom под [MIT](https://github.com/FabricMC/fabric-loom/blob/dev/1.20/LICENSE), Gradle под [Apache-2.0](https://github.com/gradle/gradle/blob/master/LICENSE), JUnit под [EPL-2.0](https://github.com/junit-team/junit5/blob/main/LICENSE.md). Условия Java зависят от дистрибутива. Условия mappings выводятся Loom.

Blade Mode требует встроенный сервер (одиночный мир без LAN): клиентский мод не может замедлить чужой сервер. Обычный удар использует ванильный пакет атаки.

Исследовательская группа требует более нового Loader. Её версии, лицензии и ограничения перечислены в [каталоге](MOD_RESEARCH.md). Production не содержит исследовательские моды. NeoForge и Forge потребуют отдельных адаптеров и клиентских проверок.
