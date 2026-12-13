"""Original PPE/tool icons, preliminary gameplay recipes, tags and bilingual route texts."""
import json
from generate_bio_icons import ROOT, ASSETS
from generate_equipment_sprites import equipment, cartridges


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=4)+'\n', encoding='utf-8')


def main():
    equipment()
    cartridges()
    for name in ('filter_biological', 'equipment_antiseptic'):
        write(ASSETS/'models/item'/f'{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'cbc_gc:item/{name}'}})
    data = ROOT/'src/main/resources/data'
    write(data/'cbc_gc/recipe/medical_mask_craft.json', {'type': 'minecraft:crafting_shaped', 'pattern': ['SPS','PWP'],
          'key': {'S': {'item': 'minecraft:string'}, 'P': {'item': 'minecraft:paper'}, 'W': {'tag': 'minecraft:wool'}},
          'result': {'id': 'cbc_gc:medical_mask', 'count': 1}})
    write(data/'cbc_gc/recipe/filter_biological_craft.json', {'type': 'minecraft:crafting_shaped', 'pattern': ['APA','PCP'],
          'key': {'A': {'item': 'cbc_gc:aluminum_ingot'}, 'P': {'item': 'minecraft:paper'}, 'C': {'item': 'minecraft:charcoal'}},
          'result': {'id': 'cbc_gc:filter_biological', 'count': 1}})
    write(data/'cbc_gc/recipe/equipment_antiseptic_craft.json', {'type': 'minecraft:crafting_shapeless',
          'ingredients': [{'item': 'cbc_gc:detergent_bucket'}, {'item': 'minecraft:glass_bottle'}, {'item': 'minecraft:paper'}],
          'result': {'id': 'cbc_gc:equipment_antiseptic', 'count': 1}})
    allowed = ['#minecraft:axes', '#minecraft:pickaxes', '#minecraft:shovels', '#minecraft:hoes', '#minecraft:swords',
               '#minecraft:wool', 'minecraft:paper', 'minecraft:leather',
               {'id': '#c:tools', 'required': False}, {'id': '#c:weapons', 'required': False}]
    for name, values in [('contaminable_items', allowed), ('non_contaminable_items', []), ('contaminable_food', []),
                         ('contaminable_equipment', [{'id': '#c:armors', 'required': False}])]:
        write(data/'cbc_gc/tags/item'/f'{name}.json', {'replace': False, 'values': values})
    write(data/'curios/tags/item/head.json', {'replace': False, 'values': ['cbc_gc:medical_mask']})
    base = {
        'item.cbc_gc.medical_mask': ('Медицинская маска', 'Medical mask'),
        'item.cbc_gc.filter_biological': ('Биологический фильтр', 'Biological filter'),
        'item.cbc_gc.equipment_antiseptic': ('Антисептик для оборудования', 'Equipment antiseptic'),
        'filter_group.cbc_gc.biological': ('биологические аэрозоли (не химические газы)', 'biological aerosols (not chemical gases)'),
        'tooltip.cbc_gc.medical_mask': ('Воздушный шанс заражения вдвое ниже. Ресурс: 3 минуты постоянной носки. Не складывается с биофильтром; не химическая защита.',
                                       'Halves airborne infection chance. Lasts 3 minutes of continuous wear. Does not stack with a biofilter; not chemical protection.'),
        'tooltip.cbc_gc.equipment_antiseptic': ('Для оборудования, не для кожи. ПКМ с пустым шприцем или пробиркой в другой руке — обработать за один флакон. Содержимое не обрабатывается.',
                                               'Equipment only, not skin. Right-click with an empty syringe or tube in the other hand to treat it, consuming one bottle. Contents cannot be treated.'),
        'tooltip.cbc_gc.syringe.pathogens': ('ПКМ с пробиркой в другой руке: перелить кровь/патоген между шприцем и пустой пробиркой. Полный: ПКМ по цели / Shift+ПКМ по себе — инъекция с шансом заражения 95%. Shift+ПКМ по блоку — слить без стерилизации.',
                                            'Right-click with a tube in the other hand to transfer blood/pathogen between the syringe and an empty tube. Filled: right-click a target / shift-right-click yourself to inject, with 95% infection chance. Shift-right-click a block to empty without sterilizing.'),
        'message.cbc_gc.syringe.injected': ('Инъекция выполнена; содержимое израсходовано.', 'Injection completed; contents consumed.'),
        'tooltip.cbc_gc.module.livestock_transmission': ('Курицы/овцы/коровы передают штамм стаду и игрокам: воздух 3 блока и контакт; шансы 5–25%, КД 30/15с. Биозащита учитывается.',
                                                        'Chickens/sheep/cows transmit to livestock and players: 3-block air and collision contact; 5–25%, 30/15s cooldowns. Biological protection applies.'),
    }
    for language, index in [('ru_ru', 0), ('en_us', 1)]:
        path = ASSETS/'lang'/f'{language}.json'; words = json.loads(path.read_text(encoding='utf-8-sig'))
        words.update({key: value[index] for key, value in base.items()})
        for route in ('air', 'contact', 'object', 'water', 'blood'):
            for level in range(1, 6):
                if route == 'blood':
                    text = (f'Грязная игла: {40+10*level}%; ближний бой по заражённому и брызги кровотечения до 3 блоков: {8*level}% при каждом событии. Щит исключает передачу. Прямая инъекция патогена: 95% даже без этого модуля.',
                            f'Dirty needle: {40+10*level}%; melee against an infected target and bleeding splashes within 3 blocks: {8*level}% per event. Shield blocks exclude transmission. Direct pathogen injection: 95% even without this module.')
                else:
                    radius = 4 + max(0, level - 3)
                    chance = 5 + 10 * level if route == 'air' else 5 * level
                    cooldown = 15 if route == 'air' else 30
                    detail = {'air': (f'Носитель/биооблако, радиус по умолчанию {radius} блока; стены блокируют.', f'Carrier/bioaerosol, default radius {radius} blocks; walls block transmission.'),
                              'contact': ('Нужно пересечение хитбоксов, не просто близость.', 'Requires intersecting hitboxes, not proximity.'),
                              'object': ('Подходящие вещи в руках/при использовании и броня; не еда и не сосуды. Срок зависит от корпуса, максимум 168ч.', 'Eligible held/used items and armor; not food or fluid containers. Chassis-dependent lifetime, capped at 168h.'),
                              'water': (f'Только загрязнённая соединённая вода; срок {level} реальных ч, до 256 блоков на очаг.', f'Contaminated connected water only; lasts {level} real hours, up to 256 blocks per focus.')}[route][index]
                    text = (f'{detail} Доза +10/с, распад 1/с, порог 100; шанс {chance}%, КД {cooldown}с/маршрут и 15с/штамм.',
                            f'{detail} Dose +10/s, decay 1/s, threshold 100; {chance}% chance, {cooldown}s route / 15s strain cooldown.')[index]
                    text = (text, text)
                key = f'tooltip.cbc_gc.route.{route}_transmission.{level}'; words[key] = text[index]
                if level == 1: words[f'tooltip.cbc_gc.module.{route}_transmission'] = text[index]
        write(path, words)
    print('Generated three original 32px icons, preliminary recipes, safe tags and bilingual route descriptions.')


if __name__ == '__main__':
    main()
