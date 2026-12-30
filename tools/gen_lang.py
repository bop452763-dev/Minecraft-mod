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
add("hint.warfare.tripwire.2", "[%s]: move point / take down your own", "[%s]: новая точка / снять свою")
add("hint.warfare.tripwire.length", "Length %s - string needed: %s", "Длина %s — нужно нитей: %s")

def two(i, en1, en2, ru1, ru2):
    add("hint.warfare.%s.1" % i, en1, ru1)
    add("hint.warfare.%s.2" % i, en2, ru2)

# %1$s = use key, %2$s = sneak key, %3$s = night vision key
two("frag_grenade", "[%1$s] - throw, with [%2$s] - short lob", "Explodes after 3.5 s",
    "[%1$s] — бросить, с [%2$s] — навесом рядом", "Взрыв через 3,5 секунды")
two("smoke_grenade", "[%1$s] - throw", "A 60 s smoke screen that gradually disperses",
    "[%1$s] — бросить", "Дымовая завеса на 60 с с плавным рассеиванием")
two("molotov", "[%1$s] - throw", "Breaks on impact and sets fire", "[%1$s] — бросить", "Разбивается и поджигает всё вокруг")
two("combat_helmet", "[%1$s] - put on", "No extra headshot damage", "[%1$s] — надеть", "Убирает добавочный урон в голову")
two("assault_helmet", "[%1$s] - put on", "Headshots do 25% less damage", "[%1$s] — надеть", "Пули в голову слабее на 25%%")
two("nvg_helmet", "[%1$s] - put on, [%3$s] - night vision", "Protects from headshots",
    "[%1$s] — надеть, [%3$s] — вкл/выкл ПНВ", "Защищает голову от хедшотов")
two("gas_mask", "[%1$s] - put on, [%4$s] - on and off", "Protects from gas, poison and nausea",
    "[%1$s] — надеть, [%4$s] — надеть и снять", "Защита от газа, яда и тошноты")
two("plate_carrier", "[%1$s] - put on", "Bullets -30%, blasts -25%", "[%1$s] — надеть", "Урон от пуль -30%%, взрывов -25%%")
two("juggernaut_vest", "[%1$s] - put on", "Bullets -50%, blasts -60%, slower", "[%1$s] — надеть",
    "Пули -50%%, взрывы -60%%, но медленнее")
two("ghillie_cloak", "[%1$s] - put on", "Sneak with [%2$s]: soldiers see you only up close", "[%1$s] — надеть",
    "Крадитесь [%2$s]: вас видят только вблизи")
two("camo_pants", "[%1$s] - put on", "Move much faster while sneaking", "[%1$s] — надеть", "Быстрее передвижение крадучись")
two("tactical_boots", "[%1$s] - put on", "Half fall damage, a bit faster", "[%1$s] — надеть", "Урон от падения вдвое меньше, бег быстрее")

# ---------------------------------------------------------------- mines, charges, gas

for i, en, ru in (
        ("mine_ap", "Anti-personnel Mine", "Противопехотная мина"),
        ("mine_frag", "Bounding Fragmentation Mine", "Осколочная мина"),
        ("mine_contact", "Contact Mine", "Контактная мина"),
        ("mine_signal", "Signal Mine", "Сигнальная мина"),
        ("mine_gas", "Gas Mine", "Газовая мина"),
        ("c4_charge", "C4 Charge", "Заряд C4"),
        ("detonator", "Detonator", "Пульт подрыва"),
        ("defusal_kit", "Sapper's Kit", "Набор сапёра"),
        ("mine_detector", "Mine Detector", "Миноискатель"),
        ("gas_grenade", "Toxic Gas Grenade", "Газовая граната"),
        ("blueprint_mines", "Blueprint: Mines", "Чертёж: Мины"),
        ("blueprint_sapper", "Blueprint: Sapper's Gear", "Чертёж: Сапёрное дело")):
    item(i, en, ru)
    if not i.startswith("blueprint") and i not in ("detonator", "defusal_kit", "mine_detector"):
        add("entity.warfare.%s" % i, en, ru)

# %1$s = use key, %2$s = sneak key
two("mine_ap", "[%1$s] on the ground - lay it", "Goes off underfoot; its owner can sneak over",
    "[%1$s] по земле — установить", "Срабатывает под ногой; хозяин проходит крадучись")
two("mine_frag", "[%1$s] on the ground - lay it", "Jumps and bursts when someone walks near; creeping is safe",
    "[%1$s] по земле — установить", "Подпрыгивает рядом с идущим; крадущегося не замечает")
