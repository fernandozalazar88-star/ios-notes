package com.fernandozalazar.iosnotes;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/**
 * Persistencia 100% interna y offline: JSON en filesDir/notes.json.
 * JSONObject se encarga del escapado de saltos de línea, comillas, etc.
 * Los audios viven en filesDir/voice/.
 */
public final class NoteStore {
    private static final String FILE_NAME = "notes.json";
    private static final String TMP_NAME = "notes.json.tmp";
    public static final String VOICE_DIR = "voice";
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private NoteStore() {
    }

    public static File voiceDir(Context ctx) {
        File dir = new File(ctx.getFilesDir(), VOICE_DIR);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static File audioFile(Context ctx, Note note) {
        if (note == null || !note.hasAudio()) return null;
        return new File(voiceDir(ctx), note.audioFile);
    }

    /** Borra el fichero de audio de una nota si existe. */
    public static void deleteAudioFile(Context ctx, Note note) {
        try {
            File f = audioFile(ctx, note);
            if (f != null && f.exists()) f.delete();
        } catch (Exception ignored) {
        }
    }

    public static synchronized List<Note> load(Context ctx) {
        List<Note> notes = new ArrayList<Note>();
        File file = new File(ctx.getFilesDir(), FILE_NAME);
        if (!file.exists()) return notes;
        try {
            String content = readFile(file);
            if (content == null || content.trim().length() == 0) return notes;
            JSONArray arr = new JSONArray(content);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Note n = new Note();
                n.id = o.optLong("id", n.id);
                n.title = o.optString("title", "");
                n.body = o.optString("body", "");
                n.createdAt = o.optLong("createdAt", n.createdAt);
                n.modifiedAt = o.optLong("modifiedAt", n.createdAt);
                n.pinned = o.optBoolean("pinned", false);
                n.pinnedAt = o.optLong("pinnedAt", 0);
                n.trashed = o.optBoolean("trashed", false);
                n.trashedAt = o.optLong("trashedAt", 0);
                n.audioFile = o.optString("audioFile", "");
                n.audioDurationMs = o.optLong("audioDurationMs", 0);
                notes.add(n);
            }
        } catch (Exception e) {
            // Fichero corrupto: aparta una copia y arranca vacío (no crashea).
            try {
                File corrupt = new File(ctx.getFilesDir(), "notes.corrupt.json");
                if (corrupt.exists()) corrupt.delete();
                file.renameTo(corrupt);
            } catch (Exception ignored) {
            }
            return new ArrayList<Note>();
        }
        return notes;
    }

    public static synchronized void save(Context ctx, List<Note> notes) {
        try {
            JSONArray arr = new JSONArray();
            for (int i = 0; i < notes.size(); i++) {
                Note n = notes.get(i);
                JSONObject o = new JSONObject();
                o.put("id", n.id);
                o.put("title", Note.safe(n.title));
                o.put("body", Note.safe(n.body));
                o.put("createdAt", n.createdAt);
                o.put("modifiedAt", n.modifiedAt);
                o.put("pinned", n.pinned);
                o.put("pinnedAt", n.pinnedAt);
                o.put("trashed", n.trashed);
                o.put("trashedAt", n.trashedAt);
                o.put("audioFile", Note.safe(n.audioFile));
                o.put("audioDurationMs", n.audioDurationMs);
                arr.put(o);
            }
            File tmp = new File(ctx.getFilesDir(), TMP_NAME);
            File target = new File(ctx.getFilesDir(), FILE_NAME);
            FileOutputStream fos = new FileOutputStream(tmp);
            OutputStreamWriter w = new OutputStreamWriter(fos, UTF8);
            w.write(arr.toString());
            w.flush();
            w.close();
            if (target.exists()) target.delete();
            if (!tmp.renameTo(target)) {
                // Fallback: escribir directamente en el destino.
                FileOutputStream fos2 = new FileOutputStream(target);
                OutputStreamWriter w2 = new OutputStreamWriter(fos2, UTF8);
                w2.write(arr.toString());
                w2.flush();
                w2.close();
                tmp.delete();
            }
        } catch (Exception ignored) {
            // Sin red ni telemetría: si falla el guardado, la app sigue viva.
        }
    }

    private static String readFile(File file) throws Exception {
        FileInputStream in = new FileInputStream(file);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int read;
            while ((read = in.read(buf)) != -1) {
                out.write(buf, 0, read);
            }
            return out.toString(UTF8.name());
        } finally {
            in.close();
        }
    }
}
