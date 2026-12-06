"""Bilingual symptom descriptions. Modules now come from blood analysis, never crafting."""
import argparse
import json
from generate_bio_icons import ASSETS

# Minimum analysis nucleotide tier, NOT the resulting physical module level.
SYMPTOMS = [
    ('cough', 1, 'Кашель', 'Cough'),
    ('nausea', 1, 'Тошнота', 'Nausea'),
    ('fatigue', 1, 'Усталость', 'Fatigue'),
    ('dizziness', 1, 'Головокружение', 'Dizziness'),
    ('headache', 1, 'Головная боль', 'Headache'),
    ('chills', 1, 'Озноб', 'Chills'),
    ('fever', 1, 'Повышенная температура', 'Fever'),
    ('tinnitus', 1, 'Нарушение слуха', 'Tinnitus'),
    ('appetite_loss', 1, 'Потеря аппетита', 'Appetite loss'),
    ('vomiting', 2, 'Рвота', 'Vomiting'),
    ('muscle_weakness', 2, 'Мышечная слабость', 'Muscle weakness'),
    ('convulsions', 2, 'Судороги', 'Convulsions'),
    ('coordination_loss', 2, 'Нарушение координации', 'Coordination loss'),
    ('photophobia', 2, 'Светобоязнь', 'Photophobia'),
    ('confusion', 3, 'Спутанность сознания', 'Confusion'),
    ('bleeding', 3, 'Тонкая кожа', 'Thin skin'),
    ('paralysis', 3, 'Паралич', 'Paralysis'),
    ('blindness', 3, 'Слепота', 'Blindness'),
    ('unconsciousness', 3, 'Потеря сознания', 'Unconsciousness'),
    ('respiratory_distress', 3, 'Нарушение дыхания', 'Respiratory distress'),
    ('organ_failure', 3, 'Органная недостаточность', 'Organ failure'),
    ('neurological_syndrome', 3, 'Неврологический синдром', 'Neurological syndrome'),
    ('critical_exhaustion', 3, 'Критическое истощение', 'Critical exhaustion'),
]


