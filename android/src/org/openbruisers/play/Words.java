package org.openbruisers.play;

/** Turns what the engine says into something readable. Knows nothing of Android, so it can be tested. */
final class Words {
    private Words() {}

    static boolean isError(String text) {
        return text.contains("ERROR in") || text.contains("FATAL ERROR") || text.contains("Error in function");
    }

    /** The engine's rulers and empty lines are left out. */
    static String tidy(String text) {
        StringBuilder out = new StringBuilder();
        for (String line : text.replace("\r", "").split("\n")) {
            String t = line.trim().replaceAll("[#_]{4,}", "").trim();
            if (!t.isEmpty()) out.append(out.length() == 0 ? "" : "\n").append(t);
        }
        return out.toString();
    }
}
