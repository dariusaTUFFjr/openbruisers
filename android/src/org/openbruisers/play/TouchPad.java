package org.openbruisers.play;

import android.view.KeyEvent;

import com.yoyogames.runner.RunnerJNILib;

/** The gamepad that the touch buttons press. The runner sees it as one more controller. */
final class TouchPad {
    /** Android numbers real devices from 1 up, so this one never meets a real controller. */
    private static final int ID = 0x0B2D;
    private static final int XBOX_VENDOR = 0x045E, XBOX_PRODUCT = 0x028E;
    private static final int AXES = 4;
    private static final int BUTTONS = 0x7FFF;

    static final int A = KeyEvent.KEYCODE_BUTTON_A, B = KeyEvent.KEYCODE_BUTTON_B;
    static final int X = KeyEvent.KEYCODE_BUTTON_X, Y = KeyEvent.KEYCODE_BUTTON_Y;
    static final int L1 = KeyEvent.KEYCODE_BUTTON_L1, R1 = KeyEvent.KEYCODE_BUTTON_R1;
    static final int L2 = KeyEvent.KEYCODE_BUTTON_L2, R2 = KeyEvent.KEYCODE_BUTTON_R2;
    static final int L3 = KeyEvent.KEYCODE_BUTTON_THUMBL, R3 = KeyEvent.KEYCODE_BUTTON_THUMBR;
    static final int UP = KeyEvent.KEYCODE_DPAD_UP, LEFT = KeyEvent.KEYCODE_DPAD_LEFT, RIGHT = KeyEvent.KEYCODE_DPAD_RIGHT;
    static final int START = KeyEvent.KEYCODE_BUTTON_START;

    private boolean connected;

    void connect() {
        if (connected || RunnerJNILib.ms_loadLibraryFailed) return;
        RunnerJNILib.onGPDeviceAdded(ID, "Xbox 360 Controller", "openbruisers-touch", XBOX_PRODUCT, XBOX_VENDOR,
                AXES, 1, BUTTONS);
        connected = true;
    }

    void disconnect() {
        if (!connected) return;
        RunnerJNILib.onGPDeviceRemoved(ID);
        connected = false;
    }

    void key(int code, boolean down) {
        if (!connected) return;
        if (code == UP) dpad(0, down ? -1 : 0);
        else if (code == LEFT || code == RIGHT) dpad(down ? code == LEFT ? -1 : 1 : 0, 0);
        else if (down) RunnerJNILib.onGPKeyDown(ID, code);
        else RunnerJNILib.onGPKeyUp(ID, code);
    }

    /** The d-pad goes as a hat: the engine's key table has a wrong number for down. x and y are -1, 0 or 1; up is -1. */
    void dpad(int x, int y) {
        if (connected) RunnerJNILib.onGPNativeHat(ID, 0, x, y);
    }

    /** Stick 0 is the left one, 1 the right one. From -1 to 1. */
    void stick(int stick, float x, float y) {
        if (!connected) return;
        RunnerJNILib.onGPNativeAxis(ID, stick * 2, x);
        RunnerJNILib.onGPNativeAxis(ID, stick * 2 + 1, y);
    }
}
