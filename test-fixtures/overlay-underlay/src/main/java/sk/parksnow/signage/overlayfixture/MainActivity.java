package sk.parksnow.signage.overlayfixture;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.net.Uri;
import android.util.Log;
import android.view.WindowManager;
import android.view.MotionEvent;
import android.widget.VideoView;

/** Deliberately pauses video when covered by a normal Activity, like the reported QEX behavior. */
public class MainActivity extends Activity {
    private final Handler timer = new Handler();
    private VideoView video;
    private boolean resumed;
    private int loops;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            Log.i("ParkSnowUnderlay", "resumed=" + resumed + " playing=" + video.isPlaying()
                + " position=" + video.getCurrentPosition() + " loops=" + loops);
            timer.postDelayed(this, 1000);
        }
    };
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        video = new VideoView(this);
        setContentView(video);
        video.setVideoURI(Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.loop));
        video.setOnPreparedListener(mp -> { mp.setVolume(0, 0); if (resumed) video.start(); });
        video.setOnCompletionListener(mp -> { loops++; if (resumed) video.start(); });
        timer.post(tick);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) Log.i("ParkSnowUnderlay", "TOUCH_DOWN");
        return super.dispatchTouchEvent(event);
    }
    @Override public void onResume() { super.onResume(); resumed = true; video.start(); Log.i("ParkSnowUnderlay", "RESUMED"); }
    @Override public void onPause() { resumed = false; video.pause(); Log.i("ParkSnowUnderlay", "PAUSED"); super.onPause(); }
    @Override public void onDestroy() { timer.removeCallbacksAndMessages(null); video.stopPlayback(); super.onDestroy(); }
}
