"""All texts of the mod in English and Russian."""

# id: (English, Russian)
T = {}

def add(key, en, ru):
    T[key] = (en, ru)

def item(i, en, ru):
    add("item.warfare." + i, en, ru)

for i, n in {"glock17": "Glock 17", "deagle": "Desert Eagle", "uzi": "Uzi", "mp5": "MP5", "p90": "P90", "ak74": "AK-74",
             "m4a1": "M4A1", "aug": "Steyr AUG", "scar": "SCAR-H", "m249": "M249", "m870": "Remington 870",
             "aa12": "AA-12", "svd": "SVD", "awp": "AWP", "m82": "Barrett M82", "rpg7": "RPG-7", "m32": "M32"}.items():
    ru = {"svd": "СВД", "rpg7": "РПГ-7", "ak74": "АК-74"}.get(i, n)
    item(i, n, ru)
    add("item.warfare.blueprint_" + i, "Blueprint: " + n, "Чертёж: " + ru)

item("blueprint_explosives", "Blueprint: Explosives", "Чертёж: Взрывчатка")
item("blueprint_helmets", "Blueprint: Helmets", "Чертёж: Шлемы")
item("blueprint_armor", "Blueprint: Body Armor", "Чертёж: Броня")
item("blueprint_uniform", "Blueprint: Uniform", "Чертёж: Форма")
item("ammo_9mm", "9x19 mm Rounds", "Патроны 9x19 мм")
item("ammo_50ae", ".50 AE Rounds", "Патроны .50 AE")
item("ammo_556", "5.56x45 mm Rounds", "Патроны 5,56x45 мм")
item("ammo_762x39", "7.62x39 mm Rounds", "Патроны 7,62x39 мм")
item("ammo_762x51", "7.62x51 mm Rounds", "Патроны 7,62x51 мм")
item("ammo_12g", "12 Gauge Shells", "Дробь 12 калибра")
item("ammo_338", ".338 Lapua Rounds", "Патроны .338 Lapua")
item("ammo_50bmg", ".50 BMG Rounds", "Патроны .50 BMG")
item("ammo_rocket", "PG-7 Rocket", "Граната ПГ-7")
item("ammo_40mm", "40 mm Grenade", "Граната 40 мм")
item("frag_grenade", "Frag Grenade", "Осколочная граната")
item("smoke_grenade", "Smoke Grenade", "Дымовая граната")
item("molotov", "Molotov Cocktail", "Коктейль Молотова")
item("tripwire_kit", "Tripwire Kit", "Растяжка")
item("combat_helmet", "Combat Helmet", "Боевая каска")
item("assault_helmet", "Assault Helmet", "Штурмовой шлем")
item("nvg_helmet", "Night Vision Helmet", "Шлем с ПНВ")
item("gas_mask", "Gas Mask", "Противогаз")
item("plate_carrier", "Plate Carrier", "Бронежилет")
item("juggernaut_vest", "Juggernaut Armor", "Тяжёлая броня сапёра")
item("ghillie_cloak", "Ghillie Suit", "Маскхалат")
item("camo_pants", "Camo Pants", "Камуфляжные штаны")
item("tactical_boots", "Tactical Boots", "Тактические берцы")

for side, en_s, ru_s in (("ally", "Allied", "Союзный"), ("enemy", "Enemy", "Вражеский")):
    for role, en_r, ru_r in (("rifleman", "Rifleman", "стрелок"), ("assault", "Assault Trooper", "штурмовик"),
                             ("gunner", "Machine Gunner", "пулемётчик"), ("sniper", "Sniper", "снайпер")):
        add("entity.warfare.%s_%s" % (side, role), "%s %s" % (en_s, en_r), "%s %s" % (ru_s, ru_r))
        item("%s_%s_spawn_egg" % (side, role), "%s %s Spawn Egg" % (en_s, en_r), "Яйцо призыва: %s %s" % (ru_s.lower(), ru_r))

add("entity.warfare.frag_grenade", "Frag Grenade", "Осколочная граната")
add("entity.warfare.smoke_grenade", "Smoke Grenade", "Дымовая граната")
add("entity.warfare.molotov", "Molotov Cocktail", "Коктейль Молотова")
add("entity.warfare.rocket", "Rocket", "Реактивная граната")
add("entity.warfare.shell_40mm", "40 mm Grenade", "Граната 40 мм")
add("entity.warfare.tripwire", "Tripwire", "Растяжка")

add("itemGroup.warfare", "Warfare", "Warfare: военный мод")
add("key.category.warfare.warfare", "Warfare", "Warfare: военный мод")
add("key.warfare.reload", "Reload", "Перезарядка")
add("key.warfare.night_vision", "Toggle night vision", "Включить ПНВ")

