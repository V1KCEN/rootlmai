package com.example.examplemod.rootimpact.compat.avatar;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pure dialogue rules of one player's audience with Koh (no Minecraft/Avatar types).
 * INTRODUCED -(answer request)-> RIDDLE -(right word)-> QUESTIONS -> FINISHED; a wrong word means FIGHT.
 */
public final class KohDialogue {
    public enum State { INTRODUCED, RIDDLE, QUESTIONS, FINISHED }

    /** PASS = no custom response; ROOT IMPACT consumes audience chat silently. */
    public enum Effect { PASS, SAY, FIGHT, CHALLENGE, FAREWELL, END }

    public record Reply(Effect effect, List<String> lines) {}

    private static final Reply PASS = new Reply(Effect.PASS, List.of());

    /** Declaration order is matching priority: specific subjects before broad ones. */
    public enum Topic {
        JOKE(false, "^сосал[аи]?$", "^did you suck( it)?$"),
        CHEAT_DEATH(false, "обмануть смерть", "избежать смерти", "тотем", "cheat(ing)? death", "totem"),
        DEATH(false, "смерт[ьи]", "умира", "умер", "воскре", "возрожд", "\\bdeath\\b", "\\bdie[sd]?\\b", "resurrect", "respawn"),
        ALOGEN(true, "алоген", "alogen"),
        GOD(true, "\\bбог(а|у|ом|е|и|ов)?\\b", "божеств", "\\bgods?\\b"),
        REMOVE_MAGIC(true, "(убрать|забрать|лишить|отнять|избавить|заблокировать|перекрыть)\\b.*маги",
                "(remove|take away|block|strip|get rid of)\\b.*magic"),
        NO_MAGIC(false, "без маги", "проклят", "неодаренн", "without magic", "non ?benders?", "ungifted", "cursed ones"),
        VINES(false, "\\bлоз(а|ы|у|е|ой|ам|ами|ах)?\\b", "лиан", "\\bvines?\\b"),
        END_PORTAL(false, "портал.*\\b(энд|эндер|край|края)\\b", "\\b(энд|эндер)[ -]?портал", "крепост", "\\bend portal\\b",
                "stronghold"),
        FORGE(false, "кузн", "\\bковать\\b", "выковать", "\\bforg(e|es|ing)\\b", "smithing"),
        FOOD(false, "порч.*(еда|еды|пищ)", "(еда|пища).*порт", "портится", "гнил.*ед", "food.*(spoil|rot)", "(spoil|rot).*food"),
        BUFFS(false, "усил.*(стихи|огонь|огня|вода|воды|земл|воздух)", "(стихи|огонь|вода|земля|воздух).*усил",
                "\\bбаф", "\\bbuffs?\\b", "(boost|strengthen|empower).*(fire|water|earth|air|element)"),
        ELEMENTS(false, "(какая|какие).*стихи.*(сильн|лучш)", "(сильнейш|лучш).*стихи", "сила стихи",
                "(strongest|best|stronger) element", "element.*(stronger|strongest)"),
        STRONG_UNKNOWN(false, "сильн.*(противник|враг|соперник)", "(противник|враг|соперник).*сильн", "незнаком",
                "(strong|stronger).*(opponent|enemy)", "unknown (opponent|enemy)"),
        CHERV(false, "\\bчерв", "\\bcherv\\b", "\\bworm\\b"),
        SIGILS(false, "сигил", "sigil", "инсигни", "знак[и ] отличия", "нашивк", "insignia");

        final boolean twoStage;
        private final Pattern pattern;

        Topic(boolean twoStage, String... patterns) {
            this.twoStage = twoStage;
            this.pattern = Pattern.compile(String.join("|", patterns), Pattern.UNICODE_CHARACTER_CLASS);
        }

        public static Topic of(String normalized) {
            for (Topic topic : values()) {
                if (topic.pattern.matcher(normalized).find()) return topic;
            }
            return null;
        }
    }

