# Производственная биопрогрессия — начальный игровой баланс

Актуальные новые исследования/стоимости и границы — `DIAGNOSTICS.md`,
общая сводка — `CURRENT_STATUS.md` (05.12.2026). Название аппарата получения
модулей «Биомолекулярный экстрактор» согласовано, ресурсы ещё не переименованы.
Наличие реализованной диагностики не означает готовность будущих лекарств,
сывороток, прививок и дезинфектора.

Сверено22.11:30 производственных рецептов в recipe/bio,20 частей корпуса;
крафтов модулей нет. Старые18 рецептов ниже — подмножество, не весь каталог.
Наличие производства не означает готовность диагностики/дезинфекции: `BIO_STATUS.md`.

Последнее решение: **крафты модулей симптомов отменены**,23 рецепта и23 unlock
удалены. Модули получают анализом крови с тирами нуклеотидов, см.`SYMPTOM_MODULES.md`.
В`recipe/bio/` остаются30 производственных рецептов наборов, корпуса и машин.

Дополнение: после расширения корпуса добавлены ещё12 рецептов частей;
теперь в `recipe/bio/`30 рецептов, компонентов корпуса20. Таблица новых12,
характеристики и ограничения находятся в `FULL_CHASSIS.md`.
Ниже сохранена таблица исходных18 производственных рецептов.

Рецепты добавлены по продолжению задачи. Числа ниже — **предварительные**, а не
отдельно утверждённые владельцем цены. Это абстрактный игровой крафт, не реальные
биологические/химические процедуры. Старые рецепты не удалены и не заменены.

## Машина

Все восемь производственных рецептов используют существующий тип
`cbc_gc:aluminum_mixing`: **алюминиевые чаша и миксер нашего мода**, не обычный
миксер Create. Новых машин или энергетической системы для наборов нет.
Категория JEI уже регистрирует все рецепты этого типа, отдельный плагин не нужен.

Нагрев и жидкости этим рецептам не требуются. Нужен привод Create: сохраняются
существующий расход миксера40SU×RPM сети и его замедление. `processing_time`
в таблице — параметр рецепта Create, **не обещанная длительность в тиках мира**;
реальное время зависит от оборотов и существующей формулы миксера.

Все recipe ID начинаются с `cbc_gc:bio/`; все предметы без префикса в таблицах
имеют namespace `cbc_gc:`. Рецепты лежат в
`src/main/resources/data/cbc_gc/recipe/bio/`, доступны для переопределения datapack.

## Наборы и сырьё

| Окончание recipe ID | Входы (каждый ×1, если не указано иное) | Выход | processing_time |
|---|---|---|---:|
| `organic_concentrate_from_crops` | `minecraft:wheat`×2, `minecraft:beetroot`, `salt` | `organic_concentrate`×2 |400|
| `organic_concentrate_from_scraps` | `minecraft:rotten_flesh`, `minecraft:wheat`, `salt` | `organic_concentrate`×2 |400|
| `basic_amino_acid_kit` | `organic_concentrate`, `ammonium_chloride`, `minecraft:glass_bottle` | `basic_amino_acid_kit`×1 |600|
| `basic_nucleotide_kit` | `nitrate_dust`, `phosphorus_dust`, `silicon_crystal`, `minecraft:glass_bottle` | `basic_nucleotide_kit`×1 |600|
| `purified_amino_acid_kit` | `basic_amino_acid_kit`, `silicon_crystal`, `aluminum_dust` | `purified_amino_acid_kit`×1 |800|
| `purified_nucleotide_kit` | `basic_nucleotide_kit`, `silicon_crystal`, `aluminum_dust` | `purified_nucleotide_kit`×1 |800|
| `precision_amino_acid_kit` | `purified_amino_acid_kit`, `create:precision_mechanism` | `precision_amino_acid_kit`×1 |1200|
| `precision_nucleotide_kit` | `purified_nucleotide_kit`, `create:precision_mechanism` | `precision_nucleotide_kit`×1 |1200|

