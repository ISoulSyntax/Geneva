# Выпуск CBC The Geneva Convention

## Состояние настройки

Настроен **Mod Publish Plugin 2.2.1** для Gradle 9.2.1:
GitHub Releases, Modrinth, CurseForge; Minecraft **1.21.1**, **NeoForge**, **Java 21**.
Игровой код, модели, текстуры и интерфейсы не меняются.

**Опубликован `1.0.0-alpha.2`** (тег `v1.0.0-alpha.2`, коммит `0054fb8`).
Владелец разрешил первый выпуск 13.12.2026; `RELEASES_ENABLED=true`.
Variables: Modrinth `n5MiKwwZ`, CurseForge `1860982`; значения токенов
не раскрываются.

- GitHub Release `v1.0.0-alpha.2` (prerelease), asset
  `cbc_gc-1.0.0-alpha.2.jar`, SHA-256
  `141c1efadf96573b70729df0fe0137e0bb5deff4abf6784103af5cd09abb5761`.
- Modrinth: версия `1.0.0-alpha.2` загружена, проект отправлен на модерацию.
- CurseForge: файл принят (`fileId 10276583`), проект и файл ждут модерации.
- Первый прогон `v1.0.0-alpha.1` (run `49115705000`) дошёл до Modrinth, но
  CurseForge отклонил slug `create-tfmg`. Версия зарезервирована
  (`publish-reserved/v1.0.0-alpha.1`), поэтому исправление вышло как
  `1.0.0-alpha.2`, а версия `1.0.0-alpha.1` удалена с Modrinth. Повторный
  прогон (run `49116245414`) успешен на всех трёх платформах.

Инфраструктура отправлена в `main`: `73019b6`, затем обновление Actions
`2a7b0f2`. Удалённые dry-run `48063831527` и `48065182543` успешны.
Второй: 30 тестов инфраструктуры и 246 JUnit прошли; все три artifact-набора
скачаны и проверены. Итоги, ограничения лицензии/метаданных и блокеры —
`PUBLICATION_AUDIT.md`. Реальных загрузок, релизов и тегов не создавалось.
Не добавляйте токены в коммиты, Gradle properties или команды.

## Однократная настройка GitHub

В `Settings → Secrets and variables → Actions`:

| Тип | Имя | Значение |
|---|---|---|
| Variable | `MODRINTH_PROJECT_ID` | 8-символьный **Project ID** своего нового проекта, не slug |
| Variable | `CURSEFORGE_PROJECT_ID` | Числовой **Project ID** своего проекта |
| Variable | `RELEASES_ENABLED` | Пока **не задавать** / `false`; `true` только после разрешения первого выпуска |
| Secret | `MODRINTH_TOKEN` | PAT владельца/участника проекта с правами чтения проектов/версий и создания версий |
| Secret | `CURSEFORGE_TOKEN` | CurseForge **Upload API token** владельца/участника проекта |

`GITHUB_TOKEN` выдаётся Actions автоматически: вручную создавать PAT не нужно.
Только publish-job имеет `contents: write`; build-job — `contents: read`.
Токены внешних площадок передаются только шагам публикации/верификации
и отдельному read-only аудиту доступа после dry-run; не шагам компиляции
и не pull request. Read-only аудит делает только GET, сохраняет безопасную
сводку в `build/release/project-access-audit.json` и не пробует загрузки.

В `Settings → Environments` создайте **publishing**:
- включите **Required reviewers**, назначьте владельца;
- по возможности запретите самоодобрение;
- ограничьте deployment refs тегами `v*`;
- если репозиторий/тариф не поддерживает reviewers, оставьте `RELEASES_ENABLED=false`
  до явного разрешения владельца. Защиту окружения нужно настроить в GitHub UI:
  YAML сам по себе не создаёт required reviewers.

Разрешите Actions и выдачу write-token publish-job. Рекомендуется защитить `main`
и релизные теги от изменения/удаления. **Не удаляйте `publish-reserved/*`.**
Проекты Modrinth/CurseForge должны быть собственными, с заполненными лицензией,
описанием и правами загрузки; не используйте ID оригинального чужого мода.

