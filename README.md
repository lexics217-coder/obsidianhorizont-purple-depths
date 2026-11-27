# ObsidianHorizont: Purple Depths

MVP для Minecraft 1.21 / Fabric / Java 21.

## Установка
Положи `obsidianhorizont-purple-depths-1.0.0.jar` в `mods` и установи Fabric API для Minecraft 1.21. Мод работает на клиенте и dedicated server.

## Сборка
```bash
./gradlew build
```
Результат: `build/libs/obsidianhorizont-purple-depths-1.0.0.jar`.

## Команды
- `/oh level` — показать Dungeon Level и оставшийся XP.
- `/oh enter <1-5>` — войти в арену тира (уровневые требования).
- `/oh hub` — телепорт в хаб.
- `/oh givekey <1-5>` — выдать ключ (оператор).
- `/oh setlevel <player> <level>` — установить уровень (оператор).
- `/oh reset <player>` — сбросить прогресс (оператор).

## Прохождение тира I
Начни с `/oh hub`, затем `/oh enter 1`. Победи мобов и босса, получай Dungeon XP. Ключи тиров также можно выдать командой `/oh givekey 1`; использование ключа телепортирует на арену его тира.

## Ограничения MVP
Арены генерируются при входе в обычном измерении, а не в отдельном `obsidianhorizont:purple_depths`; нет собственного worldgen/портального блока, отдельной системы loot tables/advancements/рецептов и индивидуального boss loot. XP хранится в PersistentState мира (NBT), а не в player NBT. Баланс и атрибуты базовые; босс-бар — MVP. Все текстуры блоков/предметов ванильные.

## Получение JAR без локальной Java/Gradle
Загрузи проект в GitHub (push). Открой вкладку **Actions → последний build → obsidianhorizont-jar** и скачай artifact. Workflow собирает проект на Java 21.