    /** Explicit accepted forms per riddle word: power, fear, strength, will, light. No fuzzy matching. */
    private static final List<Set<String>> ANSWERS = List.of(
            words("власть власти властный властная властное господство господства контроль контроля влияние влияния"
                    + " подчинение подчинения авторитет авторитета превосходство превосходства приказ приказы приказа"
                    + " закон законы закона dominance domination control influence submission obedience authority"
                    + " superiority command order law power"),
            words("страх страха страшно боязнь боязни испуг испуга ужас ужаса тревога тревоги паника паники"
                    + " угроза угрозы опасность опасности неизвестность неизвестности"
                    + " беспомощность беспомощности инстинкт инстинкты подавление подавления выживание выживания"
                    + " fear terror horror dread anxiety panic threat danger unknown helplessness instinct suppression survival"),
            words("сила силы сильный сильная сильное мощь мощи могущество могущества энергия энергии превосходство"
                    + " превосходства давление давления стойкость стойкости разрушение разрушения влияние влияния"
                    + " might power energy superiority pressure strength endurance resilience destruction influence"),
            words("воля воли воле волю решимость решимости свобода свободы выбор выбора стремление стремления упорство упорства"
                    + " независимость независимости самообладание самообладания намерение намерения дух духа"
                    + " сопротивление сопротивления determination resolve freedom choice aspiration persistence"
                    + " perseverance independence composure intention intent spirit resistance will willpower"),
            words("свет света свету свете светом светлый сияние сияния просветление просветления истина истины надежда надежды жизнь жизни чистота чистоты"
                    + " знание знания тепло тепла просвещение просвещения откровение откровения божественность"
                    + " божественности radiance shine enlightenment truth hope life purity knowledge warmth revelation divinity light"));
    public static final List<String> RIDDLES = List.of("power", "fear", "strength", "will", "light");

    private static final Set<String> ASK = Set.of("answer my question", "answer my questions", "answer the question",
            "answer the questions", "answers", "i want answers", "ответ на вопрос", "ответ на вопросы", "ответы",
            "ответь на мой вопрос", "ответь на вопрос", "ответь на вопросы", "ответь на мои вопросы", "мне нужны ответы",
            "я хочу ответы", "хочу ответы",
            "i m looking for answers", "i need to ask you something", "i ve come seeking knowledge",
            "i want to hear the truth", "there are things i need to understand",
            "я ищу ответы", "мне нужно кое что спросить", "я пришел за знаниями",
            "я хочу услышать правду", "мне нужно многое понять");
    private static final Set<String> GOODBYE = Set.of(
            "bye", "goodbye", "farewell", "see you", "see you later",
            "прощай", "прощайте", "пока", "до свидания", "я ухожу", "мне пора");
    private static final Set<String> ORIGINAL_SMALL_TALK = Set.of(
            "bye", "goodbye", "farewell", "see you", "fight me", "hello", "hi", "hey",
            "good morning", "good afternoon", "good evening", "привет", "здравствуй", "здравствуйте",
            "добрый день", "доброе утро", "добрый вечер", "хай", "здорово");
    private static final Set<String> FIGHT = Set.of(
            "fight", "fight me", "challenge", "i challenge you", "come fight me",
            "бой", "битва", "сражение", "сразись со мной", "дерись со мной",
            "хочу сражаться", "я хочу сражаться", "хочу драться", "я хочу драться", "я вызываю тебя",
            "бросаю тебе вызов", "я бросаю тебе вызов",
            "i came to test my strength", "let us settle this in combat", "i have come to fight you", "face me", "face me koh",
            "я хочу проверить свою силу", "давай решим это в бою", "я пришел сразиться с тобой",
            "встань против меня");
    private static final Set<String> MORE = Set.of("еще", "расскажи еще", "подробнее", "расскажи подробнее", "дальше",
            "продолжай", "и что дальше", "почему", "а почему", "more", "tell me more", "go on", "continue", "why");
    private static final Set<String> FILLER = Set.of("koh", "ко", "кох", "please", "пожалуйста");

