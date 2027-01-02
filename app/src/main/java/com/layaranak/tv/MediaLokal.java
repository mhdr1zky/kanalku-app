package com.layaranak.tv;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Pemutar satu dokumen. URI tidak dikirim ke WebView atau HP. */
final class MediaLokal {
    private final Activity tv;
    private final Core core;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable selesai;
    private Dialog dialog;
    private VideoView video;
    private MediaPlayer player;
    private TextView hud;
    private int volume, seq = 1000000000;
    private long last, remainder, showUntil;
    private boolean playing;

    MediaLokal(Activity tv, Core core, Runnable selesai) {
        this.tv = tv;
        this.core = core;
        this.selesai = selesai;
    }
    boolean active() { return dialog != null; }
    private boolean allowed() { return core.left() != 0 && !core.sleeping(); }
    private void info(String s) { Toast.makeText(tv, s, Toast.LENGTH_LONG).show(); }
    void open(Uri uri) {
        close();
        if (!allowed()) { info("Waktu menonton sudah habis."); return; }
        dialog = new Dialog(tv, android.R.style.Theme_Material_NoActionBar_Fullscreen);
        FrameLayout frame = new FrameLayout(tv);
        frame.setBackgroundColor(Color.BLACK);
        video = new VideoView(tv);
        frame.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        hud = new TextView(tv);
        hud.setPadding(18,18,18,18);
        hud.setGravity(Gravity.CENTER);
        hud.setTextColor(Color.WHITE);
        hud.setBackgroundColor(0xCF00205E);
        hud.setTextSize(17);
        hud.setText("Membuka video…    •    Kembali untuk batal");
        frame.addView(hud, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        dialog.setContentView(frame);
        dialog.setOnCancelListener(d -> close());
        dialog.setOnKeyListener((d,key,event) -> {
            switch(key) {
                case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: case KeyEvent.KEYCODE_MEDIA_PAUSE:
                case KeyEvent.KEYCODE_MEDIA_PLAY: case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_MEDIA_REWIND:
                case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD: case KeyEvent.KEYCODE_MEDIA_STOP:
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        if (key == KeyEvent.KEYCODE_MEDIA_STOP) close();
                        else if (player != null) {
                            if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_MEDIA_REWIND) seek(pos()-10);
                            else if (key == KeyEvent.KEYCODE_DPAD_RIGHT || key == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) seek(pos()+10);
                            else toggle(key == KeyEvent.KEYCODE_MEDIA_PLAY || (key != KeyEvent.KEYCODE_MEDIA_PAUSE && !playing));
                        }
                    }
                    return true;
                default: return false;
            }
        });
        video.setOnClickListener(v -> toggle(!playing));
        hud.setOnClickListener(v -> toggle(!playing));
        final VideoView view = video;
        video.setOnErrorListener((mp, what, extra) -> {
            if (view == video) error();
            return true;
        });
        video.setOnCompletionListener(mp -> { if (view == video) close(); });
        video.setOnPreparedListener(mp -> {
            if (view != video) return;
            player = mp;
            volume(core.opt("vol"));
            toggle(true);
        });
        dialog.show();
        dialog.getWindow().setLayout(-1,-1);
        seq++;
        last = SystemClock.elapsedRealtime();
        try { video.setVideoURI(uri); handler.postDelayed(tick, 500); }
        catch (RuntimeException e) { error(); }
    }
    private void error() {
        info("Video tidak bisa dibuka. Periksa USB, izin berkas, atau format video.");
        close();
    }
    private int pos() { return Math.max(0, video.getCurrentPosition()/1000); }
    private int duration() { return Math.max(0, video.getDuration()/1000); }
    private void seek(int seconds) {
        if (duration() > 0) video.seekTo(Math.min(duration(), Math.max(0, seconds))*1000);
        show();
    }
    private void volume(int n) {
        volume = Math.max(0, Math.min(100, n));
        player.setVolume(volume/100f, volume/100f);
    }
    private void toggle(boolean run) {
        if (player == null) return;
        account();
        if (!allowed()) { close(); return; }
        if (run) {
            video.start();
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            video.pause();
            dialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        playing = run;
        show();
    }
    private void account() {
        long now = SystemClock.elapsedRealtime();
        if (playing) {
            remainder += Math.max(0, now-last);
            if (remainder >= 1000) {
                core.tick((int)(remainder/1000));
                remainder %= 1000;
            }
        }
        last = now;
    }
    private static String clock(int s) {
        return (s/60)+":"+(s%60 < 10 ? "0":"")+(s%60);
    }
    private void show() { showUntil = SystemClock.elapsedRealtime()+3500; render(); }
    private void render() {
        if (player == null) return;
        boolean visible = !playing || SystemClock.elapsedRealtime() < showUntil;
        hud.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible) hud.setText(clock(pos())+" / "+clock(duration())+"    •    OK  "+
            (playing ? "Jeda" : "Putar")+"    •    ◀ ▶  10 detik    •    Kembali  Tutup");
    }
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!active()) return;
            account();
            if (!allowed()) { info("Waktu menonton sudah habis."); close(); return; }
            render();
            handler.postDelayed(this, 500);
        }
    };
    JSONObject remote(String action, int value, int id) throws JSONException {
        JSONObject result = new JSONObject().put("active", false);
        if (player == null) return result.put("loading", true);
        if (!allowed()) { close(); return result; }
        if (id == seq) {
            switch (action) {
                case "stop": close(); return result;
                case "play": toggle(true); break;
                case "pause": toggle(false); break;
                case "seek": seek(value); break;
                case "volume": volume(value); break;
            }
        }
        if (!active()) return result;
        return result.put("active",true).put("video",seq).put("title","Video lokal")
            .put("time",pos()).put("duration",duration()).put("paused",!playing)
            .put("volume",volume).put("prev",false).put("next",false)
            .put("pos",0).put("choices",new JSONArray());
    }
    void close() {
        if (!active()) return;
        account();
        playing = false;
        handler.removeCallbacks(tick);
        Dialog old = dialog;
        VideoView view = video;
        dialog = null; video = null; player = null; hud = null;
        view.stopPlayback();
        old.dismiss();
        selesai.run();
    }
}
