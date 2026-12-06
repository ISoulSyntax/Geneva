"""Descriptions for the 13 approved physical progression modules. Never creates module recipes."""
import json
from generate_bio_icons import ASSETS

MODULES = [
    ('climate_adaptation', 'Климатическая адаптация', 'Climate adaptation'),
    ('water_resistance', 'Устойчивость к воде', 'Water resistance'),
    ('antiseptic_resistance', 'Устойчивость к антисептикам', 'Antiseptic resistance'),
    ('fire_resistance', 'Огнестойкость', 'Fire resistance'),
    ('filtration_resistance', 'Устойчивость к фильтрации', 'Filtration resistance'),
    ('symptom_masking', 'Подавление лёгких симптомов', 'Light symptom suppression'),
    ('latency', 'Латентность', 'Latency'),
    ('false_signature', 'Ложная диагностическая сигнатура', 'False diagnostic signature'),
    ('slow_progression', 'Замедленное развитие', 'Slow progression'),
    ('dormancy', 'Спящее состояние', 'Dormancy'),
    ('cyclic_activity', 'Циклическая активность', 'Cyclic activity'),
    ('instability', 'Нестабильность', 'Instability'),
    ('genome_stability', 'Стабильность генома', 'Genome stability'),
]


def description(name, level):
    percent = 15 * level
    if name == 'climate_adaptation':
        return (f'Компенсация {percent}% биомного штрафа к высыханию и холодной среде. Не меняет иммунный ответ носителя и бонусы передачи.',
                f'Compensates {percent}% of biome drying and cold-environment penalties. Does not change host immunity or transmission bonuses.')
    if name == 'water_resistance':
        return (f'Снижение потери активности вируса в воде на {percent}%. Не открывает водную передачу.',
                f'Reduces viral activity loss in water by {percent}%. Does not open water transmission.')
    if name == 'antiseptic_resistance':
        return (f'Защита от химических дезинфекторов, включая антисептики: шанс выживания {2*level}%. Отдельный бросок для каждого штамма при обработке пустого шприца или пробирки. Не защищает от УФ и нагрева.',
                f'Resists chemical disinfectants, including antiseptics: {2*level}% survival chance. Each strain rolls separately when an empty syringe or tube is treated. Does not protect against UV or heat.')
    if name == 'fire_resistance':
        return (f'Выживание после цикла автоклава: {level}%; после огненного воздействия на осевший вирус: {level}%. Не проверяется каждый тик.',
                f'Survival after an autoclave cycle: {level}%; after a fire exposure on settled virus: {level}%. Not a per-tick check.')
    if name == 'filtration_resistance':
        return (f'Эффективность фильтра снижена на {4+4*level}%, остаётся {96-4*level}%. Не отключает герметичный замкнутый контур.',
                f'Filter efficiency reduced by {4+4*level}%; {96-4*level}% remains. Does not disable a sealed closed circuit.')
    if name == 'symptom_masking':
        return (f'Вероятность лёгких приступов снижена на {percent}%. Не меняет их силу, урон и уже действующие приступы; средние и тяжёлые не подавляются.',
                f'Reduces light symptom attack probability by {percent}%. Does not change strength, damage or existing attacks; medium and heavy symptoms are unaffected.')
    if name == 'latency':
        return (f'Фаза после инкубации: {5*level} мин без симптомов, передача разрешена установленными маршрутами. Несовместимо с быстрым началом.',
                f'Post-incubation phase: {5*level} min without symptoms; installed transmission routes remain allowed. Conflicts with rapid onset.')
    if name == 'false_signature':
        return (f'Помеха диагностике с шансом {5+5*level}%: результат должен быть отмечен как сомнительный, не как «здоров».',
                f'{5+5*level}% chance of diagnostic interference: mark the result inconclusive, not healthy.')
    if name == 'slow_progression':
        return (f'Активное течение и стадии болезни дольше на {percent}%, инкубация не меняется. Общий предел 168 реальных часов.',
                f'Active course and stages last {percent}% longer; incubation unchanged. Overall cap: 168 real hours.')
    if name == 'dormancy':
        return (f'Покой {2*level} реальных ч: симптомы приостановлены, обнаружение диагностикой снижено (величина ещё не задана). Предел 168 ч не останавливается.',
                f'{2*level} real hours of rest: symptoms paused, diagnostic detection reduced (amount still undecided). The 168h cap keeps running.')
    if name == 'cyclic_activity':
        minutes = [30, 40, 50, 60, 90][level-1]
        return (f'Чередование активности/покоя по {minutes}/{minutes} реальных мин. Общий предел болезни 168 ч.',
                f'Activity/rest alternate for {minutes}/{minutes} real minutes. Overall disease cap: 168h.')
    if name == 'instability':
        return (f'Мутация +{percent}% до общего капа. Несовместимо со стабильностью генома; не меняет код совместимости автоматически.',
                f'Mutation +{percent}% before the overall cap. Conflicts with genome stability; does not automatically change compatibility code.')
    if name == 'genome_stability':
        return (f'Мутация −{percent}%. Несовместимо с нестабильностью.', f'Mutation −{percent}%. Conflicts with instability.')
    raise ValueError(name)


def main():
    for language, index in [('ru_ru', 0), ('en_us', 1)]:
        path = ASSETS / 'lang' / (language + '.json')
        words = json.loads(path.read_text(encoding='utf-8-sig'))
        for key in list(words):
            if 'chemical_resistance' in key:
                del words[key]
        for name, ru, en in MODULES:
            words['module.cbc_gc.' + name] = (ru, en)[index]
            words['tooltip.cbc_gc.module.' + name] = description(name, 1)[index]
            for level in range(1, 6):
                words[f'tooltip.cbc_gc.progression.{name}.{level}'] = description(name, level)[index]
        words.update({
            'module.cbc_gc.livestock_transmission': ('Передача через скот', 'Livestock transmission')[index],
            'tooltip.cbc_gc.module.livestock_transmission': ('Маршрут через куриц, овец и коров. Предмет готов; заражение, события передачи и шансы I–V пока не реализованы/не согласованы.',
                                                            'Route through chickens, sheep and cows. Item ready; infection, transmission events and I–V chances are not implemented/defined yet.')[index],
            'tooltip.cbc_gc.module.rapid_onset': ('Короче инкубация. Несовместимо с латентностью.',
                                                 'Shorter incubation. Conflicts with latency.')[index],
            'tooltip.cbc_gc.progression.analysis': ('Получение: анализ крови поддержанных мобов. Крафтов нет.',
                                                   'Obtained by analyzing supported mob blood. No crafting recipes.')[index],
            'tooltip.cbc_gc.progression.pending': ('Состояние инфекции подключено через админ-команды. Приступы, диагностика и дезинфекция ещё не подключены.',
                                                  'Infection state is connected through admin commands. Attacks, diagnostics and disinfection are not connected yet.')[index],
            'message.cbc_gc.chassis.latency_rapid_onset': ('Латентность несовместима с быстрым началом.',
                                                         'Latency conflicts with rapid onset.')[index],
            'message.cbc_gc.chassis.mutation_conflict': ('Нестабильность несовместима со стабильностью генома.',
                                                       'Instability conflicts with genome stability.')[index],
        })
        path.write_text(json.dumps(words, ensure_ascii=False, indent=4) + '\n', encoding='utf-8')
    print('Generated 13 progression module names and 65 descriptions per language; no recipes.')


if __name__ == '__main__':
    main()
