package com.fernandozalazar.iosnotes;

import java.util.Locale;

/** Modelo de una nota. Serializado a JSON por NoteStore. */
public class Note {
    private static long idCounter = System.currentTimeMillis();

    public long id;
    public String title = "";
    public String body = "";
    public long createdAt;
    public long modifiedAt;
    public boolean pinned;
    public long pinnedAt;
    public boolean trashed;
    public long trashedAt;
    /** Nombre de fichero dentro de files/voice/, vacío si no hay voz adjunta. */
    public String audioFile = "";
    public long audioDurationMs;

    public Note() {
        synchronized (Note.class) {
            long now = System.currentTimeMillis();
            idCounter = Math.max(idCounter + 1, now);
            id = idCounter;
        }
        createdAt = System.currentTimeMillis();
        modifiedAt = createdAt;
    }

    public boolean hasAudio() {
        return audioFile != null && audioFile.length() > 0;
    }

    public boolean isEmptyContent() {
        return safe(title).trim().length() == 0
                && safe(body).trim().length() == 0
                && !hasAudio();
    }

    /** Título visible en la lista: campo título, o primera línea del cuerpo. */
    public String displayTitle() {
        String t = firstNonEmptyLine(title);
        if (t.length() > 0) return t;
        String b = firstNonEmptyLine(body);
        if (b.length() > 0) return b;
        if (hasAudio()) return "Nota de voz";
        return "Nueva nota";
    }

    /** Extracto de una línea para la segunda fila de la lista. */
    public String excerpt() {
        if (safe(title).trim().length() > 0) {
            return firstNonEmptyLine(body);
        }
        String[] lines = safe(body).split("\n");
        boolean skippedFirst = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].replace("\r", "").trim();
            if (line.length() == 0) continue;
            if (!skippedFirst) {
                skippedFirst = true;
                continue;
            }
            return line;
        }
        if (hasAudio()) return "Nota de voz";
        return "";
    }

    public static String firstNonEmptyLine(String s) {
        if (s == null) return "";
        String[] lines = s.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].replace("\r", "").trim();
            if (line.length() > 0) return line;
        }
        return "";
    }

    public static String safe(String s) {
        return s == null ? "" : s;
    }

    public static String formatDuration(long ms) {
        if (ms < 0) ms = 0;
        long totalSeconds = ms / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format(Locale.US, "%d:%02d", minutes, seconds);
    }
}
