package cn.courselens;

import android.content.SharedPreferences;

@org.robolectric.annotation.Implements(className = "android.app.SharedPreferencesImpl$EditorImpl",
        isInAndroidSdk = false)
public class FailingPreferences {
    @org.robolectric.annotation.RealObject SharedPreferences.Editor editor;
    static int failures;

    @org.robolectric.annotation.Implementation protected boolean commit() {
        // Model Android updating the in-memory map even when the disk write fails.
        editor.apply();
        if (failures == 0) return true;
        failures--;
        return false;
    }
}
