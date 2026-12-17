/* Copyright (c) 2026 MotionBlur. All rights reserved. */
package dev.motionblur;

import dev.motionblur.ParamScreen.Btn;
import dev.motionblur.ParamScreen.Param;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Фабрики экранов с параметрами и пояснениями. */
public final class Screens {
    private Screens() {}

    public static long sellUnit() {
        if (Config.sellPriceMode == 0) return Config.sellFixed;
        if (Config.sellPriceMode == 2 && Config.sellFixed > 0) return Config.sellFixed;
        return Math.round(Config.buyLimit * (1 + Config.sellPercent / 100.0));
    }

    private static String fmt(long v) {
        return String.format(Locale.ROOT, "%,d", v).replace(',', ' ');
    }

    // ---------------- настройки продажи ----------------

    public static Screen sellSettings(Screen parent) {
        List<Param> p = new ArrayList<>();
        p.add(ParamScreen.choice("Режим скорости",
                "Готовые режимы: все паузы (между покупками, обновлением поиска, действиями в инвентаре, командами продажи, фазами) выбираются случайно в диапазоне. Быстрый 2–5 с, средний 5–9 с, медленный 10–15 с. «Вручную» — берутся тайминги из настроек. Чем медленнее, тем безопаснее, но меньше покупок. Режим заменяет тайминги в настройках и диапазоны автопилота.",
                Config.SPEED_NAMES, () -> Config.speedPreset, v -> Config.speedPreset = v));
        p.add(ParamScreen.num("Пауза между выставлениями (сек)",
                "Как часто мод заново выставляет лоты. 120 = раз в 2 минуты. Если лот купили, слот освободится и на следующем круге туда ляжет новый. Меньше значение — чаще, но можно упереться в антиспам сервера.",
                1, 86400, () -> Config.cycleSeconds, v -> Config.cycleSeconds = v));
        p.add(ParamScreen.num("Задержка инвентаря (мс)",
                "Пауза после открытия и закрытия инвентаря. Если сервер не успевает и предметы раскладываются криво — увеличьте.",
                0, 5000, () -> Config.screenDelayMs, v -> Config.screenDelayMs = v));
        p.add(ParamScreen.num("Задержка смены слота (мс)",
                "Пауза после переключения слота хотбара перед командой. Нужна, чтобы сервер понял, какой предмет в руке. Слишком маленькая — команда может продать не тот слот.",
                0, 5000, () -> Config.slotDelayMs, v -> Config.slotDelayMs = v));
        p.add(ParamScreen.num("Задержка между командами (мс)",
                "Пауза между командами продажи на разных слотах. Защита от антиспама: если сервер пишет «не так быстро» — увеличьте.",
                0, 5000, () -> Config.cmdDelayMs, v -> Config.cmdDelayMs = v));
        p.add(ParamScreen.num("Кликов по слотам за тик",
                "Сколько кликов по слотам мод делает за один тик (тик = 50 мс). Больше — раскладка быстрее, но выше риск кика за спам пакетами. Обычно 1–3.",
                1, 20, () -> Config.clicksPerTick, v -> Config.clicksPerTick = v));
        p.add(ParamScreen.num("Макс. лотов за раз (1-9)",
                "Сколько слотов хотбара мод использует под лоты одновременно. Меньше — остаются свободные слоты для ваших вещей.",
                1, 9, () -> Config.maxLots, v -> Config.maxLots = v));
        p.add(ParamScreen.str("Команда продажи",
                "Команда без слэша. {price} заменяется ценой. Для другого сервера можно поменять, например: auction sell {price}.",
                () -> Config.command, v -> Config.command = v));
        p.add(ParamScreen.choice("Что подставлять в {price}",
                "Цена лота — итоговая цена всего лота (цена за штуку × количество). Цена за 1 шт. — если команда на вашем сервере ждёт цену одной штуки.",
                new String[]{"Цена за 1 шт.", "Цена лота"}, () -> Config.pricePerLot ? 1 : 0, v -> Config.pricePerLot = v == 1));
        p.add(ParamScreen.bool("Повтор непроданных",
                "Если лот не выставился (например, аукцион заполнен), предмет остаётся в хотбаре. ВКЛ — на следующем круге мод попробует ещё раз.",
                () -> Config.retryUnsold, v -> Config.retryUnsold = v));
        p.add(ParamScreen.bool("Сообщения в чат",
                "Показывать сообщения мода в чате: запуск, остановка, ошибки, покупки.",
                () -> Config.chatMessages, v -> Config.chatMessages = v));
        p.add(ParamScreen.bool("Первый запуск сразу",
                "ВКЛ — первая выкладка сразу после старта. ВЫКЛ — сначала ждёт паузу между выставлениями.",
                () -> Config.startImmediately, v -> Config.startImmediately = v));
        p.add(ParamScreen.num("Случайность задержек (%)",
                "Все паузы мод немного «плавает» на этот процент в обе стороны, чтобы действия не шли ровно, как у робота. 20 = ±20%. 0 = выключить.",
                0, 90, () -> Config.jitterPercent, v -> Config.jitterPercent = v));
        return new ParamScreen(parent, "Настройки продажи MotionBlur", p, List.of(), null);
    }