two("mine_contact", "[%1$s] on any surface - fix it", "Goes off at a touch",
    "[%1$s] по любой поверхности — закрепить", "Взрывается от прикосновения")
two("mine_signal", "[%1$s] on the ground - lay it", "No harm: a flare marks intruders and warns you",
    "[%1$s] по земле — установить", "Без урона: вспышка помечает чужих и предупреждает вас")
two("mine_gas", "[%1$s] on the ground - lay it", "Lets out poison gas when someone walks near",
    "[%1$s] по земле — установить", "Выпускает ядовитый газ рядом с идущим")
two("c4_charge", "[%1$s] on a surface - stick it, again - state and timer", "Set it off by timer or detonator",
    "[%1$s] по поверхности — прикрепить, ещё раз — состояние и таймер", "Подрыв по таймеру или пультом")
two("detonator", "[%1$s] - set off your charges", "Reaches 128 blocks", "[%1$s] — подорвать свои заряды", "Дальность 128 блоков")
two("defusal_kit", "[%1$s] on a mine, C4 or tripwire - defuse", "Stop the marker in the green zone; two slips set it off",
    "[%1$s] по мине, C4 или растяжке — обезвредить", "Ловите метку в зелёной зоне; две ошибки — взрыв")
two("mine_detector", "Hold it: it beeps near devices", "Near ones are outlined, even through walls",
    "Держите в руке: пищит рядом с устройствами", "Ближние подсвечиваются, даже сквозь стены")
two("gas_grenade", "[%1$s] - throw, with [%2$s] - short lob", "A spreading cloud of poison; wear a gas mask",
    "[%1$s] — бросить, с [%2$s] — навесом рядом", "Растущее облако яда; спасает противогаз")

add("key.warfare.gas_mask", "Put on / take off the gas mask", "Надеть / снять противогаз")
add("hud.warfare.detector.clear", "Detector: nothing nearby", "Миноискатель: рядом чисто")
add("hud.warfare.detector.found", "Signals: %s", "Сигналов: %s")
add("hud.warfare.detector.nearest", "Nearest: %s m, %s", "Ближайший: %s м, %s")
for i, en, ru in (("ahead", "ahead", "впереди"), ("ahead_right", "ahead right", "впереди справа"), ("right", "right", "справа"),
                  ("back_right", "behind right", "сзади справа"), ("back", "behind", "сзади"), ("back_left", "behind left", "сзади слева"),
                  ("left", "left", "слева"), ("ahead_left", "ahead left", "впереди слева")):
    add("hud.warfare.direction." + i, en, ru)

add("screen.warfare.defuse.title", "Defusal", "Разминирование")
add("screen.warfare.defuse.of", "Defusing: %s", "Обезвреживание: %s")
add("screen.warfare.defuse.hint", "[%s] - stop the marker in the green zone", "[%s] — остановите метку в зелёной зоне")
add("screen.warfare.defuse.miss", "Slip! One more sets it off", "Ошибка! Ещё одна — и взрыв")
add("screen.warfare.defuse.done", "Defused!", "Обезврежено!")
add("screen.warfare.defuse.failed", "It went off!", "Сработало!")
add("screen.warfare.defuse.stage", "Step %s of %s  |  slips: %s", "Этап %s из %s  |  ошибок: %s")
add("screen.warfare.defuse.act", "Act", "Действие")
add("screen.warfare.defuse.cancel", "Cancel", "Отмена")
add("screen.warfare.c4.title", "C4 Charge", "Заряд C4")
add("screen.warfare.c4.owner", "Set by: %s", "Установил: %s")
add("screen.warfare.c4.idle", "WAITING FOR A SIGNAL", "ОЖИДАЕТ СИГНАЛА")
add("screen.warfare.c4.running", "COUNTDOWN: %s s", "ОТСЧЁТ: %s с")
add("screen.warfare.c4.timer", "Timer %s s", "Таймер %s с")
add("screen.warfare.c4.stop", "Stop timer", "Стоп таймер")
add("screen.warfare.c4.take", "Take back", "Забрать")
add("screen.warfare.c4.close", "Close", "Закрыть")
add("screen.warfare.c4.foreign", "Not your charge", "Чужой заряд")
add("screen.warfare.c4.foreign2", "Use the sapper's kit on it", "Обезвредьте набором сапёра")

