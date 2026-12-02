package org.libsdl.app;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.Window;
import android.view.WindowManager;

public class BorealisHandler extends Handler {
    public BorealisHandler() {
        super(Looper.getMainLooper());
    }

    @Override
    public void handleMessage(Message msg) {
        super.handleMessage(msg);
        switch (msg.what) {
            case 0:
                if (!(msg.obj instanceof Activity)) {
                    return;
                }
                Window window = ((Activity) msg.obj).getWindow();
                if (window == null) {
                    return;
                }
                WindowManager.LayoutParams lp = window.getAttributes();
                lp.screenBrightness = msg.arg1 / 255.0f;
                if (lp.screenBrightness < 0.04f) lp.screenBrightness = 0.04f;
                window.setAttributes(lp);
                break;
        }
    }
}