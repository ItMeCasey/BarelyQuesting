package com.itmecasey.barelyquesting.core;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lengths of time as people write them: {@code 1d 2h 30m 10s}. A bare number is seconds. */
public final class Durations {
    private static final Pattern PART = Pattern.compile("(\\d{1,9})\\s*([dhms]?)");
    private static final Pattern WHOLE = Pattern.compile("(\\s*\\d{1,9}\\s*[dhms]?)*\\s*");

    private Durations() {
    }

    /** Seconds, or -1 when the text is not a length of time. Empty is 0. */
    public static long parse(String text) {
        String t = text.toLowerCase(java.util.Locale.ROOT);
        if (!WHOLE.matcher(t).matches()) {
            return -1;
        }
        long total = 0;
        Matcher m = PART.matcher(t);
        while (m.find()) {
            long n = Long.parseLong(m.group(1));
            total += n * (m.group(2).equals("d") ? 86400 : m.group(2).equals("h") ? 3600 : m.group(2).equals("m") ? 60 : 1);
        }
        return total;
    }

    public static String format(long seconds) {
        if (seconds <= 0) {
            return "0s";
        }
        StringBuilder b = new StringBuilder();
        long[] size = {86400, 3600, 60, 1};
        String unit = "dhms";
        for (int i = 0; i < 4; i++) {
            long n = seconds / size[i];
            seconds %= size[i];
            if (n > 0) {
                b.append(b.length() == 0 ? "" : " ").append(n).append(unit.charAt(i));
            }
        }
        return b.toString();
    }
}