    // ---------------- настройки автопокупки ----------------

    public static Screen buySettings(Screen parent) {
        List<Param> p = new ArrayList<>();
        p.add(ParamScreen.bool("Отладка в чат",
                "Если мод ничего не покупает, раз в несколько секунд пишет в чат, почему: сколько лотов нашёл, совпали ли названия, прочиталась ли цена, чем не подошли лоты. Выключите, когда всё работает.",
                () -> Config.debugMessages, v -> Config.debugMessages = v));
        p.add(ParamScreen.str("Команда поиска",
                "Команда поиска на аукционе без слэша. {name} заменяется названием предмета. По умолчанию: ah search {name}.",
                () -> Config.searchCommand, v -> Config.searchCommand = v));
        p.add(ParamScreen.num("Обновление поиска (сек)",
                "Как часто мод заново ищет предмет, когда подходящих лотов нет. 10 = раз в 10 секунд. Это и есть обновление аукциона.",
                1, 3600, () -> Config.searchIntervalSec, v -> Config.searchIntervalSec = v));
        p.add(ParamScreen.num("Пауза между покупками (сек)",
                "Пауза между покупками подряд из одного списка. 7 = одна покупка раз в 7 секунд. Меньше — быстрее, но выше риск бана за скорость.",
                1, 600, () -> Config.buyIntervalSec, v -> Config.buyIntervalSec = v));
        p.add(ParamScreen.num("Ждать открытия аукциона (сек)",
                "Сколько секунд мод ждёт, что после команды поиска откроется аукцион. Если не открылся — считает, что лотов нет, и повторяет поиск позже.",
                1, 60, () -> Config.menuWaitSec, v -> Config.menuWaitSec = v));
        p.add(ParamScreen.num("Ждать перед чтением лотов (мс)",
                "Сколько ждать после команды поиска, прежде чем читать лоты, чтобы сервер успел обновить меню. Если мод кликает по старым лотам — увеличьте.",
                0, 5000, () -> Config.menuSettleMs, v -> Config.menuSettleMs = v));
        p.add(ParamScreen.num("Ждать окно подтверждения (мс)",
                "Сколько ждать окно «Подозрительная цена» после клика по лоту. Если окно появится — мод сам нажмёт «Купить».",
                0, 5000, () -> Config.confirmWaitMs, v -> Config.confirmWaitMs = v));
        p.add(ParamScreen.num("Проверка покупки через (мс)",
                "Через сколько после клика мод смотрит, появился ли предмет в инвентаре, и засчитывает покупку. Слишком мало — покупка может не засчитаться.",
                100, 5000, () -> Config.verifyDelayMs, v -> Config.verifyDelayMs = v));
        p.add(ParamScreen.bool("Покупка Shift-кликом",
                "ВКЛ — покупка Shift-кликом (мгновенно, чаще без окна подтверждения). ВЫКЛ — обычный клик.",
                () -> Config.shiftClick, v -> Config.shiftClick = v));
        p.add(ParamScreen.bool("Стоп, если закрыл аукцион",
                "ВКЛ — если вы сами закрыли аукцион, мод останавливается. ВЫКЛ — работает дальше при любом экране.",
                () -> Config.stopOnClose, v -> Config.stopOnClose = v));
        p.add(ParamScreen.num("Считать закрытым через (мс)",
                "Сколько миллисекунд аукцион должен быть закрыт, чтобы мод решил, что вы его закрыли. Нужно, чтобы короткое обновление меню не останавливало мод.",
                200, 10000, () -> Config.closeGraceMs, v -> Config.closeGraceMs = v));
        p.add(ParamScreen.num("Пауза между фазами (сек)",
                "Пауза между фазами: после продажи перед новой покупкой. Покупка и продажа идут строго по очереди и не пересекаются.",
                0, 3600, () -> Config.phasePauseSec, v -> Config.phasePauseSec = v));
        p.add(ParamScreen.num("Пауза между партиями продажи (сек)",
                "Если купленное не влезло в хотбар за один раз, продажа идёт партиями. Это пауза между партиями.",
                1, 3600, () -> Config.sellBatchPauseSec, v -> Config.sellBatchPauseSec = v));
        p.add(ParamScreen.num("Кругов «купить → продать»",
                "Сколько раз повторить цикл покупки и продажи. 0 = бесконечно.",
                0, 1000, () -> Config.maxRounds, v -> Config.maxRounds = v));
        p.add(ParamScreen.num("Случайность задержек (%)",
                "Все паузы мод немного «плавает» на этот процент в обе стороны, чтобы действия не шли ровно, как у робота. 20 = ±20%. 0 = выключить.",
                0, 90, () -> Config.jitterPercent, v -> Config.jitterPercent = v));
        p.add(ParamScreen.action("Защитные остановки…",
                "Условия, при которых мод сам останавливается: смерть, низкое здоровье, игрок рядом, не хватает денег. Каждое включается галочкой.",
                () -> "Открыть", s -> MinecraftClient.getInstance().setScreen(safetySettings(s))));
        p.add(ParamScreen.action("Настройки продажи…",
                "Задержки и команда продажи (/ah sell), которые мод использует при выставлении купленного.",
                () -> "Открыть", s -> MinecraftClient.getInstance().setScreen(sellSettings(s))));
        return new ParamScreen(parent, "Настройки автопокупки MotionBlur", p, List.of(), null);
    }