add("message.warfare.mine.placed", "Mine laid. It arms in 3 s", "Мина установлена. Взведётся через 3 с")
add("message.warfare.mine.floor", "This mine can only lie on the ground", "Эту мину можно ставить только на землю")
add("message.warfare.mine.taken", "There is a device here already", "Здесь уже что-то установлено")
add("message.warfare.mine.signal", "A signal mine went off, %s blocks away", "Сработала сигнальная мина, расстояние %s")
add("message.warfare.c4.placed", "Charge set. Use it again for the timer", "Заряд установлен. Нажмите по нему ещё раз для таймера")
add("message.warfare.detonator.none", "No charges of yours in range", "Рядом нет ваших зарядов")
add("message.warfare.detonator.fired", "Charges set off: %s", "Подрыв зарядов: %s")
add("message.warfare.defuse.done", "Device defused", "Устройство обезврежено")
add("message.warfare.mask.on", "Gas mask on", "Противогаз надет")
add("message.warfare.mask.off", "Gas mask off", "Противогаз снят")
add("message.warfare.mask.none", "You have no gas mask", "У вас нет противогаза")
add("message.warfare.mask.full", "No room to take the mask off", "Некуда убрать противогаз")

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

# ---------------------------------------------------------------- crafting

for i, en, ru in (
        ("gunsmith_manual", "Gunsmith's Manual", "Справочник оружейника"),
        ("blueprint_muzzles", "Blueprint: Muzzle Devices", "Чертёж: Дульные насадки"),
        ("blueprint_sights", "Blueprint: Sights", "Чертёж: Прицелы"),
        ("blueprint_stocks", "Blueprint: Stocks", "Чертёж: Приклады"),
        ("blueprint_lasers", "Blueprint: Laser Sights", "Чертёж: Лазерные целеуказатели"),
        ("blueprint_tactical", "Blueprint: Grips and Magazines", "Чертёж: Рукояти и магазины"),
        ("blueprint_special_ammo", "Blueprint: Special Ammunition", "Чертёж: Особые патроны"),
        ("steel_ingot", "Steel Ingot", "Стальной слиток"), ("brass_ingot", "Brass Ingot", "Латунный слиток"),
        ("polymer", "Polymer", "Полимер"), ("copper_plate", "Copper Plate", "Медная пластина"),
        ("copper_wire", "Copper Wire", "Медная проволока"), ("spring", "Spring", "Пружина"), ("lens", "Lens", "Линза"),
        ("circuit_board", "Circuit Board", "Плата"), ("pistol_casings", "Pistol Casings", "Пистолетные гильзы"),
        ("rifle_casings", "Rifle Casings", "Винтовочные гильзы"), ("heavy_casings", "Heavy Casings", "Крупнокалиберные гильзы"),
        ("shell_hulls", "Shotgun Hulls", "Дробовые гильзы"),
        ("pistol_receiver", "Pistol Frame", "Пистолетная рамка"), ("rifle_receiver", "Rifle Receiver", "Ствольная коробка винтовки"),
        ("heavy_receiver", "Heavy Receiver", "Тяжёлая ствольная коробка"), ("pistol_barrel", "Pistol Barrel", "Пистолетный ствол"),
        ("rifle_barrel", "Rifle Barrel", "Винтовочный ствол"), ("shotgun_barrel", "Shotgun Barrel", "Гладкий ствол"),
        ("sniper_barrel", "Sniper Barrel", "Снайперский ствол"), ("launcher_tube", "Launcher Tube", "Труба гранатомёта"),
        ("pistol_slide", "Pistol Slide", "Затвор-кожух пистолета"), ("rifle_bolt", "Rifle Bolt", "Затвор"),
        ("heavy_bolt", "Heavy Bolt", "Тяжёлый затвор"), ("trigger_group", "Trigger Group", "Ударно-спусковой механизм"),
        ("polymer_grip", "Pistol Grip", "Пистолетная рукоять"), ("polymer_furniture", "Polymer Furniture", "Полимерное цевьё и приклад"),
        ("wood_furniture", "Wooden Furniture", "Деревянное цевьё и приклад"), ("pistol_magazine", "Pistol Magazine", "Пистолетный магазин"),
        ("rifle_magazine", "Rifle Magazine", "Винтовочный магазин"), ("box_magazine", "Box Magazine", "Пулемётный короб"),
        ("shell_tube", "Shell Tube", "Трубчатый магазин"), ("revolver_cylinder", "Cylinder", "Барабан гранатомёта"),
        ("combat_knife", "Combat Knife", "Боевой нож"), ("machete", "Machete", "Мачете"), ("sledgehammer", "Sledgehammer", "Кувалда"),
        ("iron_bat", "Iron Bat", "Железная бита"), ("wooden_bat", "Wooden Bat", "Деревянная бита"),
        ("pistol_suppressor", "Pistol Suppressor", "Пистолетный глушитель"), ("rifle_suppressor", "Rifle Suppressor", "Винтовочный глушитель"),
        ("heavy_suppressor", "Heavy Suppressor", "Крупнокалиберный глушитель"),
        ("shotgun_suppressor", "Shotgun Suppressor", "Глушитель для дробовика"), ("compensator", "Compensator", "Компенсатор"),
        ("muzzle_brake", "Muzzle Brake", "Дульный тормоз"), ("flash_hider", "Flash Hider", "Пламегаситель"),
        ("barrel_extension", "Barrel Extension", "Удлинитель ствола"), ("choke", "Choke", "Чок"),
        ("red_dot", "Red Dot Sight", "Коллиматорный прицел"), ("reflex_sight", "Reflex Sight", "Открытый коллиматор"),
        ("holo_sight", "Holographic Sight", "Голографический прицел"), ("acog_scope", "ACOG Scope", "Прицел ACOG 4x"),
        ("sniper_scope", "Sniper Scope", "Снайперский прицел 8x"),
        ("light_stock", "Light Stock", "Лёгкий приклад"), ("heavy_stock", "Heavy Stock", "Тяжёлый приклад"),
        ("sniper_stock", "Sniper Stock", "Снайперский приклад"), ("pistol_stock", "Pistol Stock", "Пистолетный приклад"),
        ("red_laser", "Red Laser", "Красный лазер"), ("green_laser", "Green Laser", "Зелёный лазер"),
        ("blue_laser", "Blue Laser", "Синий лазер"), ("vertical_grip", "Vertical Grip", "Вертикальная рукоять"),
        ("angled_grip", "Angled Grip", "Угловая рукоять"), ("bipod", "Bipod", "Сошки"),
        ("extended_magazine", "Extended Magazine", "Увеличенный магазин"), ("drum_magazine", "Drum Magazine", "Барабанный магазин"),
        ("quick_magazine", "Quick Magazine", "Спаренный магазин")):
    item(i, en, ru)

