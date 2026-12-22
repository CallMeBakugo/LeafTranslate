package io.github.callmebakugo.leaftranslate;

import java.util.Locale;

/** Pure decisions used by both the WebView and its service worker client. */
final class Policy {
    static final String HOME = "https://translate.proton.me/";
    static final String TRANSLATE = "translate.proton.me";
    static final String ACCOUNT = "account.proton.me";
    static final String VERIFY = "verify.proton.me";

    private Policy() {}

    // Compare the whole encoded authority. Reject userinfo, escapes, suffixes and arbitrary ports.
    static String host(String scheme, String authority, boolean main) {
        if (!"https".equals(scheme) || authority == null) return null;
        if (authority.endsWith(":443")) authority = authority.substring(0, authority.length() - 4);
        switch (authority) {
            case TRANSLATE:
            case ACCOUNT:
            case VERIFY:
                return authority;
            case "account-api.proton.me":
            case "translate-api.proton.me":
            case "lumo-api.proton.me":
            case "zrh-storage.proton.me":
            case "osl-storage.proton.me":
            case "fra-storage.proton.me":
                return main ? null : authority;
            default:
                return null;
        }
    }

    static boolean report(String decodedPath) {
        if (decodedPath == null) return false;
        String path = decodedPath.toLowerCase(Locale.ROOT) + "/";
        // Leave Proton's account controls for changing telemetry preferences accessible.
        if (path.startsWith("/api/core/v4/settings/telemetry/")) return false;
        return path.contains("/telemetry/") || path.contains("/metrics/")
                || path.contains("/reports/sentry/") || path.contains("/reports/csp/")
                || path.contains("/data/v1/stats/") || path.contains("/analytics/");
    }
}
