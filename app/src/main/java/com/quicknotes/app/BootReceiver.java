package com.quicknotes.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Refreshes all home screen widgets after the device boots.
 * Without this the widget stays blank until the user taps it.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            NoteWidgetProvider.refreshAll(context);
        }
    }
}
