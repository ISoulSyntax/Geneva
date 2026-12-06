"""Static consistency checks; gameplay checks live in CbcGcSymptomModuleGameTests."""
import hashlib
import json
import re
import struct
from generate_bio_icons import ROOT, ASSETS, MODULES
from generate_symptom_modules import SYMPTOMS
from generate_progression_modules import MODULES as PROGRESSION


def main():
    java = ROOT / 'src/main/java/net/mcreator/cbcgc'
    catalogue = re.findall(r'new Module\("([^"]+)"', (java / 'bio/CbcGcPathogenModules.java').read_text(encoding='utf-8'))
    assert catalogue == MODULES and len(catalogue) == 48
    symptoms = dict(re.findall(r'new Symptom\("([^"]+)", Severity\.(\w+)\)',
                               (java / 'bio/CbcGcSymptomModules.java').read_text(encoding='utf-8')))
    assert len(symptoms) == 23
    for name, tier, *_ in SYMPTOMS:
        assert symptoms[name] == ('LIGHT', 'MEDIUM', 'HEAVY')[tier-1]
    overrides = json.loads((ASSETS / 'models/item/pathogen_module.json').read_text())['overrides']
    assert len(overrides) == len(MODULES)
    hashes = set()
    for i, name in enumerate(MODULES):
        assert overrides[i] == {'predicate': {'cbc_gc:module_icon': i+1}, 'model': 'cbc_gc:item/module_' + name}
        model = json.loads((ASSETS / 'models/item' / ('module_' + name + '.json')).read_text())
        assert model['textures']['layer0'] == 'cbc_gc:item/module_' + name
        png = (ASSETS / 'textures/item' / ('module_' + name + '.png')).read_bytes()
        assert struct.unpack('>II', png[16:24]) == (32, 32)
        hashes.add(hashlib.sha256(png).hexdigest())
    assert len(hashes) == 48, 'all module icons must be distinct, not invalid placeholders'
    assert catalogue[35:47] == [row[0] for row in PROGRESSION if row[0] != 'antiseptic_resistance']
    assert catalogue[47] == 'livestock_transmission'
    assert not {'chemical_resistance', 'radiation_resistance', 'temperature_resistance', 'antigenic_drift'} & set(catalogue)
    for language in ('ru_ru', 'en_us'):
        words = json.loads((ASSETS / 'lang' / (language + '.json')).read_text(encoding='utf-8-sig'))
        for name, *_ in SYMPTOMS:
            assert words['module.cbc_gc.' + name]
            for level in range(1, 6):
                assert words[f'tooltip.cbc_gc.symptom.{name}.{level}']
        assert words['module.cbc_gc.bleeding'] == ('Тонкая кожа' if language == 'ru_ru' else 'Thin skin')
        assert 'tooltip.cbc_gc.symptom.recipe' not in words
        assert words['tooltip.cbc_gc.symptom.analysis']
        assert words['module.cbc_gc.livestock_transmission']
        assert words['tooltip.cbc_gc.module.livestock_transmission']
        for tier in range(1,4):
            assert words[f'tooltip.cbc_gc.analysis.tier.{tier}']
        for name, *_ in PROGRESSION:
            assert words['module.cbc_gc.' + name]
            for level in range(1,6):
                assert words[f'tooltip.cbc_gc.progression.{name}.{level}']
    data = ROOT / 'src/main/resources/data/cbc_gc'
    for name, *_ in SYMPTOMS + PROGRESSION:
        assert not (data / 'recipe/bio' / ('module_' + name + '.json')).exists()
        assert not (data / 'advancement/recipes/bio' / ('module_' + name + '.json')).exists()
    seen = {}
    for path in (data / 'recipe').rglob('*.json'):
        recipe = json.loads(path.read_text(encoding='utf-8-sig'))
        assert recipe.get('result',{}).get('id') != 'cbc_gc:pathogen_module', f'module crafting must be absent: {path}'
        if recipe['type'] == 'minecraft:crafting_shapeless':
            signature = tuple(sorted(json.dumps(i, sort_keys=True) for i in recipe['ingredients']))
            assert signature not in seen, f'recipe collision: {path} and {seen.get(signature)}'
            seen[signature] = path
    assert len(list((data / 'recipe/bio').glob('*.json'))) == 30
    print('Validated: 48 unique 32px icons and current predicates, no module recipes or obsolete unlocks, '
          '115 symptom + 65 progression level descriptions in each language, no shapeless recipe collisions across the mod.')


if __name__ == '__main__':
    main()
