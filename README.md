# UniqueItems Boost (Fabric 26.3, серверный)

Мод + патч датапака UniqueItems. Логика сфер не меняется, меняется только то, как часто и как дорого датапак её проверяет.

## Что делает
Датапак каждые 10 тиков выполняет ~70 команд `execute as @a ... items entity ...` и ещё ~25 команд каждый тик.
Каждая такая команда обходит слоты каждого игрока и сравнивает NBT.

Мод в конце каждого тика делает один проход по инвентарю игрока и ставит теги:
`uim.active`, `uim.m.<сфера>`, `uim.o.<сфера>`, `uim.w.<сфера>`, `uim.b.<сфера>`, `uim.c.<сфера>`.
Патч датапака (`patch_datapack.py`) заменяет:
- все проверки `items entity @s <слоты> *[custom_data~{unique_items:{sphere:"X"}}]` на `entity @s[tag=uim.<область>.X]`;
- `execute as @a` на `execute as @a[tag=uim.active]`, так что игроки без сфер, маркеров и таймеров не обрабатываются вообще.

`uim.active` держится, пока у игрока есть предмет с `unique_items`, ненулевой таймер/кулдаун `uniqueitems.*`,
не выполнена миграция, и ещё 60 тиков после потери последней сферы (чтобы датапак успел снять баффы).

Безопасный откат: мод каждый тик ставит `#uim_t` и `#uim_f` в `uniqueitems.tmp`. Если мода нет, датапак
сам запускает оригинальную логику (`vanilla/tick`, `vanilla/fast_tick`).

## Сборка
Нужны Java 25 и Gradle 9.6.0.
    gradle wrapper --gradle-version 9.6.0   # один раз
    ./gradlew build
Jar: `build/libs/uniqueitems-boost-1.0.0+mc26.3.jar`. Либо запушьте проект на GitHub: workflow `.github/workflows/build.yml` соберёт jar.

## Установка
1. Jar в `mods/` сервера (нужен Fabric API).
2. Вместо UniqueItems.zip положите UniqueItems-Optimized.zip в `world/datapacks/`, затем `/reload`.
Свой датапак можно пропатчить заново: `python3 patch_datapack.py UniqueItems.zip UniqueItems-Optimized.zip`.

## Что не оптимизировано
`@e[type=marker,tag=uniqueitems.grow]` и `@e[type=item_display,tag=uniqueitems.proj]` каждый тик, `cd/show`, `use_dispatch`
(они вызываются сразу после действий игрока и читают предметы напрямую).