Базовый набор включает бутылку; при повышении качества используется тот же набор,
новая бутылка не нужна. Расходованный при работе машины набор не возвращает бутылку:
это цельный игровой расходник, не стандартный рецепт переливания жидкости.
В производстве не используется кровь, поэтому кровь игрока не становится источником
материалов. У органики есть полностью растительный источник.

Единственный новый item этого этапа: `cbc_gc:organic_concentrate` (стак64),
собственная32×32 иконка; генератор дополнен в `tools/generate_bio_icons.py`.
Все остальные предметы уже существовали и проверены игровыми рецептами.

## Компоненты корпуса — обычный верстак, бесформенные рецепты

Выход всегда один стандартный компонент без качества/дополнительных данных.
Ингредиенты требуют именно **базовые** наборы: дорогие наборы не дают бонуса
компоненту и не подменяются/не расходуются автоматически вместо базовых.
Расходники финальной сборки оплачиваются отдельно, как и раньше.

| Окончание recipe ID = выходной предмет | Входы |
|---|---|
| `genome_dsdna` | `basic_nucleotide_kit`×2, `aluminum_dust`×1 |
| `genome_ssrna_plus` | `basic_nucleotide_kit`×2, `sulfur_dust`×1 |
| `capsid_icosahedral` | `basic_amino_acid_kit`×2, `silicon_crystal`×1 |
| `capsid_helical` | `basic_amino_acid_kit`×2, `aluminum_ingot`×1 |
| `envelope_naked` | `basic_amino_acid_kit`×1, `salt`×1 |
| `envelope_lipid` | `basic_amino_acid_kit`×1, `organic_concentrate`×1 |
| `surface_classic` | `basic_amino_acid_kit`×1, `aluminum_dust`×1 |
| `surface_enzymatic` | `basic_amino_acid_kit`×1, `organic_concentrate`×1, `silicon_crystal`×1 |

## Лаборатории — обычный верстак

`cbc_gc:bio/bio_workbench` → `cbc_gc:bio_workbench`×1:

```text
A G A    A = cbc_gc:aluminum_ingot          (4)
E C E    G = minecraft:glass                (1)
A R A    E = create:electron_tube           (2)
         C = create:andesite_casing         (1)
         R = create:precision_mechanism     (1)
```

`cbc_gc:bio/bio_workbench_wide` → `cbc_gc:bio_workbench_wide`×1:

```text
A A A    A = cbc_gc:aluminum_ingot          (5)
A B A    B = cbc_gc:bio_workbench           (1)
C C C    C = create:andesite_casing         (3)
```

Существующий рецепт `cbc_gc:blood_analyzer` не менялся. Его расходники анализа
теперь тоже производятся в выживании. Новые10 рецептов верстака имеют обычные
Minecraft recipe-book advancements при получении соответствующего материала;
это подсказки книги рецептов, не новая система персональных исследований.

## Проверки и границы готовности

GameTest проверяет загрузку18 рецептов/реальные ID, обработку всех8 рецептов
в настоящей алюминиевой чаше через `BasinRecipe.match/apply`, правильное списание
и количество выхода, отсутствие потерь при неполных входах/забитом выходе,
крафт компонентов без наследования качества и оба рецепта лабораторий.
Проверка обработки чашей не равна ручному прогону всей вращающейся линии.

Исторический итог этапа производства: `build runGameTestServer --offline` — BUILD SUCCESSFUL,143/143 GameTest,
45/45 JUnit. JSON, ссылки advancements и PNG проверены. Лог
`C:\Users\nikita\AppData\Local\Temp\opencode\bio-production-final-tests.log`.
Клиент запущен отдельно после сборки (`bio-production-client.log`).

Материальная цепочка доступна без creative: ресурсы → наборы → анализ крови /
улучшение → корпус → сборка образца. Инфекция передаётся общими пятью маршрутами,
скотом и шприцами;23 симптома работают. Правила23.11 — `BIO_TRANSMISSION.md`.
Уникальные эффекты корпуса и переработанный адаптивный GUI остаются отдельными задачами.
