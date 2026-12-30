package com.parekoy.android;

/**
 * 2.20.1: where feedback goes, and which Google project the sign-in belongs to.
 *
 * Both values come from Walter's own Google account and are not secrets:
 *  - CLIENT_ID is the Android OAuth client ID from the Google Cloud project, made for this package
 *    name and the release certificate's SHA-1.
 *  - SCRIPT_URL is the Apps Script web app that receives the feedback and emails it to the
 *    co-developers. It is the only address the app ever posts to.
 *
 * The two overrides exist for the tests only: a test can pretend the app is not set up yet.
 */
final class FeedbackConfig {
    private FeedbackConfig() { }

    /** The Android OAuth client: this is what lets this package name, signed with this
     *  certificate, talk to Google. It cannot be used as the audience for an ID token. */
    static final String CLIENT_ID = "337423990300-18nmjhdru4rjiprln5itrgicrpqabi9u.apps.googleusercontent.com";

    /**
     * 2.20.4: the WEB application client ID from the same Google Cloud project. Credential
     * Manager's Google ID flow needs this one as its server client ID - Google's own guide says
     * setServerClientId takes the web client ID - and the ID token it returns has this client as
     * its audience, which is what the script checks. Empty until Walter makes it.
     */
    static final String WEB_CLIENT_ID = "337423990300-riog1s4otrjvlb6bmde5ct3vovmv5170.apps.googleusercontent.com";

    static final String SCRIPT_URL =
            "https://script.google.com/macros/s/AKfycby1b922xkMAOVeNAm42ExhQvKOFOv6mlWYqcL1NQ_365QHbo1_5tqAkHhq2vpVPfpyooRGg/exec";

    /**
     * 2.20.3: the app's owner. Only this signed-in Google address sees Co-developers in More
     * options, because only he can change where feedback goes. Not a secret, just an address.
     */
    static String clientIdOverride;
    static String webClientIdOverride;
    static String scriptUrlOverride;

    static String clientId() { return clientIdOverride != null ? clientIdOverride : CLIENT_ID; }

    static String webClientId() { return webClientIdOverride != null ? webClientIdOverride : WEB_CLIENT_ID; }

    static String scriptUrl() { return scriptUrlOverride != null ? scriptUrlOverride : SCRIPT_URL; }

    /** True when the signed-in Google address is the app's owner (the address in strings.xml). */
    static boolean isOwner(android.content.Context c) {
        if (c == null) return false;
        String e = GoogleSignIn.email(c);
        if (e.isEmpty()) return false;
        String owner = c.getString(R.string.owner_email).trim();
        return !owner.isEmpty() && e.equalsIgnoreCase(owner);
    }

    /** True when the app can actually sign someone in: that needs the web client ID. */
    static boolean canSignIn() { return !webClientId().trim().isEmpty(); }

    /** True when the Android client exists, so the package and certificate are registered. */
    static boolean hasAndroidClient() { return !clientId().trim().isEmpty(); }

    /** True when the app can actually deliver feedback. */
    static boolean canSend() { return !scriptUrl().trim().isEmpty(); }
}