    // ---------------- запуск автопокупки ----------------

    public static Screen buyRun(Screen parent) {
        List<Param> p = new ArrayList<>();
        p.add(ParamScreen.action("Предмет",
                "Что искать. Нажмите, чтобы выбрать из списка или добавить своё название (трапка, зелье ассасина и т.д.). Мод напишет /ah search <название>.",
                () -> Config.buyQuery.isBlank() ? "— не выбран —" : Config.buyQuery,
                s -> MinecraftClient.getInstance().setScreen(new PickerScreen(s, q -> Config.buyQuery = q))));
        p.add(ParamScreen.choice("Режим скорости",
                "Готовые режимы: все паузы (между покупками, обновлением поиска, действиями в инвентаре, командами продажи, фазами) выбираются случайно в диапазоне. Быстрый 2–5 с, средний 5–9 с, медленный 10–15 с. «Вручную» — берутся тайминги из настроек. Чем медленнее, тем безопаснее, но меньше покупок. Режим заменяет тайминги в настройках и диапазоны автопилота.",
                Config.SPEED_NAMES, () -> Config.speedPreset, v -> Config.speedPreset = v));
        p.add(ParamScreen.lng("Макс. цена за 1 шт.",
                "Максимальная цена за 1 штуку. Мод покупает по этой цене или дешевле. Для лота из нескольких штук цена умножается на количество.",
                () -> Config.buyLimit, v -> Config.buyLimit = v));
        p.add(ParamScreen.choice("Режим покупки",
                "По 1 шт. — только одиночные лоты. По N шт. — только лоты ровно из N штук (цена до лимит × N). Любое кол-во — любой лот, если цена за штуку не выше лимита.",
                new String[]{"По 1 шт.", "По N шт.", "Любое кол-во"}, () -> Config.buyMode, v -> Config.buyMode = v));
        p.add(ParamScreen.num("N (для режима «По N шт.»)",
                "Размер лота для режима «По N шт.» (1–64).",
                1, 64, () -> Config.buyN, v -> Config.buyN = v));
        p.add(ParamScreen.num("Купить стаков (0-64)",
                "Сколько стаков нужно купить. Размер стака берётся из предмета (обычно 64). Пока цель не набрана, продажа не начинается.",
                0, 64, () -> Config.buyStacks, v -> Config.buyStacks = v));
        p.add(ParamScreen.num("Докупить штук (0-64)",
                "Сколько штук докупить сверх стаков. Цель = стаки × размер стака + штуки.",
                0, 64, () -> Config.buyPieces, v -> Config.buyPieces = v));
        p.add(ParamScreen.choice("Цена продажи",
                "Фиксированная — своя цена за 1 шт. Наценка % — процент сверху лимита покупки. Андеркат рынка — мод сам смотрит самую низкую цену такого же предмета на аукционе (кроме ваших лотов) и ставит чуть ниже. Цена пересчитывается при каждой продаже.",
                new String[]{"Фиксированная", "Наценка %", "Андеркат рынка"}, () -> Config.sellPriceMode, v -> Config.sellPriceMode = v));
        p.add(ParamScreen.lng("Цена продажи за 1 шт.",
                "Для режима «Фиксированная»: цена продажи за 1 штуку. Лот продаётся по цене × количество в лоте.",
                () -> Config.sellFixed, v -> Config.sellFixed = v));
        p.add(ParamScreen.num("Наценка % (0-100)",
                "Для режима «Наценка»: на сколько процентов выше лимита покупки продавать. Итоговая цена за 1 шт. показана внизу экрана.",
                0, 100, () -> Config.sellPercent, v -> Config.sellPercent = v));
        p.add(ParamScreen.lng("Макс. потратить",
                "Максимум денег на покупки за этот запуск. 0 = без ограничения. Когда лимит исчерпан, мод останавливается.",
                () -> Config.maxSpend, v -> Config.maxSpend = v));
        p.add(ParamScreen.choice("Андеркат: как считать",
                "Для режима «Андеркат рынка»: на сумму — из минимальной цены вычитается число, на % — вычитается процент от цены.",
                new String[]{"На сумму", "На %"}, () -> Config.undercutMode, v -> Config.undercutMode = v));
        p.add(ParamScreen.lng("Андеркат: сумма",
                "На сколько дешевле самой низкой цены на аукционе выставлять (для режима «На сумму»). Например 1 — на единицу дешевле.",
                () -> Config.undercutAmount, v -> Config.undercutAmount = v));
        p.add(ParamScreen.num("Андеркат: % (0-90)",
                "На сколько процентов дешевле самой низкой цены выставлять (для режима «На %»).",
                0, 90, () -> Config.undercutPercent, v -> Config.undercutPercent = v));
        p.add(ParamScreen.lng("Мин. цена продажи за 1 шт.",
                "Ниже этой цены мод не будет продавать, даже если рынок дешевле. 0 = не ограничивать.",
                () -> Config.minSellPrice, v -> Config.minSellPrice = v));
        p.add(ParamScreen.num("Мин. прибыль % (защита)",
                "Цена продажи не ниже лимита покупки плюс этот процент. Защита от продажи в убыток. 0 = не ниже лимита покупки.",
                0, 1000, () -> Config.minProfitPercent, v -> Config.minProfitPercent = v));
        p.add(ParamScreen.action("Профили…",
                "Сохраните все настройки автопокупки под именем (например, «чарка») и переключайтесь между предметами одной кнопкой. С ценой «Андеркат рынка» цена продажи каждый раз берётся с аукциона заново.",
                () -> "Открыть", s -> MinecraftClient.getInstance().setScreen(profiles(s))));
        p.add(ParamScreen.action("Защитные остановки…",
                "Условия, при которых мод сам останавливается: смерть, низкое здоровье, игрок рядом, не хватает денег. Каждое включается галочкой.",
                () -> "Открыть", s -> MinecraftClient.getInstance().setScreen(safetySettings(s))));
        p.add(ParamScreen.action("Тайминги и прочее…",
                "Обновление поиска, пауза между покупками, окно подтверждения, остановка при закрытии аукциона и другие настройки.",
                () -> "Открыть", s -> MinecraftClient.getInstance().setScreen(buySettings(s))));

        List<Btn> btns = List.of(
                new Btn("Старт", Screens::startBuy),
                new Btn("Стоп", () -> MotionBlurClient.stopAll("Остановлено.")),
                new Btn("Сброс статистики", Stats::reset));
        return new ParamScreen(parent, "MotionBlur — автопокупка", p, btns, () -> {
            long target = (long) Config.buyStacks * 64 + Config.buyPieces;
            return "Цель: " + target + " шт.  |  продажа за 1 шт.: " + sellPreview()
                    + "  |  " + (AutoBuyer.running ? "работает" : "стоит");
        }).overlay(Stats::lines);
    }

