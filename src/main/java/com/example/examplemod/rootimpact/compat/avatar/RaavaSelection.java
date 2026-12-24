package com.example.examplemod.rootimpact.compat.avatar;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.ToIntFunction;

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
