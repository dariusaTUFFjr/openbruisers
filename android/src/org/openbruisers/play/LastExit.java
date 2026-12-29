package org.openbruisers.play;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.List;

/** A crash takes the app away before it can say anything, so the next start tells about it. */
final class LastExit {
    private LastExit() {}

    static void tell(Activity activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        List<ApplicationExitInfo> exits = activity.getSystemService(ActivityManager.class)
                .getHistoricalProcessExitReasons(null, 0, 1);
        if (exits.isEmpty()) return;
        ApplicationExitInfo last = exits.get(0);
        String what;
        switch (last.getReason()) {
            case ApplicationExitInfo.REASON_ANR: what = "The game stopped responding"; break;
            case ApplicationExitInfo.REASON_CRASH: what = "The app crashed"; break;
            case ApplicationExitInfo.REASON_CRASH_NATIVE: what = "The game's engine crashed"; break;
            case ApplicationExitInfo.REASON_LOW_MEMORY: what = "The phone ran out of memory"; break;
            default: return;
        }
        SharedPreferences told = activity.getSharedPreferences("openbruisers", 0);
        if (told.getLong("exit", 0) == last.getTimestamp()) return;
        told.edit().putLong("exit", last.getTimestamp()).apply();
        new GameDialog.Builder(activity).setTitle("LAST TIME")
                .setMessage(what + " the last time you played. You can go on playing.")
                .setDetails(what + "\n" + last.getDescription() + "\nAndroid " + Build.VERSION.RELEASE + ", " + Build.MODEL)
                .setPositiveButton("PLAY", null).create().show();
    }
}