    private static void startBuy() {
        Config.save();
        if (Config.buyQuery.isBlank()) {
            MotionBlurSeller.say("Выберите предмет.");
            return;
        }
        if (Config.buyLimit <= 0) {
            MotionBlurSeller.say("Укажите максимальную цену за 1 шт.");
            return;
        }
        if (sellUnit() <= 0) {
            MotionBlurSeller.say("Укажите цену продажи.");
            return;
        }
        AutoBuyer.start();
        if (AutoBuyer.running) MinecraftClient.getInstance().setScreen(null);
    }

    private static String sellPreview() {
        if (Config.sellPriceMode == 2) {
            return "авто (рынок −" + (Config.undercutMode == 0 ? fmt(Config.undercutAmount) : Config.undercutPercent + "%") + ")";
        }
        return fmt(sellUnit());
    }

    // ---------------- защитные остановки ----------------

    public static Screen safetySettings(Screen parent) {
        List<Param> p = new ArrayList<>();
        p.add(ParamScreen.bool("Стоп при смерти",
                "Если вас убили, мод останавливается.",
                () -> Config.stopOnDeath, v -> Config.stopOnDeath = v));
        p.add(ParamScreen.bool("Стоп при низком здоровье",
                "Если здоровье упало ниже порога, мод останавливается.",
                () -> Config.stopOnLowHealth, v -> Config.stopOnLowHealth = v));
        p.add(ParamScreen.num("Порог здоровья (%)",
                "Процент от максимального здоровья, ниже которого сработает остановка (1–99).",
                1, 99, () -> Config.lowHealthPercent, v -> Config.lowHealthPercent = v));
        p.add(ParamScreen.bool("Стоп, если рядом игрок",
                "Если рядом появился другой игрок, мод останавливается. Могут срабатывать NPC-игроки у спавна — тогда выключите.",
                () -> Config.stopOnPlayerNear, v -> Config.stopOnPlayerNear = v));
        p.add(ParamScreen.num("Радиус поиска игроков (блоки)",
                "В каком радиусе вокруг вас искать других игроков (1–100).",
                1, 100, () -> Config.playerNearRadius, v -> Config.playerNearRadius = v));
        p.add(ParamScreen.bool("Стоп, если не хватает денег",
                "Если сразу после попытки покупки в чат пришло сообщение из списка ниже, мод останавливается.",
                () -> Config.stopOnNoMoney, v -> Config.stopOnNoMoney = v));
        p.add(ParamScreen.str("Тексты «не хватает денег»",
                "Фразы через запятую. Если сообщение сервера после покупки содержит любую из них — остановка. Впишите точную фразу вашего сервера.",
                () -> Config.noMoneyText, v -> Config.noMoneyText = v));
        return new ParamScreen(parent, "Защитные остановки MotionBlur", p, List.of(), null);
    }

