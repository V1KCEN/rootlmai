package com.example.examplemod.rootimpact.compat.avatar;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure rules of Raava's selection (no Minecraft/Avatar types): request phrases and the application window. */
public final class RaavaSelection {
    public static final int MIN_TRUST = 8;
    public static final int WINDOW_TICKS = 100;

    /** Whole-message match, so negations ("don't choose me") and questions about choosing do not count. */
    private static final Set<String> REQUESTS = Set.of(
            "choose me", "pick me", "select me", "choose me as your host", "choose me as the avatar",
            "take me as your host", "let me be your host", "let me be the avatar", "make me the avatar",
            "i want to be the avatar", "i want to be your host",
            "выбери меня", "избери меня", "возьми меня", "выбери меня своим носителем",
            "выбери меня аватаром", "сделай меня аватаром", "позволь мне стать аватаром",
            "позволь мне быть твоим носителем", "я хочу стать аватаром", "я хочу быть твоим носителем",
            "хочу стать аватаром", "хочу быть твоим носителем");

    /** Words that may surround a request without changing its meaning. */
    private static final Set<String> FILLER = Set.of(
            "raava", "please", "oh", "раава", "рава", "пожалуйста", "прошу", "о", "же");

    private static final Pattern WORD_TOKENS = Pattern.compile("[\\p{L}\\p{Nd}]+");

    /**
     * Avatar 0.1.0 strips every non-ASCII letter before scoring SpiritMind.heart().
     * Replace recognized Russian trigger words in-place with their original English equivalents.
     * This preserves word order and nearby negation modifiers. The hook is injected only into Raava's
     * scoring path; Vaatu and intent parsing remain untouched.
     */
    public static String withRussianHeartTriggers(String message) {
        if (message == null || message.isBlank()) return message;
        String normalized = message.toLowerCase(Locale.ROOT).replace('ё', 'е');
        Matcher matcher = WORD_TOKENS.matcher(normalized);
        StringBuffer mapped = new StringBuffer();
        while (matcher.find()) {
            String word = matcher.group();
            String alias = russianHeartAlias(word);
            if (alias == null && containsCyrillic(word)) alias = "x";
            if (alias != null) matcher.appendReplacement(mapped, Matcher.quoteReplacement(alias));
        }
        matcher.appendTail(mapped);
        return mapped.toString();
    }