## Источник версии и каналы

Меняйте **только `mod_version` в `gradle.properties`**:

```properties
mod_version=1.1.0-alpha.1
```

`project.version`, имя JAR, встроенная версия `neoforge.mods.toml` и номер
публикации берутся из этого значения.

| `mod_version` | Тег | Канал |
|---|---|---|
| `1.1.0-alpha.1` | `v1.1.0-alpha.1` | Alpha / GitHub prerelease |
| `1.1.0-beta.1` | `v1.1.0-beta.1` | Beta / GitHub prerelease |
| `1.1.0` | `v1.1.0` | Release / обычный GitHub Release |

Используются форматы `X.Y.Z`, `X.Y.Z-alpha.N`, `X.Y.Z-beta.N`.
`latest`, `SNAPSHOT`, `rc`, суффиксы без номера не принимаются.
Тег обязан точно соответствовать версии. Один номер нельзя переиспользовать.
Перевод Alpha → Beta → Release означает **новый номер**, не повторную загрузку.

## Как работает сборка

1. Checkout полной истории и тегов, Java 21, Python 3.12, Gradle Wrapper.
2. Тесты release-инструментов (`test_release.py`). Проверки незакоммиченного
   игрового контента в инфраструктурный коммит не включаются.
3. `tools/prepare_ci_mods.py` получает шесть зафиксированных compile-only JAR
   из Modrinth CDN и проверяет **SHA-512** по `gradle/ci-mods.json`.
   Локальные несовпадающие JAR не перезаписываются.
   `libs/` и Wrapper уже хранятся в Git.
4. `./gradlew releaseMetadata` зависит от `build`: компиляция и JUnit должны
   пройти **до подготовки публикации**. Это обычный Gradle build, не
   `runGameTestServer`; полные GameTest/ручную приёмку проводите отдельно.
5. Основной JAR берётся из **`tasks.jar.archiveFile`**, не из случайного первого
   `build/libs/*.jar`. `sources`/`javadoc` не выбираются и не публикуются.
6. `build/release/metadata.json` фиксирует версию, канал, commit, путь и SHA-256.
   Проверяется версия внутри JAR, наличие скомпилированных классов и LICENSE.
7. Формируется `build/release/CHANGELOG.md`; dry-run всех трёх платформ.
8. Actions сохраняет `release-payload` (готовый JAR + manifest + changelog) и
   `release-preview`. Publish-job использует **тот же JAR без пересборки**.
   `release-checks` дополнительно сохраняет XML/HTML-отчёты JUnit.

Обычный `.github/workflows/build.yml` тоже скачивает compile dependencies,
запускает тесты release-инструментов и `./gradlew build`. В fork/PR секреты не нужны.
`run/` с мирами/логами и сторонними модами не добавляется в репозиторий или релиз.
Скачанные зависимости **не встраиваются** в публикуемый мод.

## Changelog

CI читает GitHub Releases (включая Alpha/Beta) и находит самый свежий по дате
публикации **не draft-релиз**, чей тег является предком текущего commit.
Берутся сообщения коммитов диапазона `previousTag..HEAD`, ссылка на diff и SHA.
Невыпущенные произвольные Git-теги за предыдущий релиз в CI не принимаются.
Для первой версии включается вся доступная история; старой истории до
первого импорта Git в этом проекте нет.

Если API/история недоступны, CI останавливается, не придумывает changelog.
Локальный `prepare --offline` использует ближайший доступный version-тег:
это **предпросмотр**, а не подтверждение GitHub Releases. Перед выпуском
проверьте changelog из workflow artifact, используйте осмысленные сообщения коммитов.

## Безопасный тест без публикации

На GitHub: **Actions → Publish mod → Run workflow**:
- выберите `main` или существующий `release_tag`;
- оставьте **dry_run = true** (значение по умолчанию);
- скачайте `release-payload` и `release-preview`, проверьте JAR и notes.

