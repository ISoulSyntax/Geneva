"""Texts for server infection state and operator-only debug commands. No new recipes or items."""
import json
from generate_bio_icons import ASSETS

TEXTS = {
    'command.cbc_gc.bio.help': ('Отладка инфекции: infect <цель> — проба в основной руке, без расхода; status <цель> — подробный цветной отчёт с категориями и сносками; clear <цель>; elapse <цель> <секунды> — ускорить возраст. Только оператор. Работают 23 симптома I–V, пять общих маршрутов и передача через скот. Иммунитет/лечение и покой/циклы не реализованы.',
                              'Infection debug: infect <target> reads the main-hand sample without consuming it; status <target> prints a color-coded, categorized report with notes; clear <target>; elapse <target> <seconds> advances disease age. Operators only. 23 symptoms at I–V, five general routes and livestock transmission work. Immunity/treatment and dormancy/cycles are not implemented.'),
    'command.cbc_gc.bio.report.title': ('ОТЧЁТ О БИОИНФЕКЦИИ · %s', 'BIO-INFECTION REPORT · %s'),
    'command.cbc_gc.bio.report.count': ('Активных штаммов: %s', 'Active strains: %s'),
    'command.cbc_gc.bio.report.empty': ('Инфекция не обнаружена. Завершённые записи уже удалены.', 'No infection detected. Finished records have already been removed.'),
    'command.cbc_gc.bio.report.strain': ('▰ ШТАММ %s', '▰ STRAIN %s'),
    'command.cbc_gc.bio.report.category.fact': ('▸ ФАКТ ЗАРАЖЕНИЯ', '▸ INFECTION RECORD'),
    'command.cbc_gc.bio.report.first_infected': ('  Факт заражения (UTC): %s', '  Infection recorded (UTC): %s'),
    'command.cbc_gc.bio.report.age': ('  Возраст от факта заражения: %s', '  Age since infection: %s'),
    'command.cbc_gc.bio.report.deaths': ('  Смертей с этим штаммом: %s', '  Deaths with this strain: %s'),
    'command.cbc_gc.bio.report.category.course': ('▸ ТЕЧЕНИЕ БОЛЕЗНИ', '▸ DISEASE COURSE'),
    'command.cbc_gc.bio.report.phase': ('  Текущая фаза: %s', '  Current phase: %s'),
    'command.cbc_gc.bio.report.course_started': ('  Начало текущего отсчёта течения (UTC): %s [4]', '  Current course clock origin (UTC): %s [4]'),
    'command.cbc_gc.bio.report.progress': ('  Активный прогресс: %s%% [1]', '  Active-course progress: %s%% [1]'),
    'command.cbc_gc.bio.report.active_duration': ('  Активная фаза (полная длительность): %s [2]', '  Active phase (full duration): %s [2]'),
    'command.cbc_gc.bio.report.active_remaining': ('  Остаток активного течения: %s', '  Active course remaining: %s'),
    'command.cbc_gc.bio.report.incubation': ('  Инкубация: %s', '  Incubation: %s'),
    'command.cbc_gc.bio.report.latency': ('  Латентность после инкубации: %s', '  Latency after incubation: %s'),
    'command.cbc_gc.bio.report.check': ('  До проверки симптомов: %s онлайн-тиков [3]', '  Until symptom check: %s online ticks [3]'),
    'command.cbc_gc.bio.report.category.modules': ('▸ СОСТАВ ШТАММА', '▸ STRAIN MODULES'),
    'command.cbc_gc.bio.report.module': ('  [%s] %s · уровень %s', '  [%s] %s · level %s'),
    'command.cbc_gc.bio.report.no_modules': ('  Модули не записаны.', '  No modules recorded.'),
    'command.cbc_gc.bio.report.module_category.symptoms': ('Симптомы', 'Symptoms'),
    'command.cbc_gc.bio.report.module_category.transmission': ('Передача', 'Transmission'),
    'command.cbc_gc.bio.report.module_category.resistance': ('Устойчивость', 'Resistance'),
    'command.cbc_gc.bio.report.module_category.stealth': ('Скрытность', 'Stealth'),
    'command.cbc_gc.bio.report.module_category.lifecycle': ('Течение / цикл', 'Course / lifecycle'),
    'command.cbc_gc.bio.report.notes': ('  [1] Процент активной фазы, не общий возраст инфекции. [2] Фактическая длительность с учётом модулей. [3] Считается только онлайн во время активной фазы; %s тиков = %s мин при 20 TPS. [4] Точка отсчёта сдвигается откатом после смерти; фактическое заражение и предел 168 ч не меняются.',
                                      '  [1] Share of the active phase, not total infection age. [2] Effective duration including modules. [3] Counts online only during active phase; %s ticks = %s min at 20 TPS. [4] This clock origin shifts when death rolls back the course; the recorded infection time and 168h deadline do not change.'),
    'command.cbc_gc.bio.elapsed': ('%s: имитировано %s секунд для %s записей инфекции, без догоняющих приступов.',
                                 '%s: simulated %s elapsed seconds for %s infection records, without catch-up attacks.'),
    'command.cbc_gc.bio.assigned': ('Отладочная инфекция назначена: %s. Образец не расходуется.', 'Debug infection assigned to %s. Sample not consumed.'),
    'command.cbc_gc.bio.status': ('%s: активных записей инфекции — %s.', '%s: %s current infection records.'),
    'command.cbc_gc.bio.entry': ('%s · %s · активный прогресс %s%% · активная фаза %s мин · до проверки %s онлайн-тиков.',
                               '%s · %s · active progress %s%% · active duration %s min · next check in %s online ticks.'),
    'command.cbc_gc.bio.diagnostics': ('Факт заражения UTC epoch-ms: %s · начало текущего течения: %s · возраст: %s мс · инкубация: %s мс · латентность: %s мс · смертей с инфекцией: %s · конфигурация штамма: %s',
                                     'Infection recorded UTC epoch-ms: %s · current course started: %s · age: %s ms · incubation: %s ms · latency: %s ms · deaths while infected: %s · strain configuration: %s'),
    'command.cbc_gc.bio.cleared': ('%s: снято записей инфекции — %s.', '%s: removed %s infection records.'),
    'command.cbc_gc.bio.living_required': ('Цель должна быть живым существом.', 'Target must be a living entity.'),
    'command.cbc_gc.bio.assign.already_present': ('Этот штамм уже назначен. Сроки и стадия не сброшены.', 'Strain already assigned. Timers and phase were not reset.'),
    'command.cbc_gc.bio.assign.invalid_sample': ('Нужна собранная пробирка с корректными UUID штамма и конфигурацией.', 'Hold an assembled sample with a valid strain UUID and configuration.'),
    'command.cbc_gc.bio.assign.strain_mismatch': ('Для этого UUID уже сохранена другая конфигурация. Запись не изменена.', 'This UUID already has another configuration. Existing record unchanged.'),
    'command.cbc_gc.bio.assign.full': ('Достигнут предел 8 одновременных записей инфекции.', 'The limit of 8 concurrent infection records has been reached.'),
    'command.cbc_gc.bio.assign.wrong_side': ('Операция разрешена только в серверном потоке.', 'Operation requires the server thread.'),
    'command.cbc_gc.bio.assign.dead': ('Нельзя назначить инфекцию мёртвому существу.', 'Cannot assign an infection to a dead entity.'),
    'bio.cbc_gc.phase.incubation': ('Инкубация', 'Incubation'),
    'bio.cbc_gc.phase.latent': ('Латентность', 'Latency'),
    'bio.cbc_gc.phase.active': ('Активная фаза', 'Active phase'),
    'bio.cbc_gc.phase.dormant': ('Покой', 'Dormancy'),
    'bio.cbc_gc.phase.finished': ('Завершено', 'Finished'),
}


def main():
    for language, index in [('ru_ru', 0), ('en_us', 1)]:
        path = ASSETS / 'lang' / (language + '.json')
        words = json.loads(path.read_text(encoding='utf-8-sig'))
        words.update({key: value[index] for key, value in TEXTS.items()})
        path.write_text(json.dumps(words, ensure_ascii=False, indent=4) + '\n', encoding='utf-8')
    print('Generated bilingual infection debug command and phase texts.')


if __name__ == '__main__':
    main()
