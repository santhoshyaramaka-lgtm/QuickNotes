package com.quicknotes.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Plain SharedPreferences storage for notes.
 * No encryption — this app is for everyday non-sensitive notes.
 */
public class NoteStorage {

    private static final String PREFS_NAME          = "really_quick_notes";
    private static final String KEY_NOTES           = "notes";
    private static final String KEY_ACTIVE_NOTE_ID  = "active_note_id";
    // Fast cache — stores the active note's raw text so getActiveNote()
    // never has to parse the full JSON array on launch.
    private static final String KEY_ACTIVE_NOTE_TEXT = "active_note_text";

    private final SharedPreferences prefs;

    public NoteStorage(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** Returns all notes sorted by updatedAt descending (newest first). */
    public List<Note> getAllNotes() {
        List<Note> notes = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_NOTES, "[]"));
            // Patch the active note with the latest cached text so the list
            // is always up-to-date even if a full persist hasn't run yet.
            String cachedId   = prefs.getString(KEY_ACTIVE_NOTE_ID, null);
            String cachedText = prefs.getString(KEY_ACTIVE_NOTE_TEXT, null);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String id   = o.getString("id");
                String text = o.getString("text");
                if (id.equals(cachedId) && cachedText != null) text = cachedText;
                notes.add(new Note(id, text, o.getLong("createdAt"), o.getLong("updatedAt")));
            }
        } catch (Exception ignored) {}
        notes.sort((a, b) -> Long.compare(b.updatedAt, a.updatedAt));
        return notes;
    }

    /**
     * Fast path — reads only two plain string prefs, zero JSON parsing.
     * This is the critical launch-time call; the keyboard appears the moment
     * this returns. Falls back to a full JSON scan only on the very first
     * launch (cold cache).
     */
    public Note getActiveNote() {
        String id   = prefs.getString(KEY_ACTIVE_NOTE_ID, null);
        String text = prefs.getString(KEY_ACTIVE_NOTE_TEXT, null);
        if (id != null && text != null) {
            return new Note(id, text, 0, 0);
        }
        return getActiveNoteFull();
    }

    /** Slow path — only runs when the text cache is cold. */
    private Note getActiveNoteFull() {
        String activeId = prefs.getString(KEY_ACTIVE_NOTE_ID, null);
        if (activeId != null) {
            for (Note n : getAllNotes()) {
                if (n.id.equals(activeId)) {
                    prefs.edit().putString(KEY_ACTIVE_NOTE_TEXT, n.text).apply();
                    return n;
                }
            }
        }
        return createNewNote();
    }

    /** Creates a new blank note, makes it the active note, and returns it. */
    public Note createNewNote() {
        Note note = new Note(UUID.randomUUID().toString(), "",
                System.currentTimeMillis(), System.currentTimeMillis());
        List<Note> existing = getAllNotes();
        existing.add(0, note);
        persist(existing);
        prefs.edit()
                .putString(KEY_ACTIVE_NOTE_ID, note.id)
                .putString(KEY_ACTIVE_NOTE_TEXT, "")
                .apply();
        return note;
    }

    /**
     * Fast save — updates only the text cache, no JSON round-trip.
     * Call this from the auto-save debounce path (every 300 ms while typing).
     * The full JSON array is synced when flushSave() calls saveNote().
     */
    public void saveNoteText(Note note) {
        note.updatedAt = System.currentTimeMillis();
        if (note.id.equals(prefs.getString(KEY_ACTIVE_NOTE_ID, null))) {
            prefs.edit().putString(KEY_ACTIVE_NOTE_TEXT, note.text).apply();
        }
    }

    /** Full save — persists the entire JSON array. Call on flush/pause. */
    public void saveNote(Note note) {
        note.updatedAt = System.currentTimeMillis();
        // Keep text cache in sync.
        if (note.id.equals(prefs.getString(KEY_ACTIVE_NOTE_ID, null))) {
            prefs.edit().putString(KEY_ACTIVE_NOTE_TEXT, note.text).apply();
        }
        List<Note> notes = getAllNotes();
        boolean found = false;
        for (int i = 0; i < notes.size(); i++) {
            if (notes.get(i).id.equals(note.id)) {
                notes.set(i, note);
                found = true;
                break;
            }
        }
        if (!found) notes.add(0, note);
        persist(notes);
    }

    /** Deletes a note by id. If it was active, promotes the next note. */
    public void deleteNote(String id) {
        List<Note> notes = getAllNotes();
        notes.removeIf(n -> n.id.equals(id));
        persist(notes);
        String activeId = prefs.getString(KEY_ACTIVE_NOTE_ID, null);
        if (id.equals(activeId)) {
            String nextId   = notes.isEmpty() ? null : notes.get(0).id;
            String nextText = notes.isEmpty() ? null : notes.get(0).text;
            prefs.edit()
                    .putString(KEY_ACTIVE_NOTE_ID, nextId)
                    .putString(KEY_ACTIVE_NOTE_TEXT, nextText)
                    .apply();
        }
    }

    public void setActiveNoteId(String id) {
        // Update text cache in the same edit so the next getActiveNote()
        // fast path returns the correct text for this note.
        String text = null;
        for (Note n : getAllNotes()) {
            if (n.id.equals(id)) { text = n.text; break; }
        }
        prefs.edit()
                .putString(KEY_ACTIVE_NOTE_ID, id)
                .putString(KEY_ACTIVE_NOTE_TEXT, text)
                .apply();
    }

    public String getActiveNoteId() {
        return prefs.getString(KEY_ACTIVE_NOTE_ID, null);
    }

    private void persist(List<Note> notes) {
        try {
            JSONArray arr = new JSONArray();
            for (Note n : notes) {
                JSONObject o = new JSONObject();
                o.put("id",        n.id);
                o.put("text",      n.text);
                o.put("createdAt", n.createdAt);
                o.put("updatedAt", n.updatedAt);
                arr.put(o);
            }
            prefs.edit().putString(KEY_NOTES, arr.toString()).apply();
        } catch (Exception ignored) {}
    }
}
