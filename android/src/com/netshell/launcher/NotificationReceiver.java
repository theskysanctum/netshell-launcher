package com.netshell.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Lets NetShell apps or adb push a notification to the launcher:
 *
 * <pre>
 * adb shell am broadcast -n com.netshell.launcher/.NotificationReceiver \
 *   -a com.netshell.launcher.PUSH_NOTIFICATION --es title NetShell --es text Connected
 * </pre>
 *
 * Notifications only appear when the user has allowed notifications in Settings.
 */
public class NotificationReceiver extends BroadcastReceiver {

    static final String ACTION_PUSH = "com.netshell.launcher.PUSH_NOTIFICATION";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION_PUSH.equals(intent.getAction())) {
            return;
        }
        String title = clean(intent.getStringExtra("title"));
        if (title == null) {
            title = "NetShell";
        }
        String text = clean(intent.getStringExtra("text"));
        if (text == null) {
            text = clean(intent.getStringExtra("message"));
        }
        if (text == null) {
            text = "Notification from NetShell";
        }
        int id = 2000 + (int) ((System.currentTimeMillis() / 1000L) % 100000);
        Notifications.post(context, title, text, id);
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
