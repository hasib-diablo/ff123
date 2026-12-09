package com.diabloglory.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;

import java.io.File;
import java.io.InputStream;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BackendService extends Service {
    public static final String ACTION_START = "com.diabloglory.app.START_BACKEND";
    public static final String ACTION_STOP = "com.diabloglory.app.STOP_BACKEND";
    public static final String CHANNEL_ID = "diablo_backend";
    private static final int NOTIFICATION_ID = 7311;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean stopRequested = false;
    private volatile boolean backendStarted = false;
    private PowerManager.WakeLock wakeLock;

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DiabloGlory:Backend");
            wakeLock.setReferenceCounted(false);
            wakeLock.acquire();
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopRequested = true;
            sendBroadcast(new Intent(MainActivity.ACTION_CLOSE_APP));
            signalPythonStop();
            if (!backendStarted) finishService();
            return START_NOT_STICKY;
        }

        startAsForeground();
        if (!backendStarted) {
            backendStarted = true;
            worker.execute(this::runPythonBackend);
        }
        return START_STICKY;
    }

    private void startAsForeground() {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private Notification buildNotification() {
        Intent stop = new Intent(this, BackendService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopPending = PendingIntent.getService(
            this, 7312, stop,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openPending = PendingIntent.getActivity(
            this, 7313, open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("DIABLO GLORY is running")
            .setContentText("Phone backend • Dashboard and bot workers active")
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, "STOP BACKEND", stopPending);
        return b.build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "DIABLO GLORY Backend", NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Persistent status and stop control for the local backend");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    private void runPythonBackend() {
        try {
            copyAssetFolder("templates", new File(getFilesDir(), "templates"));
            copyAssetFolder("assets", new File(getFilesDir(), "assets"));
            if (!Python.isStarted()) Python.start(new AndroidPlatform(this));
            if (stopRequested) return;
            PyObject module = Python.getInstance().getModule("android_entry");
            module.callAttr("start_server", getFilesDir().getAbsolutePath(), 20000);
        } catch (Throwable error) {
            android.util.Log.e("DIABLO", "Embedded backend failed", error);
        } finally {
            finishService();
        }
    }

    private void signalPythonStop() {
        try {
            if (Python.isStarted()) {
                Python.getInstance().getModule("android_entry").callAttr("stop_server");
            }
        } catch (Throwable error) {
            android.util.Log.w("DIABLO", "Stop signal: " + error.getMessage());
        }
    }

    private void copyAssetFolder(String assetPath, File destination) throws Exception {
        String[] children = getAssets().list(assetPath);
        if (children == null || children.length == 0) {
            File parent = destination.getParentFile();
            if (parent != null) parent.mkdirs();
            try (InputStream in = getAssets().open(assetPath);
                 FileOutputStream out = new FileOutputStream(destination)) {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            }
            return;
        }
        if (!destination.exists()) destination.mkdirs();
        for (String child : children) {
            copyAssetFolder(assetPath + "/" + child, new File(destination, child));
        }
    }

    private void finishService() {
        main.post(() -> {
            try { stopForeground(STOP_FOREGROUND_REMOVE); } catch (Exception ignored) { }
            if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
            stopSelf();
        });
    }

    @Override public void onDestroy() {
        stopRequested = true;
        signalPythonStop();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        worker.shutdownNow();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
