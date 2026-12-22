package io.github.callmebakugo.leaftranslate;

import java.util.Locale;

/** Match the visible destination language. Never guess from source text or use a network fallback. */
final class SpeechRules {
    private SpeechRules() {}

    static String language(String label, Locale ui) {
        switch (label) {
            case "British English": case "English (UK)": return "en-GB";
            case "English (US)": return "en-US";
            case "Brazilian Portuguese": case "Portuguese (Brazil)": return "pt-BR";
            case "Chinese (Simplified)": case "Simplified Chinese": return "zh-CN";
            case "Chinese (Traditional)": case "Traditional Chinese": return "zh-TW";
            case "Azeri": return "az";
            case "Bangla": return "bn";
            case "Filipino": return "fil";
            default:
                for (String code : Locale.getISOLanguages()) {
                    Locale locale = Locale.forLanguageTag(code);
                    if (label.equalsIgnoreCase(locale.getDisplayLanguage(ui))
                            || label.equalsIgnoreCase(locale.getDisplayLanguage(Locale.ENGLISH)))
                        return locale.getLanguage();
                }
                return "";
        }
    }

    static int rank(Locale locale, Locale requested, boolean network, boolean missing) {
        if (network || missing || locale == null || requested.getLanguage().isEmpty()) return -1;
        String code = locale.getLanguage();
        boolean same = code.equals(requested.getLanguage())
                || ("fil".equals(requested.getLanguage()) && "tl".equals(code))
                || ("zh".equals(requested.getLanguage()) && "cmn".equals(code));
        if (!same) return -1;
        if (!requested.getCountry().isEmpty() && requested.getCountry().equals(locale.getCountry())) return 4;
        if (locale.equals(Locale.getDefault())) return 3;
        if (locale.getVariant().isEmpty() && locale.getCountry().isEmpty()) return 2;
        return 1;
    }

    // Respect Android's length limit without cutting through a surrogate pair.
    static int end(String text, int start, int limit) {
        int cut = Math.min(start + limit, text.length());
        if (cut == text.length()) return cut;
        for (int i = cut; i > start + limit / 2; i--)
            if (Character.isWhitespace(text.charAt(i - 1))) return i;
        return Character.isHighSurrogate(text.charAt(cut - 1)) ? cut - 1 : cut;
    }
}
