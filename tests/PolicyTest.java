package io.github.callmebakugo.leaftranslate;

final class PolicyTest {
    private static int tests;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Failed case " + (tests + 1));
        tests++;
    }

    public static void main(String[] args) {
        for (String host : new String[]{Policy.TRANSLATE, Policy.ACCOUNT, Policy.VERIFY}) {
            check(host.equals(Policy.host("https", host, true)));
            check(host.equals(Policy.host("https", host + ":443", false)));
            check(Policy.host("http", host, true) == null);
        }
        for (String host : new String[]{"account-api.proton.me", "lumo-api.proton.me",
                "translate-api.proton.me", "zrh-storage.proton.me", "fra-storage.proton.me",
                "osl-storage.proton.me"}) {
            check(host.equals(Policy.host("https", host, false)));
            check(Policy.host("https", host, true) == null);
        }
        for (String host : new String[]{null, "", "proton.me", "mail.proton.me", "reports.proton.me",
                "translate.proton.me.example.org", "example.org@account.proton.me",
                "translate.proton.me@evil.org", "bad.proton.me", "fooaccount.proton.me",
                "translate.proton.me:80", "translate.proton.me:443:443", "translate.proton.me.",
                "%74ranslate.proton.me", "translate.proton.me%2f", "translate.proton.me\\@bad.org",
                "translate.proton.me:8080", "127.0.0.1", "evil.org#translate.proton.me"}) {
            check(Policy.host("https", host, false) == null);
        }
        for (String scheme : new String[]{null, "content", "file", "data", "javascript", "intent", "blob", "ftp"})
            check(Policy.host(scheme, Policy.ACCOUNT, true) == null);
        for (String path : new String[]{"/api/data/v1/metrics", "/api/data/v1/telemetry",
                "/client/metrics", "/api/core/v4/reports/sentry/api/23/envelope/",
                "/api/data/v1/stats/multiple", "/api/data/v1/stats", "/reports/csp", "/analytics",
                "/api/data/v2/Telemetry/"})
            check(Policy.report(path));
        for (String path : new String[]{null, "/", "/api/ai/v1/chat/completions", "/authorize",
                "/api/auth/v4/sessions", "/challenge/v5/html", "/assets/static/index.js",
                "/api/core/v4/settings/crashreports", "/api/core/v4/settings/telemetry"})
            check(!Policy.report(path));
        System.out.println(tests + " policy checks passed");
    }
}
