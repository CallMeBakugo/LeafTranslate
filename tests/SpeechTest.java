package io.github.callmebakugo.leaftranslate;

import java.util.Locale;

final class SpeechTest {
    static void check(boolean pass) {
        if (!pass) throw new AssertionError("Speech test failed");
    }
    public static void main(String[] args) {
        Locale vi = Locale.forLanguageTag("vi-VN");
        check("vi".equals(SpeechRules.language("Vietnamese", Locale.US)));
        check("vi".equals(SpeechRules.language("Tiếng Việt", vi)));
        check("en".equals(SpeechRules.language("English", Locale.US)));
        check("en-GB".equals(SpeechRules.language("British English", Locale.US)));
        check("".equals(SpeechRules.language("Unknown", Locale.US)));
        check(SpeechRules.rank(vi, vi, false, false) > 0);
        check(SpeechRules.rank(vi, vi, true, false) < 0);
        check(SpeechRules.rank(vi, vi, false, true) < 0);
        check(SpeechRules.rank(Locale.US, vi, false, false) < 0);
        check(SpeechRules.rank(Locale.UK, Locale.UK, false, false) >
                SpeechRules.rank(Locale.US, Locale.UK, false, false));
        check(SpeechRules.rank(Locale.US, Locale.ROOT, false, false) < 0);
        String s = "Xin chào 👋".repeat(1500);
        for (int i = 0; i < s.length();) {
            int end = SpeechRules.end(s, i, 83);
            check(end > i && end <= i + 83 && !Character.isHighSurrogate(s.charAt(end - 1)));
            i = end;
        }
        check(SpeechRules.end("01234👋67", 0, 6) == 5);
        System.out.println("Voice selection and long-text checks passed");
    }
}
