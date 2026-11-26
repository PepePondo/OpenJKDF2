package org.openjkdf2.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;

import java.io.File;

/**
 * PortHub: the launcher icon's activity. PortHub copies Jedi Knight to Internal storage/PortHub/Jedi Knight;
 * when that folder holds the game and "All files access" is allowed, the engine is pointed at it with
 * OPENJKDF2_ROOT (honoured on Android by this build, see InstallHelper.c), so no folder needs picking.
 * Without the folder, or if the player declines, the game starts exactly as before.
 */
public class PortHubLauncher extends Activity {
    private static final String TAG = "PortHub";
    private static final String PREFS = "porthub";
    private static final String KEY_DECLINED = "access_declined";

    private boolean askedForAccess = false;

    static File portHubDir() {
        return new File(Environment.getExternalStorageDirectory(), "PortHub/Jedi Knight");
    }

    /** The game's files are there: JK.EXE, or the resource folder with jk_.cd. Names may be in any case. */
    private static boolean hasGame(File dir) {
        String[] names = dir.list();
        if (names == null) return false;
        for (String n : names) {
            if (n.equalsIgnoreCase("JK.EXE") || n.equalsIgnoreCase("resource")) return true;
        }
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && portHubDir().isDirectory()
                && !Environment.isExternalStorageManager() && !prefs().getBoolean(KEY_DECLINED, false)) {
            askForAccess();
            return;
        }
        startGame();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (askedForAccess) {
            askedForAccess = false;
            startGame();
        }
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private void askForAccess() {
        new AlertDialog.Builder(this)
                .setTitle("Use the game PortHub copied?")
                .setMessage("PortHub copied Jedi Knight to Internal storage/PortHub/Jedi Knight. To play it from there "
                        + "without picking a folder, switch on \"All files access\" for this app on the next screen, then come back.")
                .setPositiveButton("Open settings", (d, w) -> {
                    askedForAccess = true;
                    try {
                        startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Exception e) {
                        startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                    }
                })
                .setNegativeButton("Not now", (d, w) -> {
                    prefs().edit().putBoolean(KEY_DECLINED, true).apply();
                    startGame();
                })
                .setCancelable(false)
                .show();
    }

    private void startGame() {
        File dir = portHubDir();
        boolean readable = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager();
        // The engine reads porthub_root.txt from the app's own folder (InstallHelper.c); without the game
        // there (or without access) the file is removed, so the app's own folder is used as before.
        File marker = new File(getExternalFilesDir(null), "porthub_root.txt");
        if (readable && dir.isDirectory() && hasGame(dir)) {
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(marker)) {
                out.write((dir.getAbsolutePath() + "\n").getBytes("UTF-8"));
                Log.i(TAG, "game folder: " + dir.getAbsolutePath());
            } catch (java.io.IOException e) {
                Log.w(TAG, "could not write " + marker, e);
            }
        } else {
            //noinspection ResultOfMethodCallIgnored
            marker.delete();
        }
        startActivity(new Intent(this, GameActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }
}
