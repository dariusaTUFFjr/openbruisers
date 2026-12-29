package org.openbruisers.play;

import android.os.Bundle;
import android.os.FileObserver;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.openbruisers.test.RunnerActivity;

/** GameMaker's own activity with our touch controls on top. */
public final class PlayActivity extends RunnerActivity {
    /** Written by the game when what it is doing changes, see tools/hooks. */
    private static final String STATE_FILE = "obr_mode.txt";

    private final TouchPad pad = new TouchPad();
    private TouchControls controls;
    private FileObserver watcher;
    private boolean running;
    private int edits;
    private LayoutEditor editor;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        controls = new TouchControls(this, pad);
        addContentView(controls, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        File state = new File(getFilesDir(), STATE_FILE);
        state.delete();
        watcher = new FileObserver(getFilesDir(), FileObserver.CLOSE_WRITE | FileObserver.MOVED_TO) {
            @Override public void onEvent(int event, String path) {
                if (STATE_FILE.equals(path)) readMode(state);
            }
        };
        watcher.startWatching();
        LastExit.tell(this);
    }

    private void readMode(File state) {
        String word;
        try {
            word = new String(Files.readAllBytes(state.toPath()), StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            return; // the next change comes with a new file
        }
        Layouts.State now = Layouts.State.parse(word);
        runOnUiThread(() -> {
            if (!running) pad.connect(); // the game runs now, so it can take a controller
            running = true;
            controls.setState(now);
            if (now.edits() != edits) {
                edits = now.edits();
                if (edits > 0) edit();
            }
        });
    }

    private void edit() {
        if (editor != null) return;
        controls.setVisibility(View.INVISIBLE);
        controls.releaseAll();
        editor = new LayoutEditor(this, this::endEdit);
        addContentView(editor, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void endEdit() {
        ((ViewGroup) editor.getParent()).removeView(editor);
        editor = null;
        controls.setVisibility(View.VISIBLE);
        controls.reload();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (controls == null) return;
        if (!focused) controls.releaseAll();
        controls.setVisibility(focused && editor == null ? View.VISIBLE : View.INVISIBLE); // no buttons beside a message
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK && !event.isFromSource(InputDevice.SOURCE_GAMEPAD) && running) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                if (editor != null) endEdit();
                else controls.back();
            }
            return true;
        }
        if (event.isFromSource(InputDevice.SOURCE_GAMEPAD) && controls != null) controls.controllerUsed();
        return super.dispatchKeyEvent(event);
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (event.isFromSource(InputDevice.SOURCE_JOYSTICK) && controls != null) controls.controllerUsed();
        return super.dispatchGenericMotionEvent(event);
    }

    @Override public void onDestroy() {
        if (watcher != null) watcher.stopWatching();
        super.onDestroy();
    }
}
