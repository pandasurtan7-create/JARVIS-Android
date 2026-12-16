package com.jarvis.assistant;

import android.app.*;
import android.content.*;
import android.os.*;
import android.speech.*;
import android.speech.tts.*;
import android.util.Log;
import com.openwakeword.OpenWakeWord;
import org.json.JSONObject;
import java.net.*;
import java.io.*;
import java.util.*;

public class MicService extends Service {
    private static final String CHANNEL = "jarvis_voice";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private OpenWakeWord detector;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean listening = false;

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationChannel channel = new NotificationChannel(
            CHANNEL, "JARVIS Voice", NotificationManager.IMPORTANCE_LOW
        );
        getSystemService(NotificationManager.class).createNotificationChannel(channel);

        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) {
                int language = tts.setLanguage(new Locale("hi", "IN"));
                ttsReady = language != TextToSpeech.LANG_MISSING_DATA &&
                           language != TextToSpeech.LANG_NOT_SUPPORTED;
            }
        });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        running = true;
        Notification notification = new Notification.Builder(this, CHANNEL)
            .setContentTitle("JARVIS")
            .setContentText("Hey Jarvis सुन रहा हूँ")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build();
        startForeground(1, notification);
        startWakeWord();
        return START_NOT_STICKY;
    }

    private void updateStatus(String message) {
        Notification n = new Notification.Builder(this, CHANNEL)
            .setContentTitle("JARVIS")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build();
        getSystemService(NotificationManager.class).notify(1, n);
    }

    private void startWakeWord() {
        if (listening || !running) return;
        try {
            if (detector == null) {
                detector = new OpenWakeWord.Builder(this)
                    .setModel(OpenWakeWord.BuiltInModel.HEY_JARVIS)
                    .setThreshold(0.5f)
                    .setDebounceMs(2000)
                    .build();
            }
            listening = true;
            updateStatus("Hey Jarvis सुन रहा हूँ");
            detector.start(score -> {
                if (!running || !listening) return;
                listening = false;
                updateStatus("जी Boss, बोलिए...");
                try {
                    detector.stop();
                } catch (Exception e) {
                    Log.e("JARVIS_WAKE", "Stop failed", e);
                }
                handler.postDelayed(this::startHindiRecognition, 400);
            });
            Log.i("JARVIS_WAKE", "Wake detection started");
        } catch (Exception e) {
            listening = false;
            Log.e("JARVIS_WAKE", "Wake start failed", e);
            handler.postDelayed(this::startWakeWord, 3000);
        }
    }

    private void startHindiRecognition() {
        if (!running) return;
        try {
            if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                speakReply("Boss, फोन में Speech Recognition उपलब्ध नहीं है।");
                return;
            }
            if (recognizer != null) recognizer.destroy();
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle b) {
                    updateStatus("Boss, मैं सुन रहा हूँ...");
                }
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float v) {}
                @Override public void onBufferReceived(byte[] b) {}
                @Override public void onEndOfSpeech() {
                    updateStatus("आपकी बात समझ रहा हूँ...");
                }
                @Override public void onError(int error) {
                    destroyRecognizer();
                    speakReply("माफ कीजिए Boss, दोबारा बोलिए।");
                }
                @Override public void onResults(Bundle b) {
                    ArrayList<String> results =
                        b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    destroyRecognizer();
                    if (results == null || results.isEmpty()) {
                        speakReply("माफ कीजिए Boss, मैं समझ नहीं पाया।");
                    } else {
                        sendToOldJarvis(results.get(0));
                    }
                }
                @Override public void onPartialResults(Bundle b) {}
                @Override public void onEvent(int event, Bundle b) {}
            });

            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN");
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            recognizer.startListening(intent);
        } catch (Exception e) {
            Log.e("JARVIS_VOICE", "Recognition failed", e);
            destroyRecognizer();
            speakReply("Boss, आवाज पहचानने में समस्या हुई।");
        }
    }

    private void sendToOldJarvis(String command) {
        updateStatus("OLD JARVIS AI से जवाब ले रहा हूँ...");
        new Thread(() -> {
            HttpURLConnection connection = null;
            String answer;
            try {
                URL url = new URL("http://127.0.0.1:5001/chat");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(60000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

                JSONObject body = new JSONObject();
                body.put("message", command);
                body.put("speak", false);

                try (OutputStream out = connection.getOutputStream()) {
                    out.write(body.toString().getBytes("UTF-8"));
                }

                int code = connection.getResponseCode();
                InputStream input = code >= 200 && code < 300
                    ? connection.getInputStream() : connection.getErrorStream();

                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] data = new byte[4096];
                int count;
                while ((count = input.read(data)) != -1) buffer.write(data, 0, count);
                input.close();

                answer = new JSONObject(buffer.toString("UTF-8"))
                    .optString("reply", "Boss, जवाब नहीं मिला।");
            } catch (Exception e) {
                Log.e("JARVIS_API", "OLD JARVIS connection failed", e);
                answer = "Boss, OLD JARVIS server से कनेक्शन नहीं हो पाया।";
            } finally {
                if (connection != null) connection.disconnect();
            }

            final String reply = answer;
            handler.post(() -> speakReply(reply));
        }).start();
    }

    private void speakReply(String message) {
        if (!running) return;
        updateStatus("JARVIS जवाब दे रहा है...");
        if (ttsReady && tts != null) {
            tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply");
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) {
                    handler.postDelayed(() -> {
                        if (running) startWakeWord();
                    }, 700);
                }
                @Override public void onError(String id) {
                    handler.post(() -> {
                        if (running) startWakeWord();
                    });
                }
            });
        } else {
            handler.postDelayed(() -> {
                if (running) startWakeWord();
            }, 2500);
        }
    }

    private void destroyRecognizer() {
        if (recognizer != null) {
            try {
                recognizer.cancel();
                recognizer.destroy();
            } catch (Exception ignored) {}
            recognizer = null;
        }
    }

    private volatile boolean running = false;

    @Override
    public void onDestroy() {
        running = false;
        listening = false;
        handler.removeCallbacksAndMessages(null);
        destroyRecognizer();
        if (detector != null) {
            try {
                detector.stop();
                detector.release();
            } catch (Exception e) {
                Log.e("JARVIS_WAKE", "Cleanup failed", e);
            }
            detector = null;
        }
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        super.onDestroy();
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
