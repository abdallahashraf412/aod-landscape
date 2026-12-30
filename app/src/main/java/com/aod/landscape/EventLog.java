package com.aod.landscape;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The last few things the background service did, for finding out where a launch stops. */
final class EventLog {
    private static final int MAX_LINES = 40;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("events", Context.MODE_PRIVATE);
    }

    static synchronized void add(Context c, String event) {
        String line = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + "  " + event;
        String all = line + "\n" + read(c);
        String[] lines = all.split("\n");
        StringBuilder kept = new StringBuilder();
        for (int i = 0; i < lines.length && i < MAX_LINES; i++) kept.append(lines[i]).append('\n');
        prefs(c).edit().putString("log", kept.toString()).apply();
    }

    static String read(Context c) {
        return prefs(c).getString("log", "");
    }
}
