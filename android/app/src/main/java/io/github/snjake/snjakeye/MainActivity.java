package io.github.snjake.snjakeye;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.net.InetAddress;
import java.util.concurrent.CompletableFuture;

public final class MainActivity extends ComponentActivity {
    private PreviewView preview;
    private Button action;
    private TextView status, title, hint, lens;
    private View flip;
    private CameraFeed feed;
    private WifiAddress wifiAddress;
    private Session session;
    private AlertDialog dialog;
    private boolean wifi, front, paused, foreground;
    private final ActivityResultLauncher<String> permission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), allowed -> {
                if (foreground) refresh();
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        preview = findViewById(R.id.preview);
        preview.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        findViewById(R.id.viewfinder).setClipToOutline(true);
        status = findViewById(R.id.status);
        title = findViewById(R.id.title);
        hint = findViewById(R.id.hint);
        action = findViewById(R.id.action);
        lens = findViewById(R.id.lens);
        flip = findViewById(R.id.flip);
        flip.setOnClickListener(v -> swap());
        wifi = getPreferences(MODE_PRIVATE).getBoolean("wifi", false);
        wifiAddress = new WifiAddress(this, () -> {
            if (foreground && wifi && !paused) refresh();
        });
        RadioGroup modes = findViewById(R.id.modes);
        modes.check(wifi ? R.id.wifi : R.id.usb);
        modes.setOnCheckedChangeListener((group, checked) -> {
            wifi = checked == R.id.wifi;
            getPreferences(MODE_PRIVATE).edit().putBoolean("wifi", wifi).apply();
            refresh();
        });
        layoutPanels();
        if (!permitted()) permission.launch(Manifest.permission.CAMERA);
        var provider = ProcessCameraProvider.getInstance(this);
        provider.addListener(() -> {
            if (isDestroyed()) return;
            try {
                feed = new CameraFeed(provider.get());
                front = !feed.has(false);
                if (foreground) refresh();
            } catch (Exception e) {
                cameraError(e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private boolean permitted() {
        return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    private void layoutPanels() {
        boolean wide = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout root = findViewById(R.id.root);
        root.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        int margin = Math.round(18 * getResources().getDisplayMetrics().density);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, window) -> {
            var bars = window.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left + margin, bars.top + margin, bars.right + margin, bars.bottom + margin);
            return window;
        });
        View display = root.getChildAt(0);
        display.getLayoutParams().height = wide ? ViewGroup.LayoutParams.MATCH_PARENT : 0;
        display.getLayoutParams().width = wide ? 0 : ViewGroup.LayoutParams.MATCH_PARENT;
        LinearLayout.LayoutParams controls = (LinearLayout.LayoutParams) findViewById(R.id.controls).getLayoutParams();
        controls.width = wide ? Math.round(getResources().getDisplayMetrics().widthPixels * 0.39f)
                : ViewGroup.LayoutParams.MATCH_PARENT;
        controls.setMarginStart(wide ? margin : 0);
        root.requestLayout();
        root.requestApplyInsets();
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        layoutPanels();
        if (session != null) bind();
    }

    @Override protected void onStart() {
        super.onStart();
        foreground = true;
        refresh();
    }

    @Override protected void onStop() {
        foreground = false;
        disconnect();
        super.onStop();
    }

    @Override protected void onDestroy() {
        wifiAddress.release();
        if (feed != null) feed.release();
        super.onDestroy();
    }

    private void disconnect() {
        if (dialog != null) dialog.dismiss();
        if (session != null) session.server.close();
        session = null;
        if (feed != null) feed.stop();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        preview.setVisibility(View.INVISIBLE);
        flip.setVisibility(View.GONE);
        lens.setVisibility(View.GONE);
    }

    private void refresh() {
        disconnect();
        show(R.string.offline, R.string.offline, R.string.pause_hint, R.string.start);
        action.setOnClickListener(v -> { paused = session != null; refresh(); });
        if (paused || !foreground) return;
        if (!permitted()) {
            show(R.string.offline, R.string.camera_error, R.string.permission, R.string.settings);
            action.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()))));
            return;
        }
        if (feed == null) {
            status.setText(R.string.starting);
            return;
        }
        InetAddress address = wifi ? wifiAddress.get() : InetAddress.getLoopbackAddress();
        if (address == null) {
            show(R.string.offline, R.string.no_wifi, R.string.wifi_hint, R.string.retry);
            return;
        }
        session = new Session(address);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        preview.setVisibility(View.VISIBLE);
        status.setText(R.string.starting);
        bind();
    }

    private void show(int badge, int heading, int description, int button) {
        status.setText(badge);
        status.setTextColor(badge == R.string.live ? 0xFF64E7C3 : 0xFFCBD6E7);
        title.setText(heading);
        hint.setText(description);
        action.setText(button);
    }

    private void swap() {
        if (session == null || !feed.has(!front)) return;
        front = !front;
        bind();
    }

    private void bind() {
        try {
            feed.bind(this, preview, front, session.server);
            lens.setVisibility(View.VISIBLE);
            lens.setText(front ? R.string.front : R.string.back);
            flip.setVisibility(feed.has(!front) ? View.VISIBLE : View.GONE);
        } catch (Exception e) {
            cameraError(e);
        }
    }

    private void cameraError(Exception e) {
        Log.e("SnJakEye", "Cannot start camera", e);
        disconnect();
        show(R.string.offline, R.string.camera_error, R.string.diag, R.string.retry);
    }

    private final class Session implements CameraServer.Events {
        final CameraServer server;
        final InetAddress address;

        Session(InetAddress address) {
            this.address = address;
            server = new CameraServer(address, this);
        }

        private void post(Runnable work) {
            runOnUiThread(() -> { if (session == this) work.run(); });
        }

        public void waiting() {
            post(() -> {
                if (dialog != null) dialog.dismiss();
                show(R.string.waiting, R.string.usb_title, wifi ? R.string.wifi_hint : R.string.usb_hint, R.string.stop);
                if (wifi) title.setText(address.getHostAddress());
            });
        }

        public void confirm(String code, CompletableFuture<Boolean> decision) {
            post(() -> dialog = new AlertDialog.Builder(MainActivity.this)
                    .setTitle(R.string.confirm).setMessage(getString(R.string.code, code))
                    .setPositiveButton(R.string.accept, (d, i) -> decision.complete(true))
                    .setNegativeButton(R.string.reject, (d, i) -> decision.complete(false))
                    .setOnCancelListener(d -> decision.complete(false)).show());
        }

        public void streaming() {
            post(() -> {
                show(R.string.live, R.string.live, R.string.stream_hint, R.string.stop);
                title.setText(getString(R.string.stream_title, wifi ? "Wi-Fi" : "USB"));
            });
        }

        public void switchCamera() { post(MainActivity.this::swap); }

        public void failed() {
            post(() -> {
                disconnect();
                show(R.string.offline, R.string.error, R.string.pause_hint, R.string.retry);
            });
        }
    }
}
