package git.artdeell.voidlauncher.testing;

import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/** Minimal in-memory SharedPreferences implementation for local JVM tests. */
public final class TestSharedPreferences implements SharedPreferences {
    private final Map<String, Object> values = new HashMap<>();
    private final Set<OnSharedPreferenceChangeListener> listeners = new CopyOnWriteArraySet<>();

    @Override public synchronized Map<String, ?> getAll() {
        return Collections.unmodifiableMap(new HashMap<>(values));
    }
    @Override public synchronized String getString(String key, String defValue) {
        Object value = values.get(key);
        return value instanceof String ? (String) value : defValue;
    }
    @SuppressWarnings("unchecked")
    @Override public synchronized Set<String> getStringSet(String key, Set<String> defValues) {
        Object value = values.get(key);
        return value instanceof Set ? new HashSet<>((Set<String>) value) : defValues;
    }
    @Override public synchronized int getInt(String key, int defValue) {
        Object value = values.get(key);
        return value instanceof Integer ? (Integer) value : defValue;
    }
    @Override public synchronized long getLong(String key, long defValue) {
        Object value = values.get(key);
        return value instanceof Long ? (Long) value : defValue;
    }
    @Override public synchronized float getFloat(String key, float defValue) {
        Object value = values.get(key);
        return value instanceof Float ? (Float) value : defValue;
    }
    @Override public synchronized boolean getBoolean(String key, boolean defValue) {
        Object value = values.get(key);
        return value instanceof Boolean ? (Boolean) value : defValue;
    }
    @Override public synchronized boolean contains(String key) {
        return values.containsKey(key);
    }
    @Override public Editor edit() {
        return new MemoryEditor();
    }
    @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        if (listener != null) listeners.add(listener);
    }
    @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        listeners.remove(listener);
    }

    private final class MemoryEditor implements Editor {
        private final Map<String, Object> pending = new HashMap<>();
        private final Set<String> removals = new HashSet<>();
        private boolean clear;

        @Override public Editor putString(String key, String value) {
            if (value == null) return remove(key);
            pending.put(key, value);
            removals.remove(key);
            return this;
        }
        @Override public Editor putStringSet(String key, Set<String> values) {
            if (values == null) return remove(key);
            pending.put(key, new HashSet<>(values));
            removals.remove(key);
            return this;
        }
        @Override public Editor putInt(String key, int value) {
            pending.put(key, value);
            removals.remove(key);
            return this;
        }
        @Override public Editor putLong(String key, long value) {
            pending.put(key, value);
            removals.remove(key);
            return this;
        }
        @Override public Editor putFloat(String key, float value) {
            pending.put(key, value);
            removals.remove(key);
            return this;
        }
        @Override public Editor putBoolean(String key, boolean value) {
            pending.put(key, value);
            removals.remove(key);
            return this;
        }
        @Override public Editor remove(String key) {
            pending.remove(key);
            removals.add(key);
            return this;
        }
        @Override public Editor clear() {
            clear = true;
            return this;
        }
        @Override public boolean commit() {
            Set<String> changed = new HashSet<>();
            synchronized (TestSharedPreferences.this) {
                if (clear) {
                    changed.addAll(values.keySet());
                    values.clear();
                }
                for (String key : removals) {
                    if (values.remove(key) != null) changed.add(key);
                }
                for (Map.Entry<String, Object> entry : pending.entrySet()) {
                    values.put(entry.getKey(), entry.getValue());
                    changed.add(entry.getKey());
                }
            }
            for (String key : changed) {
                for (OnSharedPreferenceChangeListener listener : listeners) {
                    listener.onSharedPreferenceChanged(TestSharedPreferences.this, key);
                }
            }
            return true;
        }
        @Override public void apply() {
            commit();
        }
    }
}
