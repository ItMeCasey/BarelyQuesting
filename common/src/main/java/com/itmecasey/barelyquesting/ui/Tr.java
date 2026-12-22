package com.itmecasey.barelyquesting.ui;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Translated text. The code holds the English; its lang key is made from it ({@code "Add quest"} is
 * {@code barelyquesting.ui.add_quest}), and {@code scripts/make_lang.py} writes those keys to en_us.json.
 */
public final class Tr {
    private static final Pattern NUMBER = Pattern.compile("\\d+");
    private static final Pattern KEY = Pattern.compile("\\{([a-z0-9_-]+(?:\\.[a-z0-9_-]+)+)}");

    private Tr() {
    }

    /** The lang key of an English text. */
    public static String key(String english) {
        String slug = english.toLowerCase(Locale.ROOT).replace("%s", "x").replace("?", " question").replace("+", "plus ").replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        return "barelyquesting.ui." + slug;
    }

    /** The text in the player's language, with each {@code %s} filled in order. */
    public static String t(String english, Object... args) {
        String found = ClientEnv.Holder.get().translate(key(english));
        String out = found == null ? english : found;
        for (Object arg : args) {
            out = out.replaceFirst("%s", Matcher.quoteReplacement(String.valueOf(arg)));
        }
        return out;
    }

    /** A line the server wrote in English: a fixed text, one with a number in it, or a fixed text before a colon. */
    public static String server(String line) {
        ClientEnv env = ClientEnv.Holder.get();
        if (env.translate(key(line)) != null) {
            return t(line);
        }
        Matcher number = NUMBER.matcher(line);
        if (number.find()) {
            String shape = number.replaceFirst("%s");
            if (env.translate(key(shape)) != null) {
                return t(shape, number.group());
            }
        }
        int colon = line.indexOf(": ");
        return colon < 0 ? line : t(line.substring(0, colon)) + line.substring(colon);
    }

    /** Quest text by a pack author: {@code {some.key}} is replaced by that key's translation when a resource pack has it. */
    public static String text(String s) {
        if (s == null || s.indexOf('{') < 0) {
            return s;
        }
        return KEY.matcher(s).replaceAll(m -> {
            String found = ClientEnv.Holder.get().translate(m.group(1));
            return Matcher.quoteReplacement(found == null ? m.group() : found);
        });
    }
}
