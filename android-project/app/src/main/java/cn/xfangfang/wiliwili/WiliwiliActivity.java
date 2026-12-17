package cn.xfangfang.wiliwili;

import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.util.Log;
import android.view.KeyEvent;
import android.view.Window;
import android.view.WindowManager;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Enumeration;

import org.libsdl.app.BorealisHandler;
import org.libsdl.app.PlatformUtils;
import org.libsdl.app.SDLActivity;
import org.libsdl.app.SDLControllerManager;

/**
 * wiliwili Android entry point.
 *
 * <h2>Gamepad</h2>
 * Fully wired in borealis'
 * {@code library/borealis/library/lib/platforms/sdl/sdl_input.cpp}:
 * SDL_BUTTONS_MAPPING covers DPAD / A-B-X-Y / LB-RB / start-select, the analog
 * sticks are read with a 16383.5f deadzone, LT/RT triggers with 3276.7f, and
 * rumble goes through SDL_GameControllerRumble. No Java code needed.
 *
 * <h2>Android TV remote</h2>
 * An Android TV remote advertises SOURCE_DPAD, so SDLControllerManager treats
 * it as a joystick and translates its buttons through getButtonMask():
 * DPAD_CENTER -&gt; A, BACK -&gt; B, MENU -&gt; START, DPAD_* -&gt; DPAD_*.
 * borealis then maps those onto BUTTON_A / BUTTON_B / BUTTON_X and
 * BUTTON_NAV_*. Remotes that only advertise SOURCE_KEYBOARD take the keyboard
 * path instead, where borealis has an explicit
 * {@code // Android tv remote control} block (SDL_SCANCODE_UP/DOWN/LEFT/RIGHT
 * -&gt; BUTTON_NAV_*, MENU -&gt; BUTTON_X, AC_BACK -&gt; BUTTON_B).
 *
 * <h2>The one gap this class closes</h2>
 * Media keys are in neither the joystick button mask nor borealis' keyboard
 * mapping: SDL turns them into SDL_SCANCODE_AUDIOPLAY / AUDIOSTOP / AUDIONEXT /
 * AUDIOPREV / AUDIOREWIND / AUDIOFASTFORWARD, and sdl_input.cpp never consumes
 * those scancodes, so the remote's transport buttons are dead. We rewrite them
 * to the printable keys wiliwili binds by default (config_helper.cpp):
 * space = shortcut_video_pause, ] = shortcut_forward, [ = shortcut_rewind.
 */