    // ---------------- профили ----------------

    public static Screen profiles(Screen parent) {
        List<Param> p = new ArrayList<>();
        p.add(ParamScreen.str("Имя профиля",
                "Под этим именем настройки автопокупки сохранятся в профиль. Профиль с таким же именем перезапишется.",
                () -> Config.profileName, v -> Config.profileName = v));
        p.add(ParamScreen.action("Сохранить профиль",
                "Сохраняет текущие настройки автопокупки: предмет, лимиты, режимы, цель, цену продажи и андеркат.",
                () -> "Сохранить", s -> {
                    Profiles.save(Config.profileName);
                    MinecraftClient.getInstance().setScreen(profiles(s.parentScreen()));
                }));
        p.add(ParamScreen.action("Удалить профиль",
                "Удаляет профиль с именем, указанным в первой строке.",
                () -> "Удалить", s -> {
                    Profiles.delete(Config.profileName);
                    MinecraftClient.getInstance().setScreen(profiles(s.parentScreen()));
                }));
        for (String name : Profiles.names()) {
            p.add(ParamScreen.action("Профиль: " + name,
                    "Загружает настройки профиля. Если в нём цена продажи «Андеркат рынка», цена каждый раз берётся с аукциона заново.",
                    () -> "Загрузить", s -> {
                        Profiles.load(name);
                        Config.profileName = name;
                        MinecraftClient.getInstance().setScreen(s.parentScreen());
                    }));
        }
        return new ParamScreen(parent, "Профили MotionBlur", p, List.of(), null);
    }

