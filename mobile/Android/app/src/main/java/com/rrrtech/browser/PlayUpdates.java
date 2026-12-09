package com.rrrtech.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.Toast;
import com.google.android.play.core.appupdate.AppUpdateInfo;
import com.google.android.play.core.appupdate.AppUpdateManager;
import com.google.android.play.core.appupdate.AppUpdateManagerFactory;
import com.google.android.play.core.appupdate.AppUpdateOptions;
import com.google.android.play.core.install.InstallStateUpdatedListener;
import com.google.android.play.core.install.model.AppUpdateType;
import com.google.android.play.core.install.model.InstallStatus;
import com.google.android.play.core.install.model.UpdateAvailability;

final class PlayUpdates {
    static final int REQUEST = 4107;
    private static final String PLAY = "com.android.vending";
    private static final String LAST_NOTICE = "last_update_notice_ms";
    private static final long DAY_MS = 24 * 60 * 60 * 1000L;
    private final Activity activity;
    private final Runnable openBetaPage;
    private final SharedPreferences prefs;
    private final AppUpdateManager manager;
    private final InstallStateUpdatedListener listener;
    private boolean resumed, activeCheck, promptOpen, completing;

    PlayUpdates(Activity activity, Runnable openBetaPage) {
        this.activity = activity;
        this.openBetaPage = openBetaPage;
        prefs = activity.getSharedPreferences("nexus_play_updates", Activity.MODE_PRIVATE);
        manager = fromPlay(activity) ? AppUpdateManagerFactory.create(activity) : null;
        listener = state -> {
            if (state.installStatus() == InstallStatus.DOWNLOADED) showReady();
        };
        if (manager != null) manager.registerListener(listener);
    }

    @SuppressWarnings("deprecation")
    private static boolean fromPlay(Activity activity) {
        String name = activity.getPackageName();
        if (!"com.rrrtech.nexusgx.browser".equals(name)) return false;
        PackageManager pm = activity.getPackageManager();
        try {
            String installer = Build.VERSION.SDK_INT >= 30
                    ? pm.getInstallSourceInfo(name).getInstallingPackageName() : pm.getInstallerPackageName(name);
            return PLAY.equals(installer);
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return false;
        }
    }

    void resume() {
        resumed = true;
        if (manager != null) check(false);
    }

    void pause() { resumed = false; }

    void close() {
        resumed = false;
        if (manager != null) manager.unregisterListener(listener);
    }

    private boolean visible() {
        return resumed && !activity.isFinishing() && !activity.isDestroyed();
    }

    void check(boolean manual) {
        if (!visible() || activeCheck || promptOpen) return;
        if (manager == null) {
            if (manual) new AlertDialog.Builder(activity).setTitle("Nexus updates")
                    .setMessage("This build was not installed from Google Play. Check official GitHub releases. Android will ask you before installing any update.")
                    .setPositiveButton("Open releases", (d,i) -> openBetaPage.run())
                    .setNegativeButton("Cancel", null).show();
            return;
        }
        activeCheck = true;
        manager.getAppUpdateInfo().addOnSuccessListener(activity, info -> {
            activeCheck = false;
            if (!visible()) return;
            if (info.installStatus() == InstallStatus.DOWNLOADED) {
                if (manual || noticeDue()) showReady();
            } else if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                    && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
                if (manual) start(info);
                else if (noticeDue()) offer(info);
            } else if (manual) {
                tell("No Google Play update is available right now.");
            }
        }).addOnFailureListener(activity, error -> {
            activeCheck = false;
            if (manual && visible()) tell("Couldn't check Google Play right now.");
        });
    }

    private boolean noticeDue() {
        long elapsed = System.currentTimeMillis() - prefs.getLong(LAST_NOTICE, 0);
        return elapsed >= DAY_MS || elapsed < 0;
    }

    private void markNotice() {
        prefs.edit().putLong(LAST_NOTICE, System.currentTimeMillis()).apply();
    }

    private void offer(AppUpdateInfo info) {
        if (!visible() || promptOpen) return;
        markNotice();
        promptOpen = true;
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Nexus update available")
                .setMessage("Google Play can download this update in the background.")
                .setPositiveButton("Review update", (d,i) -> start(info))
                .setNegativeButton("Not now", null).create();
        dialog.setOnDismissListener(d -> promptOpen = false);
        dialog.show();
    }

    private void start(AppUpdateInfo info) {
        if (!visible()) return;
        try {
            boolean started = manager.startUpdateFlowForResult(info, activity,
                    AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build(), REQUEST);
            if (!started) tell("Update could not start. Try Check for updates again.");
        } catch (android.content.IntentSender.SendIntentException | RuntimeException error) {
            tell("Update could not start. Try Check for updates again.");
        }
    }

    private void showReady() {
        if (!visible() || promptOpen || completing) return;
        markNotice();
        promptOpen = true;
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Update ready")
                .setMessage("Restart Nexus to install the downloaded update. Unsaved tabs may close.")
                .setPositiveButton("Restart and update", (d,i) -> {
                    completing = true;
                    manager.completeUpdate().addOnFailureListener(activity, error -> {
                        completing = false;
                        if (visible()) tell("Couldn't finish the update. Try Check for updates again.");
                    });
                }).setNegativeButton("Later", null).create();
        dialog.setOnDismissListener(d -> promptOpen = false);
        dialog.show();
    }

    private void tell(String text) { Toast.makeText(activity, text, Toast.LENGTH_SHORT).show(); }
}