public class WiliwiliActivity extends SDLActivity
{
    /**
     * Rewrites the Android key codes SDL/borealis cannot use into ones they can.
     *
     * @param keyCode  the original Android key code
     * @param deviceId the originating input device id
     * @return the key code SDL should see
     */
    private static int remapKeyCode(int keyCode, int deviceId) {
        switch (keyCode) {
            // Media keys -> default wiliwili shortcuts.
            // These key codes are absent from SDLControllerManager.getButtonMask(),
            // so they always travel the keyboard path and the rewrite is safe for
            // gamepads as well.
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                // -> SDL_SCANCODE_SPACE -> BRLS_KBD_KEY_SPACE -> shortcut_video_pause
                return KeyEvent.KEYCODE_SPACE;

            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                // -> SDL_SCANCODE_RIGHTBRACKET -> shortcut_forward
                return KeyEvent.KEYCODE_RIGHT_BRACKET;

            case KeyEvent.KEYCODE_MEDIA_REWIND:
                // -> SDL_SCANCODE_LEFTBRACKET -> shortcut_rewind
                return KeyEvent.KEYCODE_LEFT_BRACKET;

            // OK button of a remote that is NOT recognised as a joystick.
            // Such a device skips getButtonMask(), so SDL maps DPAD_CENTER to
            // SDL_SCANCODE_SELECT, which borealis never consumes. Rewriting it to
            // ENTER makes it reach BUTTON_A through SDL_SCANCODE_RETURN.
            // Devices that do advertise SOURCE_DPAD are left untouched so the
            // normal joystick path (DPAD_CENTER -> A) keeps working.
            case KeyEvent.KEYCODE_DPAD_CENTER:
                if (!SDLControllerManager.isDeviceSDLJoystick(deviceId)) {
                    return KeyEvent.KEYCODE_ENTER;
                }
                return keyCode;

            default:
                return keyCode;
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        final int keyCode = remapKeyCode(event.getKeyCode(), event.getDeviceId());
        if (keyCode == event.getKeyCode()) {
            return super.dispatchKeyEvent(event);
        }

        final KeyEvent remapped = new KeyEvent(
                event.getDownTime(), event.getEventTime(), event.getAction(),
                keyCode, event.getRepeatCount(), event.getMetaState(),
                event.getDeviceId(), event.getScanCode(), event.getFlags());
        return super.dispatchKeyEvent(remapped);
    }

    /**
     * Exports the device's trusted root CA certificates from AndroidCAStore into
     * {@code <filesDir>/cacert.pem} so libcurl + mbedtls can verify HTTPS on
     * Android 14-17 / HyperOS 4.0 where system CAs moved to the Conscrypt APEX.
     */
    private void exportSystemCaBundle() {
        try {
            File filesDir = getFilesDir();
            if (filesDir == null) return;
            File outFile = new File(filesDir, "cacert.pem");
            File markerFile = new File(filesDir, "cacert.fingerprint");
            String fingerprint = Build.FINGERPRINT != null ? Build.FINGERPRINT : "unknown";

            if (outFile.exists() && outFile.length() > 0 && markerFile.exists()) {
                byte[] buf = new byte[(int) Math.min(markerFile.length(), 1024)];
                try (FileInputStream fis = new FileInputStream(markerFile)) {
                    int n = fis.read(buf);
                    if (n > 0 && fingerprint.equals(new String(buf, 0, n, StandardCharsets.UTF_8))) {
                        return;
                    }
                }
            }

            KeyStore ks = KeyStore.getInstance("AndroidCAStore");
            ks.load(null, null);
            File tmpFile = new File(filesDir, "cacert.pem.tmp");
            try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(tmpFile))) {
                Enumeration<String> aliases = ks.aliases();
                while (aliases.hasMoreElements()) {
                    String alias = aliases.nextElement();
                    Certificate cert = ks.getCertificate(alias);
                    if (cert instanceof X509Certificate) {
                        bos.write("-----BEGIN CERTIFICATE-----\n".getBytes(StandardCharsets.US_ASCII));
                        byte[] encoded = Base64.encode(cert.getEncoded(), Base64.DEFAULT);
                        bos.write(encoded);
                        if (encoded.length == 0 || encoded[encoded.length - 1] != '\n') {
                            bos.write('\n');
                        }
                        bos.write("-----END CERTIFICATE-----\n".getBytes(StandardCharsets.US_ASCII));
                    }
                }
                bos.flush();
            }
            if (tmpFile.length() > 0) {
                if (!tmpFile.renameTo(outFile)) {
                    // Fallback copy if rename failed
                    try (FileInputStream in = new FileInputStream(tmpFile);
                         FileOutputStream out = new FileOutputStream(outFile)) {
                        byte[] buf = new byte[8192];
                        int len;
                        while ((len = in.read(buf)) > 0) {
                            out.write(buf, 0, len);
                        }
                    }
                    tmpFile.delete();
                }
                try (FileOutputStream fos = new FileOutputStream(markerFile)) {
                    fos.write(fingerprint.getBytes(StandardCharsets.UTF_8));
                }
            } else {
                tmpFile.delete();
            }
        } catch (Throwable t) {
            Log.w("wiliwili", "Failed to export AndroidCAStore bundle: " + t.getMessage());
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        exportSystemCaBundle();
        super.onCreate(savedInstanceState);

        // Extend rendering into display cutout / punch-hole areas so landscape
        // fullscreen does not leave side letterbox bars on modern phones.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Window window = getWindow();
            if (window != null) {
                WindowManager.LayoutParams lp = window.getAttributes();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
                } else {
                    lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                }
                window.setAttributes(lp);
            }
        }

        // Receive brightness changes from borealis
        PlatformUtils.borealisHandler = new BorealisHandler();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        // borealis heavily uses static variables, the activity cannot be
        // recreated in place under SDL2, force exit instead (same as the
        // borealis demo project)
        System.exit(0);
    }

    @Override
    protected String[] getLibraries() {
        // Load C++ STL first, then SDL2, prebuilt libmpv and the wiliwili app (SDL_main)
        return new String[] {
                "c++_shared",
                "SDL2",
                "mpv",
                "wiliwili"
        };
    }
}