    // ---------------- автопилот ----------------

    public static Screen autopilot(Screen parent) {
        List<Param> p = new ArrayList<>();
        p.add(ParamScreen.action("Предмет",
                "Единственное, что обязательно выбрать. Всё остальное автопилот считает сам: смотрит рынок, покупает дешевле обычной цены, выставляет дешевле конкурентов и сам меняет тайминги.",
                () -> Config.buyQuery.isBlank() ? "— не выбран —" : Config.buyQuery,
                s -> MinecraftClient.getInstance().setScreen(new PickerScreen(s, q -> Config.buyQuery = q))));
        p.add(ParamScreen.choice("Режим скорости",
                "Готовые режимы: все паузы (между покупками, обновлением поиска, действиями в инвентаре, командами продажи, фазами) выбираются случайно в диапазоне. Быстрый 2–5 с, средний 5–9 с, медленный 10–15 с. «Вручную» — берутся тайминги из настроек. Чем медленнее, тем безопаснее, но меньше покупок. Режим заменяет тайминги в настройках и диапазоны автопилота.",
                Config.SPEED_NAMES, () -> Config.speedPreset, v -> Config.speedPreset = v));
        p.add(ParamScreen.lng("Макс. потратить за запуск",
                "Необязательно, но рекомендуется. Сколько всего денег автопилот может потратить на покупки за один запуск. 0 = без ограничения.",
                () -> Config.apMaxSpend, v -> Config.apMaxSpend = v));
        p.add(ParamScreen.action("Диапазоны автопилота…",
                "Скидка от рынка, цель за круг, диапазоны пауз и андеркат. Менять не обязательно, есть значения по умолчанию.",
                () -> "Открыть", s -> MinecraftClient.getInstance().setScreen(autopilotSettings(s))));
        p.add(ParamScreen.action("Защитные остановки…",
                "Условия, при которых мод сам останавливается: смерть, низкое здоровье, игрок рядом, не хватает денег.",
                () -> "Открыть", s -> MinecraftClient.getInstance().setScreen(safetySettings(s))));
        List<Btn> btns = List.of(
                new Btn("Старт", Screens::startAuto),
                new Btn("Стоп", () -> MotionBlurClient.stopAll("Остановлено.")),
                new Btn("Сброс статистики", Stats::reset));
        return new ParamScreen(parent, "MotionBlur — автопилот", p, btns,
                () -> "Автопилот: " + (AutoBuyer.running && Autopilot.active ? "работает | " + Autopilot.status() : "стоит"))
                .overlay(Stats::lines);
    }

    private static void startAuto() {
        Config.save();
        if (Config.buyQuery.isBlank()) {
            MotionBlurSeller.say("Выберите предмет.");
            return;
        }
        AutoBuyer.startAuto();
        if (AutoBuyer.running) MinecraftClient.getInstance().setScreen(null);
    }

