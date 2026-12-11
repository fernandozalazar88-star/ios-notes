package com.fernandozalazar.iosnotes;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class EditorActivity extends Activity {

    public static final String EXTRA_NOTE_ID = "note_id";
    private static final int REQ_RECORD_AUDIO = 1001;

    private ThemeHelper theme;
    private List<Note> allNotes;
    private Note note;
    private boolean trashNote = false;
    private boolean suppressSave = false;
    private boolean pendingRecord = false;
    private boolean noteRemoved = false;

    private EditText titleEdit;
    private EditText bodyEdit;
    private TextView dateView;
    private TextView pinButton;
    private TextView trashButton;
    private ImageButton toolbarMicButton;

    // Voz: grabación
    private MediaRecorder recorder;
    private File recordingFile;
    private String previousAudioFile = "";
    private long recordStartElapsed = 0;
    private TextView timerView;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable timerRunnable;

    // Voz: reproducción
    private MediaPlayer player;
    private SeekBar seekBar;
    private TextView timeView;
    private ImageButton playPauseButton;
    private Runnable progressRunnable;
    private boolean scrubbing = false;

    // Panel de voz (estados)
    private LinearLayout noAudioGroup;
    private LinearLayout recordingGroup;
    private LinearLayout playbackGroup;
    private TextView voiceStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        theme = ThemeHelper.get(this);
        ThemeHelper.applySystemBars(this, theme);

        long noteId = getIntent().getLongExtra(EXTRA_NOTE_ID, -1);
        allNotes = NoteStore.load(this);
        note = findNote(noteId);
        if (note == null) {
            finish();
            return;
        }
        trashNote = note.trashed;
        buildUi();
    }

    private Note findNote(long id) {
        for (int i = 0; i < allNotes.size(); i++) {
            if (allNotes.get(i).id == id) return allNotes.get(i);
        }
        return null;
    }

    private int dp(int v) {
        return ThemeHelper.dp(this, v);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.bg);
        ThemeHelper.applySystemBarPadding(root);

        // Barra superior
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(12), dp(10), dp(12), dp(10));

        TextView backButton = new TextView(this);
        backButton.setText(trashNote ? "‹ Papelera" : "‹ Notas");
        backButton.setTextSize(17f);
        backButton.setTextColor(theme.accentText);
        backButton.setPadding(dp(4), dp(8), dp(10), dp(8));
        backButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                saveFromFields();
                finish();
            }
        });
        toolbar.addView(backButton, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        toolbarMicButton = new ImageButton(this);
        toolbarMicButton.setImageResource(R.drawable.ic_mic);
        toolbarMicButton.setBackground(ThemeHelper.roundedBg(theme.surface, dp(10)));
        toolbarMicButton.setColorFilter(theme.accentText);
        toolbarMicButton.setPadding(dp(8), dp(8), dp(8), dp(8));
        toolbarMicButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                requestRecordOrStart();
            }
        });
        LinearLayout.LayoutParams micParams = new LinearLayout.LayoutParams(dp(38), dp(38));
        micParams.setMargins(0, 0, dp(6), 0);
        toolbar.addView(toolbarMicButton, micParams);

        pinButton = new TextView(this);
        pinButton.setTextSize(16f);
        pinButton.setTextColor(theme.accentText);
        pinButton.setPadding(dp(8), dp(8), dp(8), dp(8));
        pinButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                onPinButtonClick();
            }
        });
        toolbar.addView(pinButton);

        trashButton = new TextView(this);
        trashButton.setTextSize(16f);
        trashButton.setPadding(dp(8), dp(8), dp(4), dp(8));
        trashButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                onTrashButtonClick();
            }
        });
        toolbar.addView(trashButton);
        root.addView(toolbar);

        View sep = new View(this);
        sep.setBackgroundColor(theme.separator);
        root.addView(sep, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));

        // Contenido desplazable
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(14), dp(20), dp(24));

        dateView = new TextView(this);
        dateView.setGravity(Gravity.CENTER);
        dateView.setTextSize(13f);
        dateView.setTextColor(theme.secondary);
        content.addView(dateView);

        titleEdit = new EditText(this);
        titleEdit.setBackgroundColor(Color.TRANSPARENT);
        titleEdit.setHint("Título");
        titleEdit.setHintTextColor(theme.secondary);
        titleEdit.setTextColor(theme.text);
        titleEdit.setTextSize(27f);
        titleEdit.setTypeface(Typeface.DEFAULT_BOLD);
        titleEdit.setPadding(0, dp(12), 0, dp(4));
        titleEdit.setText(Note.safe(note.title));
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        content.addView(titleEdit, titleParams);

        bodyEdit = new EditText(this);
        bodyEdit.setBackgroundColor(Color.TRANSPARENT);
        bodyEdit.setHint("Empieza a escribir…");
        bodyEdit.setHintTextColor(theme.secondary);
        bodyEdit.setTextColor(theme.text);
        bodyEdit.setTextSize(17f);
        bodyEdit.setLineSpacing(0, 1.18f);
        bodyEdit.setGravity(Gravity.TOP);
        bodyEdit.setMinHeight(dp(200));
        bodyEdit.setPadding(0, dp(6), 0, dp(12));
        bodyEdit.setText(Note.safe(note.body));
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bodyParams.setMargins(0, dp(8), 0, 0);
        content.addView(bodyEdit, bodyParams);

        if (trashNote) {
            titleEdit.setEnabled(false);
            bodyEdit.setEnabled(false);
        }

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Panel de voz fijo abajo
        View sep2 = new View(this);
        sep2.setBackgroundColor(theme.separator);
        root.addView(sep2, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        root.addView(buildVoicePanel());

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
            @Override public void afterTextChanged(Editable s) {
                if (!trashNote && !suppressSave && !noteRemoved) {
                    handler.removeCallbacks(autosaveRunnable);
                    handler.postDelayed(autosaveRunnable, 350);
                }
            }
        };
        titleEdit.addTextChangedListener(watcher);
        bodyEdit.addTextChangedListener(watcher);

        updateToolbarButtons();
        updateDateView();
        refreshVoiceUi();

        setContentView(root);

        if (!trashNote && Note.safe(note.title).trim().length() == 0
                && Note.safe(note.body).trim().length() == 0 && !note.hasAudio()) {
            titleEdit.requestFocus();
        }
    }

    private Runnable autosaveRunnable = new Runnable() {
        @Override public void run() {
            saveFromFields();
        }
    };

    private View buildVoicePanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(theme.bg);
        panel.setPadding(dp(16), dp(10), dp(16), dp(12));

        // Estado sin audio: botón grabar
        noAudioGroup = new LinearLayout(this);
        noAudioGroup.setOrientation(LinearLayout.HORIZONTAL);
        noAudioGroup.setGravity(Gravity.CENTER_VERTICAL);

        ImageButton recordButton = new ImageButton(this);
        recordButton.setImageResource(R.drawable.ic_mic);
        recordButton.setBackground(ThemeHelper.roundedBg(theme.accent, dp(12)));
        recordButton.setColorFilter(0xFF1C1C1E);
        recordButton.setPadding(dp(12), dp(12), dp(12), dp(12));
        recordButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                requestRecordOrStart();
            }
        });
        noAudioGroup.addView(recordButton, new LinearLayout.LayoutParams(dp(48), dp(48)));

        TextView recordLabel = new TextView(this);
        recordLabel.setText("Grabar nota de voz");
        recordLabel.setTextSize(16f);
        recordLabel.setTextColor(theme.text);
        LinearLayout.LayoutParams rlParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlParams.setMargins(dp(12), 0, 0, 0);
        noAudioGroup.addView(recordLabel, rlParams);
        panel.addView(noAudioGroup);

        // Estado grabando
        recordingGroup = new LinearLayout(this);
        recordingGroup.setOrientation(LinearLayout.HORIZONTAL);
        recordingGroup.setGravity(Gravity.CENTER_VERTICAL);

        ImageView redDot = new ImageView(this);
        redDot.setBackground(ThemeHelper.roundedBg(0xFFFF3B30, dp(6)));
        recordingGroup.addView(redDot, new LinearLayout.LayoutParams(dp(12), dp(12)));

        timerView = new TextView(this);
        timerView.setText("0:00");
        timerView.setTextSize(22f);
        timerView.setTypeface(Typeface.DEFAULT_BOLD);
        timerView.setTextColor(theme.text);
        LinearLayout.LayoutParams timerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        timerParams.setMargins(dp(10), 0, 0, 0);
        recordingGroup.addView(timerView, timerParams);

        recordingGroup.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        TextView stopButton = new TextView(this);
        stopButton.setText("Parar");
        stopButton.setTextSize(16f);
        stopButton.setTypeface(Typeface.DEFAULT_BOLD);
        stopButton.setTextColor(theme.accentText);
        stopButton.setPadding(dp(10), dp(10), dp(10), dp(10));
        stopButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                stopRecording(true);
            }
        });
        recordingGroup.addView(stopButton);

        TextView discardButton = new TextView(this);
        discardButton.setText("Descartar");
        discardButton.setTextSize(16f);
        discardButton.setTextColor(theme.danger);
        discardButton.setPadding(dp(10), dp(10), dp(4), dp(10));
        discardButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                stopRecording(false);
            }
        });
        recordingGroup.addView(discardButton);
        panel.addView(recordingGroup);

        // Estado con audio: reproducción
        LinearLayout playbackPanel = new LinearLayout(this);
        playbackPanel.setOrientation(LinearLayout.VERTICAL);
        playbackGroup = playbackPanel;

        LinearLayout playRow = new LinearLayout(this);
        playRow.setOrientation(LinearLayout.HORIZONTAL);
        playRow.setGravity(Gravity.CENTER_VERTICAL);

        playPauseButton = new ImageButton(this);
        playPauseButton.setImageResource(R.drawable.ic_play);
        playPauseButton.setBackground(ThemeHelper.roundedBg(theme.accent, dp(12)));
        playPauseButton.setColorFilter(0xFF1C1C1E);
        playPauseButton.setPadding(dp(12), dp(12), dp(12), dp(12));
        playPauseButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                togglePlayback();
            }
        });
        playRow.addView(playPauseButton, new LinearLayout.LayoutParams(dp(48), dp(48)));

        timeView = new TextView(this);
        timeView.setTextSize(14f);
        timeView.setTextColor(theme.secondary);
        timeView.setPadding(dp(12), dp(4), dp(4), dp(4));
        playRow.addView(timeView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView deleteVoiceButton = new TextView(this);
        deleteVoiceButton.setText("Borrar voz");
        deleteVoiceButton.setTextSize(15f);
        deleteVoiceButton.setTextColor(theme.danger);
        deleteVoiceButton.setPadding(dp(10), dp(10), dp(4), dp(10));
        deleteVoiceButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirmDeleteVoice();
            }
        });
        playRow.addView(deleteVoiceButton);
        playbackPanel.addView(playRow);

        seekBar = new SeekBar(this);
        try {
            seekBar.setProgressTintList(ColorStateList.valueOf(theme.accent));
            seekBar.setThumbTintList(ColorStateList.valueOf(theme.accent));
        } catch (Exception ignored) {
        }
        LinearLayout.LayoutParams seekParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        seekParams.setMargins(0, dp(4), 0, 0);
        playbackPanel.addView(seekBar, seekParams);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && player != null) {
                    timeView.setText(Note.formatDuration(progress) + " / "
                            + Note.formatDuration(note.audioDurationMs));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {
                scrubbing = true;
            }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                scrubbing = false;
                if (player != null) {
                    try {
                        player.seekTo(sb.getProgress());
                    } catch (Exception ignored) {
                    }
                }
            }
        });
        panel.addView(playbackPanel);

        voiceStatus = new TextView(this);
        voiceStatus.setTextSize(13f);
        voiceStatus.setTextColor(theme.secondary);
        voiceStatus.setVisibility(View.GONE);
        LinearLayout.LayoutParams vsParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        vsParams.setMargins(0, dp(6), 0, 0);
        panel.addView(voiceStatus, vsParams);

        return panel;
    }

    private void refreshVoiceUi() {
        boolean recording = recorder != null;
        boolean hasAudio = note.hasAudio();
        noAudioGroup.setVisibility(!recording && !hasAudio && !trashNote ? View.VISIBLE : View.GONE);
        recordingGroup.setVisibility(recording ? View.VISIBLE : View.GONE);
        playbackGroup.setVisibility(!recording && hasAudio ? View.VISIBLE : View.GONE);
        if (toolbarMicButton != null) {
            toolbarMicButton.setVisibility(!trashNote && !recording ? View.VISIBLE : View.GONE);
        }
        if (hasAudio && !recording) {
            seekBar.setMax((int) Math.min(Integer.MAX_VALUE, Math.max(note.audioDurationMs, 1)));
            seekBar.setProgress(0);
            timeView.setText("0:00 / " + Note.formatDuration(note.audioDurationMs));
            playPauseButton.setImageResource(R.drawable.ic_play);
        }
    }

    private void showVoiceStatus(String msg) {
        if (voiceStatus == null) return;
        if (msg == null || msg.length() == 0) {
            voiceStatus.setVisibility(View.GONE);
        } else {
            voiceStatus.setText(msg);
            voiceStatus.setVisibility(View.VISIBLE);
        }
    }

    // ---- Permiso y grabación ----
    private void requestRecordOrStart() {
        if (trashNote || recorder != null || noteRemoved) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startRecording();
        } else {
            pendingRecord = true;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_RECORD_AUDIO) return;
        boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (granted) {
            showVoiceStatus(null);
            if (pendingRecord) startRecording();
        } else {
            showVoiceStatus("Permiso de micrófono denegado. Puedes seguir usando notas de texto.");
            Toast.makeText(this, "Sin permiso de micrófono: la voz no estará disponible", Toast.LENGTH_LONG).show();
        }
        pendingRecord = false;
    }

    private void startRecording() {
        if (trashNote || recorder != null || noteRemoved) return;
        stopPlaybackFully();
        try {
            File dir = NoteStore.voiceDir(this);
            recordingFile = new File(dir, "voice_" + note.id + "_" + System.currentTimeMillis() + ".m4a");
            if (recordingFile.exists()) recordingFile.delete();
            previousAudioFile = note.audioFile;

            recorder = new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setOutputFile(recordingFile.getAbsolutePath());
            recorder.prepare();
            recorder.start();
            recordStartElapsed = SystemClock.elapsedRealtime();
            showVoiceStatus(null);
            if (timerView != null) timerView.setText("0:00");
            refreshVoiceUi();
            startTimer();
        } catch (Exception e) {
            releaseRecorderQuietly();
            deleteFileQuietly(recordingFile);
            recordingFile = null;
            showVoiceStatus("No se pudo iniciar la grabación. Puedes seguir usando notas de texto.");
            refreshVoiceUi();
        }
    }

    private void startTimer() {
        stopTimer();
        timerRunnable = new Runnable() {
            @Override public void run() {
                if (recorder == null) return;
                long elapsed = SystemClock.elapsedRealtime() - recordStartElapsed;
                if (timerView != null) timerView.setText(Note.formatDuration(elapsed));
                handler.postDelayed(this, 200);
            }
        };
        handler.post(timerRunnable);
    }

    private void stopTimer() {
        if (timerRunnable != null) {
            handler.removeCallbacks(timerRunnable);
            timerRunnable = null;
        }
    }

    /** Para la grabación. Si save=false (descartar/interrupción), borra el parcial. */
    private void stopRecording(boolean save) {
        if (recorder == null) {
            stopTimer();
            refreshVoiceUi();
            return;
        }
        long elapsed = SystemClock.elapsedRealtime() - recordStartElapsed;
        boolean stoppedOk = false;
        try {
            recorder.stop();
            stoppedOk = true;
        } catch (Exception ignored) {
            stoppedOk = false;
        }
        releaseRecorderQuietly();
        stopTimer();

        if (save && stoppedOk && recordingFile != null && recordingFile.exists() && recordingFile.length() > 0) {
            long duration = readDurationMs(recordingFile, elapsed);
            String oldFile = previousAudioFile;
            note.audioFile = recordingFile.getAbsolutePath().substring(
                    NoteStore.voiceDir(this).getAbsolutePath().length() + 1);
            note.audioDurationMs = duration;
            // Borra el audio anterior sustituido.
            if (oldFile != null && oldFile.length() > 0 && !oldFile.equals(note.audioFile)) {
                try {
                    new File(NoteStore.voiceDir(this), oldFile).delete();
                } catch (Exception ignored) {
                }
            }
            // Sincroniza título/cuerpo actuales y guarda todo.
            note.title = titleEdit.getText().toString();
            note.body = bodyEdit.getText().toString();
            note.modifiedAt = System.currentTimeMillis();
            NoteStore.save(this, allNotes);
            updateDateView();
            recordingFile = null;
            previousAudioFile = "";
            refreshVoiceUi();
            Toast.makeText(this, "Nota de voz guardada", Toast.LENGTH_SHORT).show();
        } else {
            deleteFileQuietly(recordingFile);
            recordingFile = null;
            previousAudioFile = "";
            refreshVoiceUi();
            if (save) {
                showVoiceStatus("La grabación quedó vacía y se descartó.");
            }
        }
    }

    private long readDurationMs(File f, long fallback) {
        MediaMetadataRetriever mmr = null;
        try {
            mmr = new MediaMetadataRetriever();
            mmr.setDataSource(f.getAbsolutePath());
            String d = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (d != null) return Long.parseLong(d);
        } catch (Exception ignored) {
        } finally {
            if (mmr != null) {
                try {
                    mmr.release();
                } catch (Exception ignored) {
                }
            }
        }
        return fallback;
    }

    private void releaseRecorderQuietly() {
        if (recorder != null) {
            try {
                recorder.release();
            } catch (Exception ignored) {
            }
            recorder = null;
        }
    }

    private void deleteFileQuietly(File f) {
        try {
            if (f != null && f.exists()) f.delete();
        } catch (Exception ignored) {
        }
    }

    // ---- Reproducción ----
    private void togglePlayback() {
        if (!note.hasAudio()) return;
        try {
            if (player == null) {
                File f = NoteStore.audioFile(this, note);
                if (f == null || !f.exists()) {
                    showVoiceStatus("No se encuentra el fichero de audio.");
                    return;
                }
                player = new MediaPlayer();
                player.setDataSource(f.getAbsolutePath());
                player.prepare();
                player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                    @Override public void onCompletion(MediaPlayer mp) {
                        stopProgressUpdates();
                        if (playPauseButton != null) playPauseButton.setImageResource(R.drawable.ic_play);
                        if (seekBar != null) seekBar.setProgress(0);
                        if (timeView != null) {
                            timeView.setText("0:00 / " + Note.formatDuration(note.audioDurationMs));
                        }
                    }
                });
            }
            if (player.isPlaying()) {
                player.pause();
                playPauseButton.setImageResource(R.drawable.ic_play);
                stopProgressUpdates();
            } else {
                player.start();
                playPauseButton.setImageResource(R.drawable.ic_pause);
                startProgressUpdates();
            }
        } catch (Exception e) {
            stopPlaybackFully();
            showVoiceStatus("No se pudo reproducir la nota de voz.");
        }
    }

    private void startProgressUpdates() {
        stopProgressUpdates();
        progressRunnable = new Runnable() {
            @Override public void run() {
                if (player == null) return;
                try {
                    if (!scrubbing) {
                        int pos = player.getCurrentPosition();
                        seekBar.setProgress(pos);
                        timeView.setText(Note.formatDuration(pos) + " / "
                                + Note.formatDuration(note.audioDurationMs));
                    }
                } catch (Exception ignored) {
                }
                handler.postDelayed(this, 250);
            }
        };
        handler.post(progressRunnable);
    }

    private void stopProgressUpdates() {
        if (progressRunnable != null) {
            handler.removeCallbacks(progressRunnable);
            progressRunnable = null;
        }
    }

    private void stopPlaybackFully() {
        stopProgressUpdates();
        if (player != null) {
            try {
                player.stop();
            } catch (Exception ignored) {
            }
            try {
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
        if (playPauseButton != null) playPauseButton.setImageResource(R.drawable.ic_play);
        if (seekBar != null) seekBar.setProgress(0);
        scrubbing = false;
    }

    private AlertDialog.Builder themedDialog() {
        int style = theme.dark ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert;
        return new AlertDialog.Builder(this, style);
    }

    private void confirmDeleteVoice() {
        themedDialog()
                .setTitle("Borrar nota de voz")
                .setMessage("Se eliminará el audio adjunto a esta nota. El texto se conserva.")
                .setPositiveButton("Borrar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        stopPlaybackFully();
                        NoteStore.deleteAudioFile(EditorActivity.this, note);
                        note.audioFile = "";
                        note.audioDurationMs = 0;
                        note.modifiedAt = System.currentTimeMillis();
                        NoteStore.save(EditorActivity.this, allNotes);
                        updateDateView();
                        refreshVoiceUi();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ---- Acciones de la barra superior ----
    private void updateToolbarButtons() {
        if (trashNote) {
            pinButton.setText("Restaurar");
            trashButton.setText("Borrar");
            trashButton.setTextColor(theme.danger);
        } else {
            pinButton.setText(note.pinned ? "Fijada" : "Fijar");
            trashButton.setText("A papelera");
            trashButton.setTextColor(theme.danger);
        }
    }

    private void onPinButtonClick() {
        if (trashNote) {
            note.trashed = false;
            note.trashedAt = 0;
            NoteStore.save(this, allNotes);
            suppressSave = true;
            finish();
            return;
        }
        if (!saveFromFields()) return; // nota vacía eliminada al guardar
        note.pinned = !note.pinned;
        note.pinnedAt = note.pinned ? System.currentTimeMillis() : 0;
        NoteStore.save(this, allNotes);
        updateToolbarButtons();
        Toast.makeText(this, note.pinned ? "Nota fijada" : "Nota desfijada", Toast.LENGTH_SHORT).show();
    }

    private void onTrashButtonClick() {
        if (trashNote) {
            themedDialog()
                    .setTitle("Borrar definitivamente")
                    .setMessage("Se borrará esta nota para siempre, incluido su audio si tiene. Esta acción no se puede deshacer.")
                    .setPositiveButton("Borrar", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            NoteStore.deleteAudioFile(EditorActivity.this, note);
                            allNotes.remove(note);
                            NoteStore.save(EditorActivity.this, allNotes);
                            suppressSave = true;
                            noteRemoved = true;
                            finish();
                        }
                    })
                    .setNegativeButton("Cancelar", null)
                    .show();
            return;
        }
        // Mover a papelera: conserva el audio para poder restaurar.
        if (noteRemoved) return;
        saveFromFields();
        if (noteRemoved) {
            // Estaba vacía: no hay nada que mover; simplemente salir.
            suppressSave = true;
            finish();
            return;
        }
        note.trashed = true;
        note.trashedAt = System.currentTimeMillis();
        note.pinned = false;
        note.pinnedAt = 0;
        NoteStore.save(this, allNotes);
        suppressSave = true;
        finish();
    }

    // ---- Autoguardado ----
    /** @return false si la nota vacía fue eliminada. */
    private boolean saveFromFields() {
        if (note == null || titleEdit == null || bodyEdit == null) return true;
        if (suppressSave || noteRemoved || trashNote) return !noteRemoved;
        String t = titleEdit.getText().toString();
        String b = bodyEdit.getText().toString();
        boolean empty = t.trim().length() == 0 && b.trim().length() == 0 && !note.hasAudio() && recorder == null;
        if (empty) {
            // Nota vacía (recién creada y abandonada, o vaciada): no queda en la lista.
            NoteStore.deleteAudioFile(this, note);
            allNotes.remove(note);
            NoteStore.save(this, allNotes);
            noteRemoved = true;
            suppressSave = true;
            return false;
        }
        if (!t.equals(note.title) || !b.equals(note.body)) {
            note.title = t;
            note.body = b;
            note.modifiedAt = System.currentTimeMillis();
        }
        NoteStore.save(this, allNotes);
        updateDateView();
        return true;
    }

    private void updateDateView() {
        if (dateView == null || note == null) return;
        long time = note.modifiedAt > 0 ? note.modifiedAt : note.createdAt;
        String formatted;
        try {
            formatted = new SimpleDateFormat("d 'de' MMMM 'de' yyyy, HH:mm", new Locale("es", "ES"))
                    .format(new Date(time));
        } catch (Exception e) {
            formatted = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date(time));
        }
        dateView.setText("Última modificación: " + formatted);
    }

    @Override
    public void onBackPressed() {
        saveFromFields();
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Si la grabación se interrumpe, limpia el parcial y ningún estado queda colgado.
        if (recorder != null) {
            stopRecording(false);
        }
        stopPlaybackFully();
        handler.removeCallbacks(autosaveRunnable);
        if (!suppressSave) saveFromFields();
    }

    @Override
    protected void onDestroy() {
        if (recorder != null) {
            releaseRecorderQuietly();
            deleteFileQuietly(recordingFile);
            recordingFile = null;
        }
        stopTimer();
        stopPlaybackFully();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