Даже если `RELEASES_ENABLED=true`, этот ручной dry-run ничего не публикует.
Сам dry-run не резервирует версию, не создаёт GitHub Release, не требует API tokens
и не загружает файлы на Modrinth/CurseForge. Следующий отдельный шаг использует
настроенные Secrets только для read-only диагностики проекта Modrinth
и доступа к списку игровых версий CurseForge. Upload API CurseForge
не подтверждает права на конкретный проект без загрузки; поэтому поле
`projectAccessVerified=false` ожидаемо и требует проверки в панели владельца.

Локально, из корня проекта, Python **3.11+**:

```powershell
python tools/prepare_ci_mods.py
python -m unittest discover -s tools/tests -v
.\gradlew.bat releaseMetadata --offline --no-daemon
python tools/release.py prepare --offline
.\gradlew.bat publishMods --offline --no-daemon -PreleaseDryRun=true
```

Первый запуск после добавления плагина может потребовать выполнить Gradle
без `--offline`, чтобы скачать **Mod Publish Plugin 2.2.1**.
Обычные кеши NeoForge/Gradle также должны быть предварительно получены.
Если вы правите только `PUBLISHING.md`, повторная сборка для чтения инструкции не нужна.

Плагин dry-run складывает копии JAR и JSON-квитанции в `build/publishMods/`.
Незаполненные ID отображаются как `UNCONFIGURED` и `0`; это только заглушки
для предпросмотра, реальная публикация с ними запрещена.

## Реальный выпуск — только после подтверждения владельца

1. Проверьте релизный JAR в игре, завершите нужные GameTest.
2. Измените `mod_version`; закоммитьте и отправьте изменения, дождитесь зелёного Build.
3. Запустите ручной dry-run и проверьте его artifacts/changelog.
4. Получите подтверждение владельца. Заполните ID/Secrets, настройте environment.
   Только теперь установите `RELEASES_ENABLED=true`.
5. Создайте и отправьте релизный тег:

   ```powershell
   git tag -a v1.1.0-alpha.1 -m "Geneva 1.1.0 Alpha 1"
   git push origin v1.1.0-alpha.1
   ```

6. Тег запускает Publish mod. После успешного build/preview и ручного approve
   environment выполняется публикация на все три площадки.
7. Альтернатива: **workflow_dispatch**, существующий `release_tag` нужного commit,
   **dry_run=false**. Не запускайте это одновременно с отправкой того же тега.
8. Проверьте шаг Verify и квитанции. CurseForge может принять файл и отправить
   его на модерацию: успешная загрузка не означает мгновенную публичную доступность.

Тег при `RELEASES_ENABLED=false` выполняет лишь build/preview. Для выпуска
после разблокировки используйте dispatch с этим **существующим тегом**,
не перемещайте и не пересоздавайте тег.

## Защита от повторной загрузки и частичных сбоев

- Все publish-workflow сериализованы одной concurrency-группой,
  `cancel-in-progress: false`.
- **Каждая** Gradle upload-task зависит от `publicationGate`, не только
  aggregate `publishMods`.
- Gate проверяет exact tag, commit, чистое tracked-дерево, version/channel,
  checksum основного JAR и changelog, оба ID, все токены.
- Локальный реальный запуск дополнительно требует переменные окружения
  `RELEASES_ENABLED=true` и `RELEASE_CONFIRM=v<точная версия>`.
  Для штатной работы используйте Actions, а не публикацию с рабочей машины.
- До первой загрузки проверяются существующие GitHub Releases (включая draft),
  Modrinth versions и постоянная GitHub reservation.
- Затем атомарно создаётся annotated ref **`publish-reserved/v<версия>`**,
  содержащий release manifest. Если ref уже есть или произошёл API-сбой,
  ни одна upload-task не начинается.
- Плагин делает **одну попытку**, без повторного POST при неопределённом результате.
- Порядок: Modrinth → CurseForge → GitHub Release. Alpha/Beta на GitHub —
  prerelease. Сам плагин создаёт draft, загружает файл, затем делает release публичным.

