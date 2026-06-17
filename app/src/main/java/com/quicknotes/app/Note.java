package com.quicknotes.app;

public class Note {
    public String id;
    public String text;
    public long   createdAt;
    public long   updatedAt;

    public Note(String id, String text, long createdAt, long updatedAt) {
        this.id        = id;
        this.text      = text != null ? text : "";
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
