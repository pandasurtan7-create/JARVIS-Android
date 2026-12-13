package com.jarvis.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.widget.*;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {

    TextView status;
    SpeechRecognizer recognizer;
    TextToSpeech tts;
    boolean ttsReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(1);
        layout.setPadding(30, 50, 30, 30);

        TextView title = new TextView(this);
        title.setText("JARVIS Assistant");
        title.setTextSize(26);

        Button start = new Button(this);
        start.setText("START VOICE SERVICE");

        Button stop = new Button(this);
        stop.setText("STOP VOICE SERVICE");

        Button test = new Button(this);
        test.setText("TEST HINDI VOICE");

        Button speaker = new Button(this);
        speaker.setText("TEST SPEAKER");

        status = new TextView(this);
        status.setText("JARVIS Ready");
        status.setTextSize(18);

        layout.addView(title);
        layout.addView(start);
        layout.addView(stop);
        layout.addView(test);
        layout.addView(speaker);
        layout.addView(status);

        setContentView(layout);

        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) {
                int language = tts.setLanguage(new Locale("hi", "IN"));

                if (language != TextToSpeech.LANG_MISSING_DATA &&
                    language != TextToSpeech.LANG_NOT_SUPPORTED) {
                    ttsReady = true;
                    status.setText("JARVIS Hindi Voice Ready");
                } else {
                    status.setText("Hindi voice data unavailable");
                }
            } else {
                status.setText("Text To Speech initialization failed");
            }
        });

        start.setOnClickListener(v -> startVoice());

        stop.setOnClickListener(v -> {
            stopService(new Intent(this, MicService.class));
            destroyRecognizer();
            status.setText("Voice service stopped");
        });

        test.setOnClickListener(v -> testHindiVoice());
        speaker.setOnClickListener(v -> testSpeaker());
    }

    private void testSpeaker() {
        if (tts == null) {
            status.setText("TTS object missing");
            return;
        }

        if (!ttsReady) {
            status.setText("TTS not ready yet");
            return;
        }

        status.setText("JARVIS speaking...");
        speak("नमस्ते Boss, मैं जार्विस हूँ।");
    }

    private void speak(String message) {
        if (ttsReady && tts != null) {
            tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply");
        } else {
            status.setText("Hindi TTS अभी तैयार नहीं है");
        }
    }

    private void startVoice() {
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO}, 101
            );
            return;
        }

        try {
            Intent service = new Intent(this, MicService.class);

            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(service);
            } else {
                startService(service);
            }

            status.setText("JARVIS Voice Service Started");
        } catch (Exception e) {
            status.setText("Service Error: " + e.getMessage());
        }
    }

    @Override
    public void onRequestPermissionsResult(
        int requestCode, String[] permissions, int[] grantResults) {

        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        );

        if (requestCode == 101) {
            if (grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoice();
            } else {
                status.setText("Microphone Permission Denied");
            }
        }

        if (requestCode == 102) {
            if (grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                testHindiVoice();
            } else {
                status.setText("Microphone Permission Denied");
            }
        }
    }

    private void testHindiVoice() {
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO}, 102
            );
            return;
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.setText("Speech Recognition Unavailable");
            return;
        }

        stopService(new Intent(this, MicService.class));
        destroyRecognizer();

        status.setText("Hindi voice starting...");

        status.postDelayed(() -> {
            if (isFinishing()) return;

            recognizer = SpeechRecognizer.createSpeechRecognizer(this);

            recognizer.setRecognitionListener(new RecognitionListener() {

                public void onReadyForSpeech(Bundle b) {
                    status.setText("बोलिए... JARVIS सुन रहा है");
                }

                public void onBeginningOfSpeech() {
                    status.setText("आवाज़ सुनाई दी...");
                }

                public void onRmsChanged(float rms) {}

                public void onBufferReceived(byte[] buffer) {}

                public void onEndOfSpeech() {
                    status.setText("आवाज़ समझ रहा है...");
                }

                public void onError(int error) {
                    status.setText("Recognition Error: " + error);
                    destroyRecognizer();
                }

                public void onResults(Bundle b) {
                    ArrayList<String> results =
                        b.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        );

                    if (results != null && !results.isEmpty()) {
                        String spokenText = results.get(0);

                        String command = spokenText.toLowerCase(Locale.ROOT);

                        if (command.contains("youtube") ||
                            command.contains("यूट्यूब")) {
                            try {
                                Intent yt = getPackageManager()
                                    .getLaunchIntentForPackage("com.google.android.youtube");

                                if (yt != null) {
                                    startActivity(yt);
                                } else {
                                    startActivity(new Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://www.youtube.com")
                                    ));
                                }

                                speak("जी Boss, YouTube खोल रहा हूँ।");
                                status.setText("Opening YouTube...");
                            } catch (Exception e) {
                                status.setText("YouTube open failed");
                            }

                            destroyRecognizer();
                            return;
                        }
                        status.setText("आपने कहा: " + spokenText);
                        speak("जी Boss, आपने कहा: " + spokenText);
                    } else {
                        status.setText("Voice not understood");
                        speak("माफ कीजिए Boss, मैं समझ नहीं पाया।");
                    }

                    destroyRecognizer();
                }

                public void onPartialResults(Bundle b) {}

                public void onEvent(int eventType, Bundle params) {}
            });

            Intent intent = new Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            );

            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            );

            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE, "hi-IN"
            );

            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN"
            );

            recognizer.startListening(intent);

        }, 500);
    }

    private void destroyRecognizer() {
        if (recognizer != null) {
            recognizer.destroy();
            recognizer = null;
        }
    }

    @Override
    protected void onDestroy() {
        destroyRecognizer();

        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }

        super.onDestroy();
    }
}