# id suffix, English, Russian
KINDS = {"hollow": ("_hp", "hollow point", "экспансивные"), "piercing": ("_ap", "armour piercing", "бронебойные"),
         "incendiary": ("_inc", "incendiary", "зажигательные"), "tracer": ("_tr", "tracer", "трассирующие"),
         "subsonic": ("_sub", "subsonic", "дозвуковые"), "slug": ("_slug", "slug", "пулевые")}
CALIBRES = {"ammo_9mm": "9x19 mm", "ammo_50ae": ".50 AE", "ammo_556": "5.56x45 mm", "ammo_762x39": "7.62x39 mm",
            "ammo_762x51": "7.62x51 mm", "ammo_338": ".338 Lapua", "ammo_50bmg": ".50 BMG", "ammo_12g": "12 Gauge"}
for calibre, label in CALIBRES.items():
    for kind, (suffix, en, ru) in KINDS.items():
        if calibre == "ammo_12g":
            if kind not in ("slug", "incendiary", "piercing"):
                continue
            name_en = {"slug": "12 Gauge Slugs", "incendiary": "12 Gauge Dragon's Breath", "piercing": "12 Gauge Flechettes"}[kind]
            name_ru = {"slug": "Пули 12 калибра", "incendiary": "Зажигательная дробь 12 калибра",
                       "piercing": "Стреловидная дробь 12 калибра"}[kind]
        elif kind == "slug" or kind == "subsonic" and calibre in ("ammo_50ae", "ammo_338", "ammo_50bmg"):
            continue
        else:
            name_en = "%s (%s)" % (label, en)
            name_ru = "Патроны %s (%s)" % (label.replace("5.56", "5,56").replace("7.62", "7,62").replace(" mm", " мм"), ru)
        item(calibre + suffix, name_en, name_ru)

for kind, en, ru in (("hollow", "Hits unarmoured targets much harder, armoured ones weaker", "Сильнее по незащищённым, слабее по броне"),
                     ("piercing", "Ignores armour and goes through two targets", "Игнорирует броню и пробивает двух противников"),
                     ("incendiary", "Sets targets on fire, a little less damage", "Поджигает цели, урон чуть меньше"),
                     ("tracer", "Bright trail; marks the target through walls", "Яркий след; подсвечивает цель сквозь стены"),
                     ("subsonic", "Quiet and soft shooting, shorter range", "Тихий выстрел и слабая отдача, меньше дальность"),
                     ("slug", "One heavy bullet: accurate and far", "Одна тяжёлая пуля: точно и далеко")):
    add("hint.warfare.ammo_kind." + kind, en, ru)