    private static String russianHeartAlias(String word) {
        // Positive LIGHT terms.
        if (starts(word, "баланс") || starts(word, "равновес")) return "balance";
        if (starts(word, "мирн")) return "peaceful";
        if (starts(word, "миров")) return "world";
        if (starts(word, "мир") || starts(word, "покой")) return "peace";
        if (starts(word, "гармон")) return "harmony";
        if (starts(word, "свет")) return "light";
        if (starts(word, "защит") || starts(word, "оберег")) return "protect";
        if (starts(word, "оборон")) return "defend";
        if (starts(word, "помощ") || starts(word, "помог")) return "help";
        if (starts(word, "исцел") || starts(word, "леч") || starts(word, "вылеч")) return "heal";
        if (starts(word, "добр")) return "kindness";
        if (starts(word, "сострад")) return "compassion";
        if (starts(word, "милосерд") || starts(word, "милост")) return "mercy";
        if (starts(word, "прощ")) return "forgive";
        if (starts(word, "нежн") || starts(word, "крот")) return "gentle";
        if (starts(word, "смир")) return "humility";
        if (starts(word, "жертв")) return "sacrifice";
        if (starts(word, "друг")) return "friends";
        if (word.equals("все") || word.equals("всё") || starts(word, "всех") || starts(word, "всем")
                || starts(word, "кажд")) return "everyone";
        if (starts(word, "вмест")) return "together";
        if (starts(word, "един")) return "unity";
        if (starts(word, "объедин")) return "unite";
        if (starts(word, "друж")) return "friend";
        if (starts(word, "забот")) return "care";
        if (starts(word, "надежд")) return "hope";
        if (starts(word, "направ") || starts(word, "руковод")) return "guide";
        if (starts(word, "уч") || starts(word, "позна")) return "learn";
        if (starts(word, "слуш")) return "listen";
        if (starts(word, "дух")) return "spirits";
        if (starts(word, "жизн")) return "lives";
        if (starts(word, "спас") || starts(word, "сохран")) return "save";
        if (starts(word, "укры")) return "shelter";
        if (starts(word, "природ")) return "nature";
        if (starts(word, "люб")) return "love";
        if (starts(word, "бескорыст")) return "selfless";
        if (starts(word, "чест")) return "honest";
        if (starts(word, "истин") || starts(word, "правд")) return "truth";
        if (starts(word, "мудр")) return "wisdom";
        if (starts(word, "терпен")) return "patience";
        if (starts(word, "терпел")) return "patient";
        if (starts(word, "спокой")) return "calm";
        if (starts(word, "поряд")) return "order";
        if (starts(word, "люд")) return "people";
        if (starts(word, "невин")) return "innocent";
        if (starts(word, "безопас")) return "safety";
        // Existing SHADOW / CHAOS terms: preserve Avatar's original negative scoring in Russian too.
        if (starts(word, "власт")) return "power";
        if (starts(word, "мощ")) return "powerful";
        if (starts(word, "сильнейш")) return "strongest";
        if (starts(word, "сил")) return "strength";
        if (starts(word, "правител")) return "ruler";
        if (starts(word, "править") || starts(word, "правлен") || starts(word, "управл")) return "rule";
        if (starts(word, "контрол")) return "control";
        if (starts(word, "покор")) return "conquer";
        if (starts(word, "уничтож")) return "destroy";
        if (starts(word, "разруш")) return "destruction";
        if (starts(word, "убийств")) return "murder";
        if (starts(word, "убив") || starts(word, "убий")) return "kill";
        if (starts(word, "месть") || starts(word, "мести") || starts(word, "местью") || starts(word, "мст")) return "revenge";
        if (starts(word, "войн")) return "war";
        if (starts(word, "ненав")) return "hate";
        if (starts(word, "жадн") || starts(word, "алч")) return "greed";
        if (starts(word, "слав")) return "glory";
        if (starts(word, "известн") || starts(word, "знаменит")) return "fame";
        if (starts(word, "богат")) return "wealth";
        if (starts(word, "господств")) return "dominate";
        if (starts(word, "сокруш")) return "crush";
        if (starts(word, "поработ")) return "enslave";
        if (starts(word, "сжиг") || starts(word, "жечь")) return "burn";
        if (starts(word, "оруж")) return "weapon";
        if (starts(word, "непобед")) return "unstoppable";
        if (starts(word, "неуязв")) return "invincible";
        if (starts(word, "бессмерт")) return "immortal";
        if (starts(word, "поклон")) return "worship";
        if (starts(word, "хаос")) return "chaos";
        if (starts(word, "темнот") || starts(word, "тьм")) return "darkness";
        if (starts(word, "зл")) return "evil";
        // Existing AGAINST modifiers allow phrases such as «не убивай», «без войны» and «против зла».
        if (word.equals("не") || word.equals("нет") || word.equals("ни")) return "no";
        if (word.equals("без")) return "without";
        if (word.equals("против")) return "against";
        if (word.equals("от") || word.equals("из")) return "from";
        if (starts(word, "никогда")) return "never";
        if (starts(word, "останов")) return "stop";
        if (starts(word, "прекрат") || starts(word, "законч")) return "end";
        if (starts(word, "побей") || starts(word, "побить")) return "beat";
        if (starts(word, "побед")) return "defeat";
        if (starts(word, "сраж") || starts(word, "драт")) return "fight";
        if (starts(word, "запечат")) return "seal";
        if (starts(word, "изгон") || starts(word, "изгна")) return "banish";
        if (starts(word, "выдвор")) return "drive";
        if (starts(word, "преодол")) return "overcome";
        if (starts(word, "сопротив")) return "resist";
        return null;
    }

    private static boolean containsCyrillic(String word) {
        return word.codePoints().anyMatch(codePoint -> codePoint >= 0x0400 && codePoint <= 0x052F);
    }

    private static boolean starts(String word, String stem) {
        return word.startsWith(stem);
    }

    public static boolean isRequest(String message) {
        if (message == null) return false;
        String text = message.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("[^\\p{L}\\p{Nd}]+", " ");
        StringBuilder kept = new StringBuilder();
        for (String word : text.trim().split(" ")) {
            if (!FILLER.contains(word)) kept.append(kept.isEmpty() ? "" : " ").append(word);
        }
        return REQUESTS.contains(kept.toString());
    }

    /** One application window. Insertion order is the tie-break; repeats keep the first position. */
    public static final class Window<K> {
        private final long end;
        private final Set<K> applicants = new LinkedHashSet<>();

        public Window(long now) { end = now + WINDOW_TICKS; }
        public void add(K applicant) { applicants.add(applicant); }
        public boolean due(long now) { return now >= end; }
        /** The spirit stopped ticking (unloaded) long enough for the requests to be stale. */
        public boolean stale(long now) { return now > end + 20; }

        /** @param trust current trust, or a value below {@link #MIN_TRUST} for an ineligible applicant */
        public K winner(ToIntFunction<K> trust) {
            K best = null;
            int bestTrust = MIN_TRUST - 1;
            for (K applicant : applicants) {
                int value = trust.applyAsInt(applicant);
                if (value > bestTrust) {
                    best = applicant;
                    bestTrust = value;
                }
            }
            return best;
        }
    }

    private RaavaSelection() {}
}
