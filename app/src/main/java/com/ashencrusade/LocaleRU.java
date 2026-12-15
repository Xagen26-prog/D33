package com.ashencrusade;

/** Lightweight Russian localization for the game's existing text renderer. */
final class LocaleRU {
    private LocaleRU() {}

    private static final String[][] WORDS = {
        {"ASHEN CRUSADE", "ПЕПЕЛЬНЫЙ ПОХОД"},
        {"Descend. Slay. Collect.", "Спускайся. Сражайся. Собирай."},
        {"Heavy melee fighter", "Боец ближнего боя"},
        {"Ranged spell caster", "Боевой маг"},
        {"Fast bow marksman", "Меткий лучник"},
        {"PORTAL TO THE DEPTHS", "ПОРТАЛ В ГЛУБИНЫ"},
        {"CAPTAIN DROSS: MERCENARIES", "КАПИТАН ДРОСС: НАЁМНИКИ"},
        {"TAP TO RETURN TO TOWN (lose 10% gold)", "КОСНИТЕСЬ, ЧТОБЫ ВЕРНУТЬСЯ В ГОРОД (−10% ЗОЛОТА)"},
        {"Opening portal to town...", "Открывается портал в город..."},
        {"Specialization can be changed only in town", "Специализацию можно менять только в городе"},
        {"Tap a specialization to switch (free in town)", "Выберите специализацию (бесплатно в городе)"},
        {"Select an item to upgrade", "Выберите предмет для улучшения"},
        {"Select an item to socket", "Выберите предмет для вставки камня"},
        {"THE WAY DOWN OPENS", "ПУТЬ ВНИЗ ОТКРЫТ"},
        {"THE ASH WARDEN", "ПЕПЕЛЬНЫЙ СТРАЖ"},
        {"YOU HAVE FALLEN", "ВЫ ПАЛИ"},
        {"CHOOSE YOUR HERO", "ВЫБЕРИТЕ ГЕРОЯ"},
        {"Tap a hero to begin", "Выберите героя, чтобы начать"},
        {"BLACKSMITH ORSK", "КУЗНЕЦ ОРСК"},
        {"JEWELER VEYLA", "ЮВЕЛИР ВЕЙЛА"},
        {"INVENTORY", "ИНВЕНТАРЬ"}, {"EQUIPPED", "НАДЕТО"}, {"BACKPACK", "РЮКЗАК"},
        {"TALENTS", "ТАЛАНТЫ"}, {"CONTINUE", "ПРОДОЛЖИТЬ"}, {"NEW GAME", "НОВАЯ ИГРА"},
        {"ACTIVE", "АКТИВНО"}, {"RESET", "СБРОС"}, {"Points", "Очки"},
        {"Emberfall", "Эмберфолл"}, {"Deepest reached:", "Максимальный этаж:"},
        {"FLOOR", "ЭТАЖ"}, {"Floor ", "Этаж "}, {"Gold ", "Золото "},
        {"Kills ", "Убийства "}, {"Level ", "Уровень "},
        {"Gold", "Золото"}, {"Kills", "Убийства"}, {"Damage", "Урон"},
        {"Armor", "Броня"}, {"Health", "Здоровье"}, {"Move Speed", "Скорость движения"},
        {"Attack Speed", "Скорость атаки"}, {"Cooldown Reduction", "Сокращение перезарядки"},
        {"Crit Chance", "Шанс крит. удара"}, {"Life Steal", "Похищение жизни"},
        {"Skill Damage", "Урон умений"}, {"Resource Gain", "Восстановление ресурса"},
        {"Gold Find", "Поиск золота"}, {"Experience", "Опыт"}, {"Companion Damage", "Урон спутника"},
        {"Weapon", "Оружие"}, {"Helm", "Шлем"}, {"Chest", "Нагрудник"},
        {"Boots", "Сапоги"}, {"Ring", "Кольцо"}, {"Amulet", "Амулет"},
        {"Common", "Обычный"}, {"Magic", "Магический"}, {"Rare", "Редкий"}, {"Legendary", "Легендарный"},
        {"Empty socket", "Пустое гнездо"}, {"Slot is empty", "Слот пуст"},
        {"Tap an item", "Выберите предмет"}, {"EQUIP", "НАДЕТЬ"}, {"SELL", "ПРОДАТЬ"},
        {"UNEQUIP", "СНЯТЬ"}, {"REFORGE", "ПЕРЕКОВАТЬ"}, {"REMOVE LAST GEM", "УДАЛИТЬ ПОСЛЕДНИЙ КАМЕНЬ"},
        {"DISMISS", "УВОЛИТЬ"}, {"TRAINING MAX", "МАКС. ТРЕНИРОВКА"},
        {"OFFENSE", "АТАКА"}, {"DEFENSE", "ЗАЩИТА"}, {"UTILITY", "ПОДДЕРЖКА"},
        {"Brutality", "Жестокость"}, {"Precision", "Точность"}, {"Swiftness", "Проворство"},
        {"Execution", "Казнь"}, {"Toughness", "Стойкость"}, {"Plating", "Закалка"},
        {"Vampirism", "Вампиризм"}, {"Resolve", "Решимость"}, {"Fleetfoot", "Лёгкий шаг"},
        {"Greed", "Алчность"}, {"Wisdom", "Мудрость"}, {"Companionship", "Союз"},
        {"Crusader", "Крестоносец"}, {"Pyromancer", "Пиромант"}, {"Ranger", "Следопыт"},
        {"Berserker", "Берсерк"}, {"Guardian", "Страж"}, {"Warlord", "Полководец"},
        {"Cinder Mage", "Пепельный маг"}, {"Stormweaver", "Повелитель бури"},
        {"Mistwarden", "Хранитель тумана"}, {"Deadeye", "Снайпер"},
        {"Skirmisher", "Застрельщик"}, {"Beastbond", "Повелитель зверей"},
        {"SLASH", "УДАР"}, {"BOLT", "БОЛТ"}, {"SHOT", "ВЫСТРЕЛ"},
        {"CLEAVE", "РАССЕЧЕНИЕ"}, {"NOVA", "ВСПЫШКА"}, {"VOLLEY", "ЗАЛП"},
        {"RUSH", "РЫВОК"}, {"BLINK", "ТЕЛЕПОРТ"}, {"ROLL", "КУВЫРОК"}, {"HEAL", "ЛЕЧЕНИЕ"},
        {"BAG", "СУМКА"}, {"TOWN", "ГОРОД"}, {"SOUND", "ЗВУК"}, {"OFF", "ВЫКЛ"},
        {"ENTER", "ВОЙТИ"}, {"STAY", "ОСТАТЬСЯ"}, {"ACTIVE", "АКТИВНО"},
        {"Needs ", "Требуется "}, {"Resource:", "Ресурс:"},
        {"FURY", "ЯРОСТЬ"}, {"MANA", "МАНА"}, {"FOCUS", "КОНЦЕНТРАЦИЯ"},
        {"Fights in melee", "Сражается вблизи"}, {"Shoots from range", "Стреляет издалека"},
        {"Heals you over time", "Постепенно лечит"}, {"Shield Knight", "Рыцарь-защитник"},
        {"Archer", "Лучник"}, {"Healer", "Целитель"}, {"Sell price:", "Цена продажи:"},
        {"vs equipped:", "Разница с надетым:"}, {"Bag full: sold ", "Рюкзак полон: продано "},
        {"Equipped ", "Надето: "}, {"HIRED (rank ", "НАНЯТ (ранг "},
        {"Orsk", "Орск"}, {"Veyla", "Вейла"}, {"Captain Dross", "Капитан Дросс"},
        {"Sage Elowen", "Мудрец Элоуэн"}, {"Blacksmith", "Кузнец"}, {"Jeweler", "Ювелир"},
        {"Mercenaries", "Наёмники"}, {"Talents", "Таланты"},
        {"Bulwark", "Оплот"}, {"Scout", "Разведчик"}, {"Mender", "Целитель"},
        {"Shield Knight", "Рыцарь-защитник"}, {"Ruby", "Рубин"}, {"Emerald", "Изумруд"},
        {"Sapphire", "Сапфир"}, {"Topaz", "Топаз"},
        {"Chipped", "Сколотый"}, {"Flawed", "Неровный"}, {"Perfect", "Совершенный"},
        {"Upgrade:", "Улучшение:"}, {"REFORGE", "ПЕРЕКОВАТЬ"},
        {"FLOOR ", "ЭТАЖ "}, {"LEVEL ", "УРОВЕНЬ "},
        {"Ember", "Угольный"}, {"Gloom", "Мрак"}, {"Vile", "Гнусный"},
        {"Iron", "Железный"}, {"Hollow", "Полый"}, {"Dusk", "Сумрачный"},
        {"Crypt", "Склеповый"}, {"Storm", "Штормовой"}, {"Pale", "Бледный"},
        {"Blade", "Клинок"}, {"Cleaver", "Тесак"}, {"Saber", "Сабля"},
        {"Hammer", "Молот"}, {"Staff", "Посох"}, {"Wand", "Жезл"},
        {"Scepter", "Скипетр"}, {"Rod", "Стержень"}, {"Bow", "Лук"},
        {"Longbow", "Длинный лук"}, {"Crossbow", "Арбалет"}, {"Recurve", "Рекурсивный лук"},
        {"Plate", "Латы"}, {"Hauberk", "Кольчуга"}, {"Mail", "Броня"},
        {"Cuirass", "Кираса"}, {"Greaves", "Поножи"}, {"Treads", "Башмаки"},
        {"Band", "Перстень"}, {"Signet", "Печатка"}, {"Loop", "Кольцо"},
        {"Charm", "Оберег"}, {"Talisman", "Талисман"}, {"of Cinders", "Пепла"}
    };

    static String tr(String source) {
        if (source == null || source.length() == 0) return source;
        String out = source;
        // Translate complete phrases before individual words so "Gold Find"
        // is not partially changed by the shorter "Gold" entry.
        for (String[] pair : WORDS) if (pair[0].indexOf(' ') >= 0) out = out.replace(pair[0], pair[1]);
        for (String[] pair : WORDS) if (pair[0].indexOf(' ') < 0) out = out.replace(pair[0], pair[1]);
        return out;
    }
}
