"""Bilingual blood-tube workflow labels. No new recipes or loot pools."""
import json
from generate_bio_icons import ASSETS

TEXTS = {
    'item.cbc_gc.syringe.pathogen': ('Шприц с образцом патогена', 'Syringe with pathogen sample'),
    'item.cbc_gc.test_tube.blood': ('Пробирка с образцом крови', 'Tube with blood sample'),
    'tooltip.cbc_gc.test_tube.blood': (
        'Образец для анализатора крови. ПКМ с пустым шприцем в другой руке — перелить обратно. Shift+ПКМ по блоку — слить; это НЕ стерилизует пробирку.',
        'Sample for the blood analyzer. Right-click with an empty syringe in the other hand to transfer back. Shift-right-click a block to empty; this does NOT sterilize the tube.'),
    'tooltip.cbc_gc.equipment_antiseptic': (
        'Для оборудования, не для кожи. ПКМ с пустым шприцем или пробиркой в другой руке — обработать за один флакон. Содержимое не обрабатывается.',
        'Equipment only, not skin. Right-click with an empty syringe or tube in the other hand to treat it, consuming one bottle. Contents cannot be treated.'),
    'message.cbc_gc.analyzer.sample': ('Вставьте модуль или пробирку с кровью враждебного моба.', 'Insert a module or a tube of hostile mob blood.'),
    'screen.cbc_gc.analyzer.inputs': ('Проба + нуклеотиды ×%s →', 'Sample + nucleotides ×%s →'),
    'screen.cbc_gc.analyzer.hint': ('Выходы: модуль и пустая пробирка', 'Outputs: module and empty tube'),
    'tooltip.cbc_gc.syringe.sealed': ('Образец сохранён. ПКМ с пустой пробиркой в другой руке — перелить для анализа.',
                                      'Sample preserved. Right-click with an empty tube in the other hand to transfer for analysis.'),
    'message.cbc_gc.syringe.filled': ('Шприц уже заполнен.', 'The syringe is already filled.'),
    'message.cbc_gc.bio_workbench.empty_tube': ('Нужна пустая пробирка.', 'Requires an empty tube.'),
}

for index, lang in enumerate(('ru_ru', 'en_us')):
    path = ASSETS/'lang'/f'{lang}.json'
    words = json.loads(path.read_text(encoding='utf-8-sig'))
    for key in ('tooltip.cbc_gc.syringe.dirty','tooltip.cbc_gc.test_tube.dirty'):
        words.pop(key,None)
    words.update({key: pair[index] for key, pair in TEXTS.items()})
    path.write_text(json.dumps(words, ensure_ascii=False, indent=4)+'\n', encoding='utf-8')
print('Updated syringe names, blood-tube/residue instructions and analyzer workflow in ru/en.')
