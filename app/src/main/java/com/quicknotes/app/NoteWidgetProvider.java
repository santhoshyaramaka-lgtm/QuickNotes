package com.quicknotes.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/**
 * Home screen widget — shows the active note preview.
 * Tapping the widget opens QuickNoteActivity instantly.
 */
public class NoteWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] appWidgetIds) {
        for (int id : appWidgetIds) updateWidget(context, mgr, id);
    }

    public static void updateWidget(Context context, AppWidgetManager mgr, int widgetId) {
        NoteStorage storage = new NoteStorage(context);
        Note active = storage.getActiveNote();

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_note);

        // Show the last non-empty line — if the note ends with blank lines,
        // walk backwards to find the last line that has actual content.
        String preview = active.text;
        String widgetText = "Tap to write…";
        if (preview != null && !preview.trim().isEmpty()) {
            String[] lines = preview.split("\n");
            for (int i = lines.length - 1; i >= 0; i--) {
                String line = lines[i].trim();
                if (!line.isEmpty()) {
                    widgetText = line;
                    break;
                }
            }
        }
        views.setTextViewText(R.id.tvWidgetPreview, widgetText);

        // Tap widget body → QuickNoteActivity (instant write)
        Intent noteIntent = new Intent(context, QuickNoteActivity.class);
        noteIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent notePi = PendingIntent.getActivity(context, 0, noteIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widgetRoot, notePi);

        // Tap list icon → NotesListActivity
        Intent listIntent = new Intent(context, NotesListActivity.class);
        listIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent listPi = PendingIntent.getActivity(context, 1, listIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.btnWidgetList, listPi);

        mgr.updateAppWidget(widgetId, views);
    }

    /** Call this after any data change to refresh all widget instances. */
    public static void refreshAll(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(context, NoteWidgetProvider.class));
        if (ids != null) {
            for (int id : ids) updateWidget(context, mgr, id);
        }
    }
}
