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

    static final String CLIENT_ID = "337423990300-18nmjhdru4rjiprln5itrgicrpqabi9u.apps.googleusercontent.com";

    static final String SCRIPT_URL =
            "https://script.google.com/macros/s/AKfycby1b922xkMAOVeNAm42ExhQvKOFOv6mlWYqcL1NQ_365QHbo1_5tqAkHhq2vpVPfpyooRGg/exec";

    static String clientIdOverride;
    static String scriptUrlOverride;

    static String clientId() { return clientIdOverride != null ? clientIdOverride : CLIENT_ID; }

    static String scriptUrl() { return scriptUrlOverride != null ? scriptUrlOverride : SCRIPT_URL; }

    /** True when the app can actually sign someone in. */
    static boolean canSignIn() { return !clientId().trim().isEmpty(); }

    /** True when the app can actually deliver feedback. */
    static boolean canSend() { return !scriptUrl().trim().isEmpty(); }
}
