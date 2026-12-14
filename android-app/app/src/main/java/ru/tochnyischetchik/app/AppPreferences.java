package ru.tochnyischetchik.app;

import android.content.Context;
import android.content.SharedPreferences;

final class AppPreferences {
    static final String NAME = "ru.tochnyischetchik.app.MainActivity";
    private static final String MIGRATION_MARKER = "_main_activity_preferences_migrated";

    private AppPreferences() {}

    static synchronized SharedPreferences get(Context context) {
        SharedPreferences target = context.getSharedPreferences(NAME, Context.MODE_PRIVATE);
        if (target.getBoolean(MIGRATION_MARKER, false)) return target;

        SharedPreferences.Editor editor = target.edit();
        copyMissing(context.getSharedPreferences("MainActivity_preferences", Context.MODE_PRIVATE), target, editor);
        copyMissing(context.getSharedPreferences("ru.tochnyischetchik.app.MainActivity_preferences", Context.MODE_PRIVATE), target, editor);
        editor.putBoolean(MIGRATION_MARKER, true).apply();
        return target;
    }

    private static void copyMissing(SharedPreferences source, SharedPreferences target, SharedPreferences.Editor editor) {
        for (java.util.Map.Entry<String, ?> entry : source.getAll().entrySet()) {
            String key = entry.getKey();
            if (target.contains(key) || MIGRATION_MARKER.equals(key)) continue;
            Object value = entry.getValue();
            if (value instanceof String) editor.putString(key, (String) value);
            else if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
            else if (value instanceof Integer) editor.putInt(key, (Integer) value);
            else if (value instanceof Long) editor.putLong(key, (Long) value);
            else if (value instanceof Float) editor.putFloat(key, (Float) value);
            else if (value instanceof java.util.Set) {
                @SuppressWarnings("unchecked") java.util.Set<String> strings = (java.util.Set<String>) value;
                editor.putStringSet(key, strings);
            }
        }
    }
}
