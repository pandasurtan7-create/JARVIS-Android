package com.jarvis.assistant;

import android.app.*;
import android.content.*;
import android.os.*;
import android.util.Log;

import com.openwakeword.OpenWakeWord;

public class MicService extends Service {

    private static final String CHANNEL = "jarvis_voice";
    private static final int NOTIFICATION_ID = 1;

    private OpenWakeWord detector;

    @Override
    public void onCreate() {
        super.onCreate();

        NotificationChannel channel = new NotificationChannel(
            CHANNEL,
            "JARVIS Voice",
            NotificationManager.IMPORTANCE_LOW
        );

        getSystemService(NotificationManager.class)
            .createNotificationChannel(channel);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {

        Notification notification = new Notification.Builder(this, CHANNEL)
            .setContentTitle("JARVIS Assistant")
            .setContentText("Hey Jarvis detection is active")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build();

        startForeground(NOTIFICATION_ID, notification);

        if (detector == null) {
            startWakeWordDetection();
        }

        return START_NOT_STICKY;
    }

    private void startWakeWordDetection() {
        try {
            detector = new OpenWakeWord.Builder(this)
                .setModel(OpenWakeWord.BuiltInModel.HEY_JARVIS)
                .setThreshold(0.5f)
                .build();

            detector.start(score -> {
                Log.i("JARVIS_WAKE", "HEY JARVIS DETECTED! Score: " + score);

                Notification updated = new Notification.Builder(
                    MicService.this, CHANNEL
                )
                    .setContentTitle("JARVIS Assistant")
                    .setContentText("Hey Jarvis detected!")
                    .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                    .build();

                getSystemService(NotificationManager.class)
                    .notify(NOTIFICATION_ID, updated);
            });

            Log.i("JARVIS_WAKE", "WAKE WORD DETECTOR STARTED");

        } catch (Exception e) {
            Log.e("JARVIS_WAKE", "Detector start failed", e);
            stopSelf();
        }
    }

    @Override
    public void onDestroy() {
        if (detector != null) {
            try {
                detector.stop();
                detector.release();
            } catch (Exception e) {
                Log.e("JARVIS_WAKE", "Detector cleanup failed", e);
            }
            detector = null;
        }

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