for kind, (suffix, en, ru) in KINDS.items():
    add("ammo_kind.warfare." + kind, "Loaded: " + en, "Заряжены: " + ru)

# ---------------------------------------------------------------- attachments

add("key.warfare.modify", "Weapon attachments", "Обвесы оружия")
add("key.warfare.ammo_kind", "Switch ammo type", "Сменить тип патронов")
add("hint.warfare.gun.kind", "[%s] - other ammo", "[%s] — другие патроны")
add("hint.warfare.gun.modify", "[%s] - attachments", "[%s] — обвесы")
add("hint.warfare.attachment", "[%s] with a gun in hand - attach", "[%s] с оружием в руке — установить")
add("hint.warfare.manual", "[%s] - read about parts and materials", "[%s] — рецепты деталей и материалов")
add("hint.warfare.component", "Used to assemble weapons", "Нужно для сборки оружия")

two("combat_knife", "Fast; double damage in the back", "Hold the left button on a target",
    "Быстрый; удар в спину вдвое сильнее", "ЛКМ по цели")
two("machete", "Deep cuts that keep bleeding", "Hold the left button on a target", "Оставляет кровоточащие раны", "ЛКМ по цели")
two("sledgehammer", "Very heavy and slow, throws back", "Staggers the target",
    "Очень тяжёлая и медленная, отбрасывает", "Оглушает противника")
two("iron_bat", "Knocks back and slows", "Hold the left button on a target", "Отбрасывает и замедляет", "ЛКМ по цели")
two("wooden_bat", "Cheap, knocks back", "Breaks sooner than steel", "Дешёвая, отбрасывает", "Ломается быстрее стальной")

for slot, en, ru in (("muzzle", "Muzzle", "Дуло"), ("sight", "Sight", "Прицел"), ("stock", "Stock", "Приклад"),
                     ("laser", "Laser", "Лазер"), ("grip", "Grip", "Рукоять"), ("magazine", "Magazine", "Магазин")):
    add("slot.warfare." + slot, "Slot: " + en, "Слот: " + ru.lower())
    add("screen.warfare.modify." + slot, en + ": %s", ru + ": %s")

for stat, en, ru in (("recoil", "Recoil", "Отдача"), ("hip", "Hip spread", "Разброс от бедра"), ("aim", "Aimed spread", "Разброс в прицеле"),
                     ("damage", "Damage", "Урон"), ("range", "Range", "Дальность"), ("loudness", "Loudness", "Громкость"),
                     ("magazine", "Magazine", "Магазин"), ("reload", "Reload time", "Время перезарядки"),
                     ("aim_speed", "Aiming speed", "Скорость прицеливания")):
    add("stat.warfare." + stat, en + ": %s", ru + ": %s")
add("stat.warfare.no_flash", "No muzzle flash", "Нет вспышки")
add("stat.warfare.crouched", "Works only while crouching", "Действует только присев")

add("screen.warfare.modify.title", "Attachments", "Обвесы")
add("screen.warfare.modify.ammo", "%s", "%s")
add("screen.warfare.modify.done", "Done", "Готово")
for stat, en, ru in (("damage", "Damage", "Урон"), ("recoil", "Recoil", "Отдача"), ("hip", "Hip spread", "Разброс"),
                     ("aim", "Aimed spread", "В прицеле"), ("range", "Range", "Дальность"), ("magazine", "Magazine", "Магазин"),
                     ("reload", "Reload, s", "Перезарядка, с"), ("loudness", "Loudness", "Громкость")):
    add("screen.warfare.modify.stat." + stat, en + ": %s", ru + ": %s")

add("message.warfare.no_attachment", "No attachment for this slot in your inventory", "В инвентаре нет обвеса для этого слота")
add("message.warfare.no_other_ammo", "You have no other ammo for this gun", "Других патронов для этого оружия нет")
add("message.warfare.ammo_kind", "Loading: %s", "Заряжаем: %s")

# ---------------------------------------------------------------- ores and materials

import gen_ores

for key, en, ru in gen_ores.translations():
    add(key, en, ru)

def write(assets, dump):
    for i, code in enumerate(("en_us", "ru_ru")):
        dump({k: v[i] for k, v in T.items()}, assets, "lang/%s.json" % code)