    private State state = State.INTRODUCED;
    private final int riddle;
    private final int limit;
    private final int answerChoiceIndex;
    private final int fightChoiceIndex;
    private int used;
    private final Set<Topic> asked = EnumSet.noneOf(Topic.class);
    private final Set<Topic> completed = EnumSet.noneOf(Topic.class);
    private Topic pending;

    /** @param riddle 0..4, @param limit 1..3 */
    public KohDialogue(int riddle, int limit, int answerChoiceIndex, int fightChoiceIndex) {
        this.riddle = riddle;
        this.limit = limit;
        this.answerChoiceIndex = answerChoiceIndex;
        this.fightChoiceIndex = fightChoiceIndex;
    }

    public State state() { return state; }
    public int answerChoiceIndex() { return answerChoiceIndex; }
    public int fightChoiceIndex() { return fightChoiceIndex; }

    public static String normalize(String message) {
        StringBuilder out = new StringBuilder();
        String text = message.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("[^\\p{L}\\p{Nd}]+", " ").trim();
        for (String word : text.split(" ")) {
            if (!FILLER.contains(word)) out.append(out.isEmpty() ? "" : " ").append(word);
        }
        return out.toString();
    }

    /** An answer request or a listed subject. */
    public static boolean isRequest(String message) {
        String text = normalize(message);
        return ASK.contains(text) || Topic.of(text) != null;
    }

    public Reply hear(String message) {
        String text = normalize(message);
        if (text.isEmpty() || state == State.FINISHED) return PASS;
        if (GOODBYE.contains(text)) return reply(Effect.FAREWELL);
        if (FIGHT.contains(text)) return reply(Effect.CHALLENGE);
        if (state == State.RIDDLE) return riddle(text);
        if (ASK.contains(text)) {
            if (state == State.QUESTIONS) return reply(Effect.SAY, "name_question");
            state = State.RIDDLE;
            return reply(Effect.SAY, "riddle.intro", "riddle." + RIDDLES.get(riddle));
        }
        return state == State.QUESTIONS ? question(text) : PASS;
    }

    private Reply riddle(String text) {
        if (ANSWERS.get(riddle).contains(text)) {
            state = State.QUESTIONS;
            return reply(Effect.SAY, "name_question");
        }
        if (ASK.contains(text)) return reply(Effect.SAY, "riddle." + RIDDLES.get(riddle));
        // Small talk and longer sentences are not mistaken for one-word riddle answers.
        boolean original = ORIGINAL_SMALL_TALK.contains(text);
        if (original || text.split(" ").length > 2) return PASS;
        state = State.FINISHED;
        return reply(Effect.FIGHT, "wrong");
    }

    private Reply question(String text) {
        Topic topic = MORE.contains(text) ? pending : Topic.of(text);
        if (topic == null) return PASS;
        String key = "topic." + topic.name().toLowerCase(Locale.ROOT);
        boolean followUp = asked.contains(topic);
        if (followUp) {
            if (!topic.twoStage || completed.contains(topic)) return reply(Effect.SAY, "already");
            completed.add(topic);
            if (pending == topic) pending = null;
            return answer(key + ".2");
        }
        if (used >= limit) return finish();
        used++;
        asked.add(topic);
        if (topic.twoStage) pending = topic;
        return answer(topic.twoStage ? key + ".1" : key);
    }

    /** The audience ends after the last permitted answer, unless its second part can still be asked. */
    private Reply answer(String key) {
        if (used < limit || pending != null && lastIsPending(key)) {
            return reply(Effect.SAY, key);
        }
        state = State.FINISHED;
        return reply(Effect.END, key, "bored");
    }

    private boolean lastIsPending(String key) {
        return key.equals("topic." + pending.name().toLowerCase(Locale.ROOT) + ".1");
    }

    private Reply finish() {
        state = State.FINISHED;
        return reply(Effect.END, "bored");
    }

    private static Reply reply(Effect effect, String... lines) {
        return new Reply(effect, List.of(lines));
    }

    private static Set<String> words(String list) {
        return Set.of(list.split(" "));
    }
}