**Ограничение CurseForge:** Upload API не предоставляет список файлов.
Reservation гарантирует отсутствие повторной отправки **через эту систему**,
включая pending-модерацию и падение после успешного POST. Версии, вручную
загруженные вне системы до её использования, нужно проверить в панели CurseForge
самостоятельно; этот pipeline не может достоверно найти их этим Upload API token.
Поэтому используйте pipeline как единственный канал публикации этих номеров.

**Нет транзакции между тремя независимыми сервисами.** Если упала сеть/площадка,
версия считается занятой, даже когда результат загрузки неизвестен.
Автоматический rerun **не пытается догрузить или перезалить** эту версию.
Сохраните `publication-receipts` и reservation, проверьте панели площадок,
после исправления выпускайте **новую версию**. Не удаляйте reservation, тег,
загруженные файлы или историю для обхода защиты. Скриптов такого обхода здесь нет.

## Зависимости публикации

Единая карта — `gradle/release-dependencies.json`, проверяемая против существующего TOML:

| Мод | Отношение |
|---|---|
| Create | **required** |
| JEI | optional |
| Create Big Cannons | optional |
| Ritchie's Projectile Library | optional |
| Create: Diesel Generators | optional |
| Create: The Factory Must Grow | optional |
| Curios API | optional |
| Scorched Guns Neoforged | optional integration |
| Sable | optional integration |

Minecraft/NeoForge — platform/game metadata, а не dependencies на другой мод.
Диапазоны версий рантайм-зависимостей остаются в исходном `neoforge.mods.toml`;
публикация не меняет их и не делает все compile-only библиотеки обязательными.
Flywheel/Ponder/Registrate/Sable Companion уже доставляются соответствующими
родительскими модами, отдельно как required здесь не объявляются.

Modrinth использует проверенные Project ID зависимостей. CurseForge Upload API
принимает slugs. При переносе интеграции между проектами обновляйте карту.
Подтверждено первым выпуском: TFMG на CurseForge публикуется под slug
**`create-industry`** (не `create-tfmg`); остальные slugs приняты площадкой.
Анонимная проверка сайта может блокироваться Cloudflare; данные своего проекта
вводятся через Variables, не через подмену ID зависимостей.

## Файлы системы

- `gradle/publishing.gradle`: безопасный DSL плагина, выбор JAR, metadata, gate.
- `gradle/release-dependencies.json`: отношения на площадках.
- `gradle/ci-mods.json`, `tools/prepare_ci_mods.py`: воспроизводимые compile inputs.
- `tools/release.py`: notes, проверка JAR, reservation, проверка квитанций.
- `tools/tests/test_release.py`: изолированные тесты с mock API; реальных POST нет.
- `.github/workflows/publish.yml`: tag/dispatch → build/preview → approved publish.
- `.github/workflows/build.yml`: сборка веток/PR без публикации.

В рамках подготовки конфигурации не нужно запускать live publication, создавать
release/reservation теги или менять GitHub Secrets автоматически.

## Проверки при подготовке

- Gradle `releaseMetadata` (включает `build`) и dry-run трёх платформ прошли
  локально без токенов. Никаких upload API не вызывалось.
- Отдельно проверен безопасный default без флага `releaseDryRun` и с пустыми
  CI-переменными ID. Проверка самой `publicationGate` с отключёнными релизами
  ожидаемо отказала **до любых API-запросов**; upload-task при этом не запускалась.
- Все шесть compile JAR скачаны отдельно с CDN в чистую временную папку
  и проверены по lockfile SHA-512.
- 27 изолированных Python-тестов проверяют каналы, версии/JAR, зависимости,
  changelog, блокировки/дубликаты и подтверждение загрузок через mock API.
- Оба workflow проверены `actionlint 1.7.12`.
- В этой Windows-среде Python-запрос к GitHub API встретил
  `SSLCertVerificationError` (локальная цепочка доверия). TLS-проверку
  **не отключали**. Онлайн-выбор предыдущего релиза здесь не подтверждён;
  локальный changelog проверен в offline-режиме и unit-тестах.
- Реальный запуск GitHub Actions/публикация/проверка прав двух площадок
  не выполнялись: сначала нужны ID, Secrets, push конфигурации и согласие владельца.