add("hud.warfare.ammo", "Ammo: %s/%s  |  spare: %s", "Патроны: %s/%s  |  запас: %s")
add("hint.warfare.gun.auto", "[%s] hold - automatic fire", "[%s] держать — огонь очередями")
add("hint.warfare.gun.semi", "[%s] - fire", "[%s] — выстрел")
add("hint.warfare.gun.aim", "[%s] hold - aim", "[%s] держать — прицелиться")
add("hint.warfare.gun.reload", "[%s] - reload", "[%s] — перезарядить")
add("hint.warfare.gun.ammo", "Uses: %s", "Нужны: %s")
add("hint.warfare.ammo", "Reload a gun to use these", "Тратятся при перезарядке оружия")
add("hint.warfare.spawn_egg", "[%s] on a block - spawn", "[%s] по блоку — призвать")
add("hint.warfare.blueprint.1", "Right click - see the recipes", "ПКМ — посмотреть рецепты")
add("hint.warfare.blueprint.2", "Put it in the crafting grid; it is not used up", "Кладётся в верстак и не расходуется")
add("hint.warfare.tripwire.1", "[%s] two blocks - stretch the wire", "[%s] по двум блокам — натянуть нить")
add("hint.warfare.tripwire.2", "[%s]: move point / disarm", "[%s]: новая точка / обезвредить")
add("hint.warfare.tripwire.length", "Length %s - string needed: %s", "Длина %s — нужно нитей: %s")

def two(i, en1, en2, ru1, ru2):
    add("hint.warfare.%s.1" % i, en1, ru1)
    add("hint.warfare.%s.2" % i, en2, ru2)

# %1$s = use key, %2$s = sneak key, %3$s = night vision key
two("frag_grenade", "[%1$s] - throw, with [%2$s] - short lob", "Explodes after 3.5 s",
    "[%1$s] — бросить, с [%2$s] — навесом рядом", "Взрыв через 3,5 секунды")
two("smoke_grenade", "[%1$s] - throw", "Smoke hides you from soldiers for 20 s",
    "[%1$s] — бросить", "Дым на 20 с скрывает от солдат")
two("molotov", "[%1$s] - throw", "Breaks on impact and sets fire", "[%1$s] — бросить", "Разбивается и поджигает всё вокруг")
two("combat_helmet", "[%1$s] - put on", "No extra headshot damage", "[%1$s] — надеть", "Убирает добавочный урон в голову")
two("assault_helmet", "[%1$s] - put on", "Headshots do 25% less damage", "[%1$s] — надеть", "Пули в голову слабее на 25%%")
two("nvg_helmet", "[%1$s] - put on, [%3$s] - night vision", "Protects from headshots",
    "[%1$s] — надеть, [%3$s] — вкл/выкл ПНВ", "Защищает голову от хедшотов")
two("gas_mask", "[%1$s] - put on", "No poison and nausea", "[%1$s] — надеть", "Защита от яда и тошноты")
two("plate_carrier", "[%1$s] - put on", "Bullets -30%, blasts -25%", "[%1$s] — надеть", "Урон от пуль -30%%, взрывов -25%%")
two("juggernaut_vest", "[%1$s] - put on", "Bullets -50%, blasts -60%, slower", "[%1$s] — надеть",
    "Пули -50%%, взрывы -60%%, но медленнее")
two("ghillie_cloak", "[%1$s] - put on", "Sneak with [%2$s]: soldiers see you only up close", "[%1$s] — надеть",
    "Крадитесь [%2$s]: вас видят только вблизи")
two("camo_pants", "[%1$s] - put on", "Move much faster while sneaking", "[%1$s] — надеть", "Быстрее передвижение крадучись")
two("tactical_boots", "[%1$s] - put on", "Half fall damage, a bit faster", "[%1$s] — надеть", "Урон от падения вдвое меньше, бег быстрее")

add("tooltip.warfare.blueprint", "Right click to see the recipes", "ПКМ — посмотреть рецепты")
add("blueprint.warfare.reusable", "The blueprint is not used up", "Чертёж не расходуется при крафте")
add("screen.warfare.blueprint", "Hover over an item to see its name", "Наведите на предмет, чтобы увидеть название")

add("message.warfare.no_ammo", "No ammo: %s", "Нет боеприпасов: %s")
add("message.warfare.tripwire.anchored", "Grenade fixed. Now click the other end of the wire", "Граната закреплена. Кликните там, где будет конец нити")
add("message.warfare.tripwire.length", "The wire must be %s to %s blocks long", "Длина нити должна быть от %s до %s блоков")
add("message.warfare.tripwire.blocked", "Something is in the way of the wire", "Нить во что-то упирается")
add("message.warfare.tripwire.string", "Not enough string: need %s, have %s", "Не хватает нитей: нужно %s, есть %s")
add("message.warfare.tripwire.armed", "Tripwire set, string used: %s. It arms in 2 s", "Растяжка стоит, нитей: %s. Взведётся через 2 с")
add("message.warfare.tripwire.reset", "Point cleared", "Точка сброшена")

add("death.attack.warfare.bullet", "%1$s was shot by %2$s", "%1$s застрелен: %2$s")
add("death.attack.warfare.shrapnel", "%1$s was torn apart by a blast (%2$s)", "%1$s погиб от осколков (%2$s)")
add("subtitles.warfare.shot", "Gunshot", "Выстрел")
add("subtitles.warfare.explosive", "Grenade", "Граната")
add("subtitles.warfare.gear", "Weapon handling", "Лязг оружия")

def write(assets, dump):
    for i, code in enumerate(("en_us", "ru_ru")):
        dump({k: v[i] for k, v in T.items()}, assets, "lang/%s.json" % code)