def descriptions(name, level):
    i = level - 1
    duration = [4, 6, 8, 10, 12][i]
    chance = [15, 20, 25, 30, 35][i]
    if name == 'cough':
        return ('Кашель со звуком; спринт заблокирован на время кашля. Длительность и шанс ещё не согласованы.',
                'Audible coughing; sprint disabled during coughing. Duration and chance still undecided.')
    if name == 'nausea':
        return (f'Nausea {(level+1)*4} с; шанс {chance}%.', f'Nausea for {(level+1)*4}s; {chance}% chance.')
    if name == 'fatigue':
        seconds = [20, 30, 40, 50, 60][i]
        amp = 'II' if level == 5 else 'I'
        return (f'Weakness {amp}, {seconds} с.' + (' Потеря сытости; величина ещё не задана.' if level == 5 else ''),
                f'Weakness {amp}, {seconds}s.' + (' Saturation loss; amount still undecided.' if level == 5 else ''))
    if name == 'dizziness':
        return (f'Плавные наклоны и покачивание камеры: {duration} с; амплитуда ×6 исходной (×4 предыдущей). GUI и управление не смещаются.',
                f'Smooth camera roll and sway: {duration}s; amplitude ×6 original (×4 previous). GUI and controls are not displaced.')
    if name == 'headache':
        seconds = (level+1)*2
        ru = f'Звук головной боли, {seconds} с.'
        en = f'Headache sound, {seconds}s.'
        if level >= 2:
            amp = 'II' if level == 5 else 'I'
            ru += f' Weakness {amp}.'
            en += f' Weakness {amp}.'
        if level >= 4:
            turning = 30 if level == 4 else 20
            ru += f' Поворот мышью: {turning}% обычной скорости без изменения настроек.'
            en += f' Mouse turning: {turning}% of normal speed without changing settings.'
        return (ru + f' Шанс {chance}%.', en + f' {chance}% chance.')
    if name == 'chills':
        amp = 'II' if level >= 4 else 'I'
        return (f'Тряска, снежная обводка, звук и Slowness {amp}: {duration*2} с. Без урона замерзанием.',
                f'Shake, powder-snow border, sound and Slowness {amp}: {duration*2}s. No freezing damage.')
    if name == 'fever':
        ru = f'Weakness I, {level*10} с.'
        en = f'Weakness I, {level*10}s.'
        return (ru + (f' Hunger I, {level} с.' if level >= 4 else ''),
                en + (f' Hunger I, {level}s.' if level >= 4 else ''))
    if name == 'tinnitus':
        reduction = [0, 0, 45, 75, 100][i]
        seconds = [0, 0, 10, 15, 20][i]
        return (f'Звон {level+1} с.' + (f' Все звуки тише на {reduction}% на {seconds} с; настройки не меняются.' if level >= 3 else ''),
                f'Ringing for {level+1}s.' + (f' All sounds reduced by {reduction}% for {seconds}s; settings unchanged.' if level >= 3 else ''))
    if name == 'appetite_loss':
        amp = 'III' if level == 5 else 'II'
        return (f'Hunger {amp}, {(level+1)*4} с; шанс {chance}%.', f'Hunger {amp}, {(level+1)*4}s; {chance}% chance.')
    if name == 'vomiting':
        amp = 'II' if level >= 4 else 'I'
        return (f'Звук и плавный наклон вперёд за 0,6 с; частицы после наклона. Запрет действий кроме чата/Esc: всего {level+2} с. Hunger {amp}'
                + (' и Weakness I' if level >= 3 else '') + f' на весь срок; шанс {10+i*5}%.',
                f'Sound and smooth forward bend over 0.6s; particles after bending. Action lock except chat/Esc: {level+2}s total. Hunger {amp}'
                + (' and Weakness I' if level >= 3 else '') + f' for the full duration; {10+i*5}% chance.')
    if name == 'muscle_weakness':
        value = [20, 25, 30, 35, 40][i]
        return (f'Weakness II + Slowness II, длительность {value} (единица ещё не подтверждена).',
                f'Weakness II + Slowness II, duration {value} (unit not confirmed yet).')
    if name == 'convulsions':
        return (f'Рывки тела/конечностей и тряска: {level+1} с; шанс {10+i*5}%. Однократный выброс {level+1} целых стаков из занятых слотов хотбара (или сколько есть). Без дополнительного Slowness/блокировки действий.',
                f'Body/limb jerks and camera shake: {level+1}s; {10+i*5}% chance. Drop {level+1} whole occupied hotbar stacks once (or all available). No extra Slowness/action lock.')
    if name == 'coordination_loss':
        seconds = duration*3//2
        return (f'Инверсия обеих осей мыши и W↔S/A↔D на {seconds} с.', f'Both mouse axes and W↔S/A↔D inverted for {seconds}s.')
    if name == 'photophobia':
        return (f'При резком перепаде света: Darkness + Slowness I, длительность {duration}. Порог, КД и шкала Darkness ещё не согласованы.',
                f'On abrupt light change: Darkness + Slowness I, duration {duration}. Threshold, cooldown and Darkness levels still undecided.')
    if name == 'confusion':
        return (f'Блокировка ЛКМ на {60+15*i} с.', f'Left mouse actions disabled for {60+15*i}s.')
    if name == 'bleeding':
        seconds = [4, 4, 5, 5, 6][i]
        hit = [.25, .25, .5, .5, .75][i]
        total = [2, 2, 5, 5, 9][i]
        return (f'При уроне: шанс {10+5*i}% кровотечения на {seconds} с. {hit:g} сердца / 0,5 с; всего {total} до поглощения. Игнорирует броню, защитные зачарования, Resistance и щит; золотые сердца сохраняются. Следы крови.',
                f'On damage: {10+5*i}% bleeding chance for {seconds}s. {hit:g} hearts / 0.5s; total {total} before absorption. Bypasses armor, protection enchantments, Resistance and shield; absorption remains. Blood traces.')
    if name == 'paralysis':
        return (f'Полный стан, Slowness V, запрет прыжка, ЛКМ и ПКМ на {8+2*i} с.',
                f'Full stun, Slowness V; no jumping, left or right mouse actions for {8+2*i}s.')
    if name == 'blindness':
        return (f'Blindness на {10+5*i} с.', f'Blindness for {10+5*i}s.')
    if name == 'unconsciousness':
        chance = [3, 5, 8, 10, 12][i]
        return (f'Плавное падение в лежачую позу за 0,8 с, Darkness I и запрет действий кроме чата/Esc: всего {5*level} с; шанс {chance}%. Урон не будит; падение и утопление сохраняются, транспорт покидается. Не настоящий сон.',
                f'Smooth collapse into a lying pose over 0.8s, Darkness I and action lock except chat/Esc: {5*level}s total; {chance}% chance. Damage does not wake; falling/drowning remain, dismounts vehicles. Not actual sleep.')
    if name == 'respiratory_distress':
        damage = [.5, .5, 1, 1, 1.5][i]
        zone = [32, 28, 24, 20, 16][i]
        return (f'Дыхание: {4+2*i} попаданий, зона {zone}%, скорость ×1,815 исходной (×1,5 предыдущей); непрерывные отскоки. Промах: {damage:g} сердца через броню. Пробел вне зоны учитывается с начала прохода, один результат за проход. Прыжок и спринт отключены, GUI/стан — пауза.',
                f'Breathing: {4+2*i} hits, {zone}% zone, speed ×1.815 original (×1.5 previous); continuous bounces. Miss: {damage:g} hearts bypassing armor. Out-of-zone presses count from pass start, one result per pass. Jump and sprint disabled; GUI/stun pauses.')
    if name == 'organ_failure':
        target_level = ['I', 'I', 'II', 'III', 'IV'][i]
        return (f'Случайный симптом уровня {target_level} на {level+3} с, кроме кашля и самой недостаточности. Показывается иконка недостаточности.',
                f'Random symptom level {target_level} for {level+3}s, excluding cough and organ failure itself. Displays the organ failure icon.')
    if name == 'neurological_syndrome':
        return (f'Перемешивание инвентаря; однократный выброс {level+1} занятых слотов хотбара целыми стаками (или сколько есть). Тряска, Slowness III + Mining Fatigue II: {10+5*i} с.',
                f'Shuffle inventory; drop whole stacks once from {level+1} occupied hotbar slots (or all available). Shake, Slowness III + Mining Fatigue II: {10+5*i}s.')
    if name == 'critical_exhaustion':
        damage = [.25, .5, .5, .75, 1][i]
        total = [2.5, 5, 5, 7.5, 10][i]
        return (f'Приступ и Hunger II: 5 с. {damage:g} сердца / 0,5 с; всего {total:g} до защиты. Обход брони не утверждён.',
                f'Attack and Hunger II: 5s. {damage:g} hearts / 0.5s; total {total:g} before defenses. Armor bypass not approved.')
    raise ValueError(name)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--only', nargs='+', choices=[row[0] for row in SYMPTOMS])
    selected = parser.parse_args().only
    for language, idx in [('ru_ru', 0), ('en_us', 1)]:
        path = ASSETS / 'lang' / (language + '.json')
        words = json.loads(path.read_text(encoding='utf-8-sig'))
        words['subtitles.cbc_gc.symptom_vomiting'] = ('Приступ рвоты', 'Retching')[idx]
        words.pop('tooltip.cbc_gc.symptom.recipe', None)
        common = {
            'subtitles.cbc_gc.symptom_vomiting': ('Приступ рвоты', 'Retching')[idx],
            'symptom.cbc_gc.severity.light': ('Лёгкий симптом', 'Light symptom')[idx],
            'symptom.cbc_gc.severity.medium': ('Средний симптом', 'Medium symptom')[idx],
            'symptom.cbc_gc.severity.heavy': ('Тяжёлый симптом', 'Heavy symptom')[idx],
            'tooltip.cbc_gc.symptom.analysis': ('Анализ крови: нуклеотиды от уровня %s. Тяжесть не равна уровню модуля.',
                                               'Blood analysis: nucleotide tier %s or higher. Severity is not the module level.')[idx],
            'tooltip.cbc_gc.analysis.tier.1': ('Анализ крови: лёгкие симптомы.', 'Blood analysis: light symptoms.')[idx],
            'tooltip.cbc_gc.analysis.tier.2': ('Анализ крови: лёгкие и более редкие средние симптомы.',
                                             'Blood analysis: light and rarer medium symptoms.')[idx],
            'tooltip.cbc_gc.analysis.tier.3': ('Анализ крови: лёгкие, более редкие средние и самые редкие тяжёлые симптомы.',
                                             'Blood analysis: light, rarer medium and rarest heavy symptoms.')[idx],
            'tooltip.cbc_gc.symptom.pending': ('План эффекта. Предмет и сборка работают; живые приступы ещё не подключены.',
                                              'Planned effect. Item and assembly work; live symptom attacks are not connected yet.')[idx],
            'tooltip.cbc_gc.module.crafted': ('Происхождение: крафт', 'Origin: crafting')[idx],
            'screen.cbc_gc.bio_workbench.scroll': ('%s–%s / %s · прокрутка колёсиком', '%s–%s / %s · mouse wheel to scroll')[idx],
        }
        if not selected:
            words.update(common)
        for name, _, ru, en in SYMPTOMS:
            if selected and name not in selected:
                continue
            words['module.cbc_gc.' + name] = (ru, en)[idx]
            words['tooltip.cbc_gc.module.' + name] = descriptions(name, 1)[idx]
            for level in range(1, 6):
                words[f'tooltip.cbc_gc.symptom.{name}.{level}'] = descriptions(name, level)[idx]
        # Preserve surrounding files' indentation convention and unrelated keys/values.
        path.write_text(json.dumps(words, ensure_ascii=False, indent=4) + '\n', encoding='utf-8')
    print(f'Updated {len(selected) if selected else len(SYMPTOMS)} symptom descriptions at I–V per language; no recipes.')


if __name__ == '__main__':
    main()
