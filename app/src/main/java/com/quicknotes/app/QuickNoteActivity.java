package com.quicknotes.app;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsAnimationCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.util.List;

/**
 * Transparent overlay — opens instantly over the home screen.
 * Keyboard fires immediately. Every keystroke auto-saves (300ms debounce).
 * No Save button. Press Back = done.
 */
public class QuickNoteActivity extends AppCompatActivity {

    private NoteStorage storage;
    private Note        activeNote;
    private EditText    etNote;

    private final Handler  saveHandler  = new Handler(Looper.getMainLooper());
    private       Runnable saveRunnable = null;
    private static final long DEBOUNCE_MS = 300;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Edge-to-edge is enforced on Android 15 (API 35) targets.
        // We manage insets manually so the card sits below the status bar.
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        // Read storage BEFORE layout inflation so data is ready on first frame
        storage    = new NoteStorage(this);
        activeNote = storage.getActiveNote();

        setContentView(R.layout.activity_quick_note);

        etNote = findViewById(R.id.etNote);
        View noteCard        = findViewById(R.id.noteCard);
        ImageButton btnNew   = findViewById(R.id.btnNew);
        ImageButton btnList  = findViewById(R.id.btnList);
        ImageButton btnClose = findViewById(R.id.btnClose);

        // Push the card below the status bar via top margin — not padding,
        // so the card background doesn't bleed behind the status bar.
        ViewCompat.setOnApplyWindowInsetsListener(noteCard, (v, insets) -> {
            int statusBarHeight = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            ViewGroup.MarginLayoutParams params =
                    (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            params.topMargin = statusBarHeight;
            v.setLayoutParams(params);
            return insets;
        });

        // Gesture back on Android 11-12 closes the keyboard FIRST, then sends back
        // to the app — causing a visible two-step dismiss.
        // Fix: listen for the keyboard hide animation STARTING. The moment the
        // keyboard begins to animate away (for any reason), we call finish()
        // simultaneously so both the keyboard and the overlay close together.
        ViewCompat.setWindowInsetsAnimationCallback(
            getWindow().getDecorView(),
            new WindowInsetsAnimationCompat.Callback(
                    WindowInsetsAnimationCompat.Callback.DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
                @Override
                public WindowInsetsAnimationCompat.BoundsCompat onStart(
                        WindowInsetsAnimationCompat animation,
                        WindowInsetsAnimationCompat.BoundsCompat bounds) {
                    if ((animation.getTypeMask() & WindowInsetsCompat.Type.ime()) == 0)
                        return bounds;
                    WindowInsetsCompat cur = ViewCompat.getRootWindowInsets(
                            getWindow().getDecorView());
                    if (cur != null
                            && !cur.isVisible(WindowInsetsCompat.Type.ime())
                            && !isFinishing()) {
                        flushSave();
                        finish();
                    }
                    return bounds;
                }

                @Override
                public WindowInsetsCompat onProgress(
                        WindowInsetsCompat insets,
                        List<WindowInsetsAnimationCompat> runningAnimations) {
                    return insets;
                }
            });

        // Android 13+ gesture back fires OnBackPressedCallback before IME acts.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                flushSave();
                finish();
            }
        });

        // Load active note — cursor at end, add newline if note has content
        String initial = activeNote.text;
        if (!initial.isEmpty() && !initial.endsWith("\n")) initial += "\n";
        etNote.setText(initial);
        etNote.setSelection(etNote.getText().length());

        // Force keyboard open the moment the window gains focus —
        // more reliable than post() which depends on frame timing.
        etNote.requestFocus();

        // Auto-save on every keystroke
        etNote.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                activeNote.text = s.toString();
                scheduleSave();
            }
        });

        // + New note button
        btnNew.setOnClickListener(v -> {
            flushSave();
            activeNote = storage.createNewNote();
            etNote.setText("");
            etNote.requestFocus();
        });

        // Open all notes list
        btnList.setOnClickListener(v -> {
            flushSave();
            startActivity(new android.content.Intent(this, NotesListActivity.class));
        });

        // Close (same as Back)
        btnClose.setOnClickListener(v -> finish());

        // Tap dim background → close
        findViewById(R.id.dimBackground).setOnClickListener(v -> finish());
    }

    /**
     * singleInstance means onCreate only runs once. Every subsequent launch
     * (widget tap, note list tap) fires onNewIntent. Reload active note here.
     */
    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        flushSave(); // save whatever was open
        activeNote = storage.getActiveNote();
        String text = activeNote.text;
        if (!text.isEmpty() && !text.endsWith("\n")) text += "\n";
        etNote.setText(text);
        etNote.setSelection(etNote.getText().length());
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && etNote != null) {
            WindowInsetsControllerCompat controller =
                    WindowCompat.getInsetsController(getWindow(), etNote);
            controller.show(WindowInsetsCompat.Type.ime());
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        flushSave();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        saveHandler.removeCallbacks(saveRunnable);
        NoteWidgetProvider.refreshAll(this);
    }

    // Hardware back key — intercept BEFORE the IME can consume it,
    // so both the keyboard and the overlay close in one single press.
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK
                && event.getAction() == KeyEvent.ACTION_UP) {
            flushSave();
            finish();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private void scheduleSave() {
        if (saveRunnable != null) saveHandler.removeCallbacks(saveRunnable);
        saveRunnable = () -> {
            // Fast path — updates only the text cache, no JSON round-trip.
            // flushSave() (called on pause/close) does the full JSON persist.
            storage.saveNoteText(activeNote);
            NoteWidgetProvider.refreshAll(QuickNoteActivity.this);
        };
        saveHandler.postDelayed(saveRunnable, DEBOUNCE_MS);
    }

    private void flushSave() {
        if (saveRunnable != null) saveHandler.removeCallbacks(saveRunnable);
        activeNote.text = etNote.getText().toString();
        storage.saveNote(activeNote);
        NoteWidgetProvider.refreshAll(this);
    }
}
