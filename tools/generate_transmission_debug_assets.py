"""Developer monitor: original icon and bilingual text; no survival recipe."""
import json
from generate_bio_icons import ASSETS, Canvas

TEXTS = {
    'item.cbc_gc.transmission_debug': ('Отладчик передачи инфекции', 'Infection transmission debugger'),
    'tooltip.cbc_gc.transmission_debug': (
        'ПКМ по существу: выбрать и завершить только инкубацию (оператор/creative). В руке: таймер симптомов, доза и прогноз воздушной проверки для вас. ПКМ в воздух: полный отчёт; Shift+ПКМ в воздух: наблюдать себя. Реальные броски и проверки симптомов отмечаются чатом и звуком. Creative/Spectator не заражаются.',
        'Right-click an entity: select it and finish incubation only (operator/creative). Hold: symptom timer, your dose and estimated airborne roll ETA. Right-click air: full report; shift-right-click air: watch yourself. Actual rolls and symptom checks produce chat and sound. Creative/spectator players cannot be infected.'),
}
DEBUG = {
    'dead': ('цель мертва', 'target is dead'),
    'spectator': ('Spectator: заражение запрещено', 'spectator: infection blocked'),
    'creative': ('Creative: заражение запрещено; для теста нужен Survival', 'creative: infection blocked; test in survival'),
    'disabled': ('сервер запретил заражение игроков', 'server disabled player infection'),
    'eligible': ('получатель разрешён', 'recipient eligible'),
    'paused': ('пауза: %s', 'paused: %s'),
    'seconds': ('%sс', '%ss'),
    'already': ('этот штамм у вас уже есть', 'you already carry this strain'),
    'no_air': ('у источника НЕТ воздушного модуля', 'source has NO air module'),
    'not_contagious': ('источник ещё не заразен (инкубация)', 'source is not contagious (incubation)'),
    'self_source': ('для передачи нужен другой носитель', 'transmission requires another carrier'),
    'out_of_range': ('вне радиуса %s блоков', 'outside %s-block radius'),
    'wall': ('стена перекрывает воздушный путь', 'wall blocks the airborne path'),
    'protected': ('воздух блокируется СИЗ/биофильтром', 'PPE/biofilter blocks air'),
    'air_ready': ('доза %s/100; шанс %s%%; КД %sс; бросок ≈%sс*; радиус %s', 'dose %s/100; chance %s%%; CD %ss; roll ≈%ss*; radius %s'),
    'header': ('[БИО] Наблюдение: %s | Вы: %s', '[BIO] Watching: %s | You: %s'),
    'environment': ('Дистанция %s; базовый радиус I–III %s (IV +1, V +2); видимость %s; множитель воздушного шанса %s; игроки разрешены: %s',
                    'Distance %s; base radius I–III %s (IV +1, V +2); line of sight %s; air chance multiplier %s; players allowed: %s'),
    'empty': ('У наблюдаемой цели нет инфекции', 'watched target has no infection'),
    'strain': ('Штамм %s | %s | инкубация ещё %sс; до активной фазы %sс | симптомы через %s',
               'Strain %s | %s | incubation remaining %ss; active phase in %ss | symptoms in %s'),
    'air_line': ('Воздух → вы: %s (*прогноз при непрерывном воздействии, не гарантия заражения)',
                 'Air → you: %s (*estimate with continuous exposure, not guaranteed infection)'),
    'modules': ('Установлено: %s', 'Installed: %s'),
    'route': ('%s %s | ваша доза %s/100 | КД %sс | СИЗ ×%s', '%s %s | your dose %s/100 | CD %ss | PPE ×%s'),
    'self': ('Ваших штаммов: %s. Таймер симптомов работает только в активной фазе; он НЕ управляет передачей.',
             'Your strain count: %s. Symptom timer runs in the active phase only; it does NOT control transmission.'),
    'skipped': ('[БИО] Завершена инкубация у %s штаммов цели %s. Латентность/таймер симптомов не пропущены.',
                '[BIO] Finished incubation for %s strains on %s. Latency/symptom timers were not skipped.'),
    'permission': ('Только наблюдение: завершить инкубацию может оператор или creative.',
                   'Read-only: skipping incubation requires operator permission or creative mode.'),
    'hud_strain': ('%s | симптомы: %s | воздух: %s | штаммов %s', '%s | symptoms: %s | air: %s | strains %s'),
    'hud': ('%s | %s | %s', '%s | %s | %s'),
    'direct': ('прямая передача (кровь/инъекция)', 'direct transmission (blood/injection)'),
    'roll': ('[БИО: БРОСОК] %s, штамм %s, %s: выпало %s%% при шансе %s%% → %s',
             '[BIO: ROLL] %s, strain %s, %s: rolled %s%% against %s%% chance → %s'),
    'result.added': ('ЗАРАЖЕНИЕ', 'INFECTED'),
    'result.failed_chance': ('неудачный бросок', 'chance roll failed'),
    'result.full': ('лимит штаммов', 'strain limit reached'),
    'result.already_present': ('штамм уже есть/несовместимая запись', 'strain already present/incompatible record'),
    'symptom_check': ('[БИО: СИМПТОМЫ] Проверка у %s, штамм %s. Следующая через %s онлайн-секунд; это не гарантия приступа.',
                      '[BIO: SYMPTOMS] Check for %s, strain %s. Next in %s online seconds; an attack is not guaranteed.'),
}

def main():
    c = Canvas()
    c.rect(6, 2, 20, 28, (31, 40, 48))
    c.rect(8, 4, 16, 18, (66, 91, 89))
    c.rect(9, 5, 14, 15, (118, 189, 134))
    c.line((11, 8), (21, 8), (27, 66, 49), 2)
    c.line((11, 17), (21, 17), (27, 66, 49), 2)
    c.line((12, 9), (20, 16), (27, 66, 49), 2)
    c.line((20, 9), (12, 16), (27, 66, 49), 2)
    c.rect(10, 24, 4, 3, (219, 181, 65)); c.rect(18, 24, 4, 3, (91, 193, 198))
    c.save(ASSETS/'textures/item/transmission_debug.png')
    (ASSETS/'models/item/transmission_debug.json').write_text(json.dumps({
        'parent': 'minecraft:item/generated', 'textures': {'layer0': 'cbc_gc:item/transmission_debug'}}, indent=4)+'\n', encoding='utf-8')
    for index, lang in enumerate(('ru_ru', 'en_us')):
        path = ASSETS/'lang'/f'{lang}.json'
        words = json.loads(path.read_text(encoding='utf-8-sig'))
        words.update({key: pair[index] for key, pair in TEXTS.items()})
        words.update({f'debug.cbc_gc.transmission.{key}': pair[index] for key, pair in DEBUG.items()})
        path.write_text(json.dumps(words, ensure_ascii=False, indent=4)+'\n', encoding='utf-8')
    print('Generated transmission debugger icon/model and bilingual monitoring texts; no recipe.')

if __name__ == '__main__':
    main()
