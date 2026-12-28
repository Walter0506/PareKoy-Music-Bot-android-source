package com.parekoy.bot;

import java.util.Locale;
import java.util.Set;

/**
 * 2.18.7: what happens when a question is waiting and the person types something else.
 *
 * The bot asks a lot of questions (a playlist name, a dedication, a song request, a restart reason,
 * a yes/no, a bingo menu). Each of them used to keep whatever came next, so a command typed while
 * one was open was swallowed as its answer - on the PC bot a waiting ffmpeg question answered
 * "bingo" with "Please reply Y or N" and the game never started.
 *
 * The rule here: a question keeps the answers that are genuinely its own (yes, no, cancel, a bare
 * number), and any other message that names a command runs as that command while the question
 * stays open for its own answer afterwards.
 */
public final class Prompts {
    private Prompts() { }

    /** The first word of a message, lower case. */
    public static String firstWord(String text) {
        String t = text == null ? "" : text.trim();
        int sp = t.indexOf(' ');
        return (sp < 0 ? t : t.substring(0, sp)).toLowerCase(Locale.ROOT);
    }

    /** An answer a waiting question keeps for itself: yes, no, cancel, or a bare number. */
    public static boolean keepsAnswer(String text) {
        String w = firstWord(text);
        if (w.equals("y") || w.equals("yes") || w.equals("n") || w.equals("no")
                || w.equals("0") || w.equals("cancel") || w.equals("ok")) return true;
        if (w.isEmpty() || w.length() > 3) return false;
        for (int i = 0; i < w.length(); i++) if (!Character.isDigit(w.charAt(i))) return false;
        return true;
    }

    /** True when this message must run as a command even though a question is waiting. */
    public static boolean commandWins(String text, Set<String> knownCommands) {
        if (text == null || keepsAnswer(text)) return false;
        return knownCommands.contains(firstWord(text));
    }
}
