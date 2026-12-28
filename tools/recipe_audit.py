"""Exact amortized vanilla-input costs; blueprints are reusable, not consumed."""
from collections import Counter
from fractions import Fraction
import argparse
import json
import re
from pathlib import Path
import subprocess
import types

import gen_craft
import gen_ores

ROOT = Path(__file__).resolve().parents[1]


def ingredients(recipe):
    if 'items' in recipe:
        return recipe['items']
    return [recipe['keys'][c] for row in recipe['rows'] for c in row if c != ' ']


def raw_cost(name, recipes=None, trail=()):
    recipes = recipes if recipes is not None else gen_craft.all_recipes()
    if name.startswith('warfare:blueprint_'):
        return Counter()
    if name.startswith('warfare:'):
        name = name.split(':', 1)[1]
    if name in gen_ores.MATERIALS and name not in recipes or name == 'raw_sulfur':
        return Counter({'warfare:' + name: Fraction(1)})  # dug up or out of a furnace
    if name in recipes:
        if name in trail:
            raise ValueError('Recipe cycle: ' + ' -> '.join((*trail, name)))
        _, count, recipe = recipes[name]
        out = Counter()
        for item in ingredients(recipe):
            for key, value in raw_cost(item, recipes, (*trail, name)).items():
                out[key] += value / count
        return out
    if name.startswith('warfare:') or ':' not in name:
        raise ValueError('Unknown component: ' + name)
    # Vanilla nugget conversions are lossless; planks, glass, coal, etc. are
    # terminal vanilla inputs, not estimates of mining effort or furnace fuel.
    if name in ('minecraft:iron_nugget', 'minecraft:gold_nugget'):
        return Counter({name.replace('_nugget', '_ingot'): Fraction(1, 9)})
    return Counter({name: Fraction(1)})


def baseline(ref):
    module = types.ModuleType('baseline_craft')
    source = subprocess.check_output(['git', 'show', ref + ':tools/gen_craft.py'], cwd=ROOT, text=True)
    exec(compile(source, 'baseline_gen_craft.py', 'exec'), module.__dict__)
    return module.all_recipes()


def fmt(value):
    return str(value) if value.denominator == 1 else f'{float(value):.3f}'


def report(ref):
    old, new = baseline(ref), gen_craft.all_recipes()
    targets = list(gen_craft.GUN_PARTS) + list(gen_craft.ATTACHMENT_PARTS)
    lines = ['# Рецепты: До / После', '', f'База: `{ref}`. Все 17 пушек и 27 обвесов; обычный верстак 3×3.',
             '', 'Стоимость на один предмет с полным раскрытием компонентов и выходов партий. Дроби — амортизированная цена: для первого предмета нужны целые партии; остатки остаются игроку. Железные/золотые самородки пересчитаны в слитки (1/9). Уголь/древесный уголь, глина, стекло, доски и прочие ванильные ингредиенты считаются входным сырьём; топливо печей, добыча и труд не оценены. Чертежи не расходуются, их поиск не входит в стоимость. Встроенные прицелы требуют также чертёж соответствующего обвеса при его предварительном изготовлении.',
             '', '## Стоимость каждого предмета', '', '| Предмет | Железо до → после | Медь до → после | Уголь до → после | Глина до → после | Стекло до → после | Прочее до → после |', '|---|---:|---:|---:|---:|---:|---|']
    main = ['minecraft:iron_ingot', 'minecraft:copper_ingot', '#minecraft:coals', 'minecraft:clay_ball', 'minecraft:glass']
    data = {}
    for name in targets:
        a, b = raw_cost(name, old), raw_cost(name, new)
        data[name] = {'before': {k:str(v) for k,v in sorted(a.items())}, 'after': {k:str(v) for k,v in sorted(b.items())}}
        cells = [f'{fmt(a[k])} → {fmt(b[k])}' for k in main]
        def rest(cost):
            return ', '.join(f'{k.replace("minecraft:", "")} × {fmt(v)}' for k,v in sorted(cost.items()) if k not in main) or '—'
        lines.append('| ' + name + ' | ' + ' | '.join(cells) + f' | {rest(a)} → {rest(b)} |')
    lines += ['', '## Сопоставление с мощностью оружия', '',
              'Параметры не меняются этим PR. Темп — теоретический предел по задержке, без перезарядок и затворного цикла; для неавтоматического оружия это не гарантированный темп игрока. Урон дробовика указан за все дробины при полном попадании. Для гранатомётов прямой урон 0 не отражает взрыв.', '',
              '| Оружие | Урон за выстрел | Предел выстрелов/мин | Дальность | Магазин | Железо после |',
              '|---|---:|---:|---:|---:|---:|']
    spec = (ROOT / 'src/main/java/dev/warfare/item/GunSpec.java').read_text()
    for row in spec.splitlines():
        match = re.match(r'\s*[A-Z0-9_]+\("([a-z0-9_]+)", (.*)\)[,;]', row)
        if not match:
            continue
        name, rest = match.groups()
        fields = rest.split(', ')
        capacity, damage, pellets, delay, distance = fields[1], float(fields[2].rstrip('f')), int(fields[3]), float(fields[4].rstrip('f')), fields[11]
        lines.append(f'| {name} | {damage * pellets:g} | {1200 / delay:.0f} | {distance} | {capacity} | {fmt(raw_cost(name, new)["minecraft:iron_ingot"])} |')
    lines += ['', '## Логика баланса', '',
              '- Glock остаётся стартовым пистолетом; Deagle получает усиление сталью вместо декоративного золота. Автоматический Uzi требует более дорогой винтовочный затвор.',
              '- P90: коллиматор и дополнительная пружина для магазина на 50 патронов. AUG и SVD: полноценный ACOG вместо голой линзы. AWP/M82: полноценный снайперский прицел и алмазная точная обработка; M82 дополнительно требует тяжёлый приклад и коробчатый магазин.',
              '- SCAR: усиленная ствольная коробка. M249: две ствольные заготовки для тяжёлого сменного ствола, магазин на 100 патронов. AA12: тяжёлый затвор для автоматической стрельбы; дороже помпового M870.',
              '- RPG и M32: две трубные заготовки вместо одной; M32 дополнительно требует тяжёлую коробку и барабан. Это повышает цену взрывного оружия, не меняя боеприпасы.',
              '- Зелёный лазер с лучшим снижением разброса требует двойную электронику и оптику; синий — полимерный лёгкий корпус за бонус скорости прицеливания. Остальные 25 рецептов обвесов сохранены: у них уже разные функциональные комбинации и разумная прогрессия.',
              '- Баланс не равен сортировке только по урону в секунду: дальность, точность, магазин, перезарядка, отдача и цена боеприпасов дают разные роли. Внутри прямых ступеней роста проверяется увеличение раскрытой стоимости железа; для магазинов — меди; для лазеров — электроники.',
              '', '## Совместимость', '', 'ID предметов/чертежей и выходы рецептов не изменены, регистрация и механики оружия не затронуты. Сохранённые предметы и миры не требуют миграции. Меняется только стоимость нового крафта и страницы существующих чертежей.']
    return '\n'.join(lines) + '\n', data


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--base', default='7b1e9f2')
    parser.add_argument('--out', default='docs/recipes-before-after-ru.md')
    args = parser.parse_args()
    text, data = report(args.base)
    dest = ROOT / args.out
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_text(text)
    dest.with_suffix('.json').write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n')
    print(text)