    public static Screen autopilotSettings(Screen parent) {
        List<Param> p = new ArrayList<>();
        p.add(ParamScreen.choice("Как выбирать лоты",
                "Дешевле рынка — покупает лоты дешевле медианной цены на заданный %. По минимальной цене — покупает самые дешёвые лоты на странице (с допуском), если между минимумом и типичной ценой есть разрыв.",
                new String[]{"Дешевле рынка на %", "По минимальной цене"}, () -> Config.apBuyMode, v -> Config.apBuyMode = v));
        p.add(ParamScreen.num("Скидка от рынка для покупки (%)",
                "Автопилот берёт лоты дешевле типичной (медианной) цены на аукционе на эту долю. 10 = на 10% дешевле. Больше — реже находит лоты, но выгоднее.",
                1, 90, () -> Config.apMarginPercent, v -> Config.apMarginPercent = v));
        p.add(ParamScreen.num("Минимум: допуск над мин. ценой (%)",
                "Для режима «По минимальной цене»: сколько процентов сверху самой низкой цены ещё считать подходящим. 0 = только самые дешёвые лоты.",
                0, 50, () -> Config.apMinTolerancePercent, v -> Config.apMinTolerancePercent = v));
        p.add(ParamScreen.num("Минимум: разрыв с рынком (%)",
                "Для режима «По минимальной цене»: покупать, только если типичная (медианная) цена выше минимальной хотя бы на столько процентов. Защита от покупки, когда перепродать выгодно нечему. 0 = выключить.",
                0, 90, () -> Config.apMinGapPercent, v -> Config.apMinGapPercent = v));
        p.add(ParamScreen.num("Цель за круг (стаков)",
                "Сколько стаков купить за один круг, прежде чем выставить купленное на продажу.",
                1, 64, () -> Config.apStacks, v -> Config.apStacks = v));
        p.add(ParamScreen.num("Мин. лотов для оценки рынка",
                "Если на странице меньше лотов этого предмета, цену рынка не оценить, и автопилот ничего не покупает, а ждёт и ищет заново.",
                1, 45, () -> Config.apMinLots, v -> Config.apMinLots = v));
        p.add(ParamScreen.num("Пауза между покупками: от (сек)",
                "Нижняя граница случайной паузы между покупками. Автопилот выбирает значение между «от» и «до» и периодически меняет.",
                1, 600, () -> Config.apBuyMinSec, v -> Config.apBuyMinSec = v));
        p.add(ParamScreen.num("Пауза между покупками: до (сек)",
                "Верхняя граница случайной паузы между покупками.",
                1, 600, () -> Config.apBuyMaxSec, v -> Config.apBuyMaxSec = v));
        p.add(ParamScreen.num("Обновление поиска: от (сек)",
                "Нижняя граница случайного интервала повторного поиска, когда подходящих лотов нет.",
                1, 3600, () -> Config.apSearchMinSec, v -> Config.apSearchMinSec = v));
        p.add(ParamScreen.num("Обновление поиска: до (сек)",
                "Верхняя граница случайного интервала повторного поиска.",
                1, 3600, () -> Config.apSearchMaxSec, v -> Config.apSearchMaxSec = v));
        p.add(ParamScreen.num("Пауза между фазами: от (сек)",
                "Нижняя граница паузы между покупкой и продажей и между партиями продажи.",
                0, 3600, () -> Config.apPauseMinSec, v -> Config.apPauseMinSec = v));
        p.add(ParamScreen.num("Пауза между фазами: до (сек)",
                "Верхняя граница паузы между фазами.",
                0, 3600, () -> Config.apPauseMaxSec, v -> Config.apPauseMaxSec = v));
        p.add(ParamScreen.num("Случайность задержек: от (%)",
                "Нижняя граница процента, на который «плавают» все мелкие задержки.",
                0, 90, () -> Config.apJitterMin, v -> Config.apJitterMin = v));
        p.add(ParamScreen.num("Случайность задержек: до (%)",
                "Верхняя граница процента случайности задержек.",
                0, 90, () -> Config.apJitterMax, v -> Config.apJitterMax = v));
        p.add(ParamScreen.num("Андеркат: от (%)",
                "Нижняя граница того, на сколько процентов дешевле самой низкой цены выставлять купленное.",
                0, 50, () -> Config.apUndercutMinPct, v -> Config.apUndercutMinPct = v));
        p.add(ParamScreen.num("Андеркат: до (%)",
                "Верхняя граница андеркат-процента.",
                0, 50, () -> Config.apUndercutMaxPct, v -> Config.apUndercutMaxPct = v));
        p.add(ParamScreen.num("Наценка без конкурентов (%)",
                "Если на аукционе нет других таких лотов, цена продажи = средняя цена покупки плюс этот процент.",
                0, 500, () -> Config.apNoCompMarkup, v -> Config.apNoCompMarkup = v));
        p.add(ParamScreen.num("Мин. прибыль (%)",
                "Цена продажи не ниже средней цены покупки плюс этот процент. Защита от продажи в убыток.",
                0, 1000, () -> Config.apMinProfitPercent, v -> Config.apMinProfitPercent = v));
        p.add(ParamScreen.num("Менять настройки: от (сек)",
                "Как часто автопилот заново выбирает случайные тайминги: нижняя граница интервала.",
                10, 86400, () -> Config.apRerollMinSec, v -> Config.apRerollMinSec = v));
        p.add(ParamScreen.num("Менять настройки: до (сек)",
                "Верхняя граница интервала смены настроек.",
                10, 86400, () -> Config.apRerollMaxSec, v -> Config.apRerollMaxSec = v));
        return new ParamScreen(parent, "Диапазоны автопилота MotionBlur", p, List.of(), null);
    }
}
