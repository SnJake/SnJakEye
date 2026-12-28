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
import android.view.WindowManager;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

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
    private Guide guide;
    private boolean wifi, front, paused, foreground;
    private final ActivityResultLauncher<String> permission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), allowed -> {
                getPreferences(MODE_PRIVATE).edit().putBoolean("asked", true).apply();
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
        findViewById(R.id.desktop).setOnClickListener(v -> showGuide(true));
        findViewById(R.id.privacy).setOnClickListener(v -> showGuide(false));
        lens = findViewById(R.id.lens);
        flip = findViewById(R.id.flip);
        flip.setOnClickListener(v -> swap());
        wifi = getPreferences(MODE_PRIVATE).getBoolean("wifi", true);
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
        ScreenLayout.arrange(findViewById(R.id.root));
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

    private void showGuide(boolean desktop) {
        if (guide != null && guide.isShowing()) return;
        guide = new Guide(this, desktop);
        guide.show();
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        ScreenLayout.arrange(findViewById(R.id.root));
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
        if (guide != null) guide.dismiss();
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
        findViewById(R.id.empty).setVisibility(View.VISIBLE);
        flip.setVisibility(View.GONE);
        lens.setVisibility(View.GONE);
    }

    private void refresh() {
        disconnect();
        show(R.string.offline, R.string.paused, R.string.pause_hint, R.string.start);
        action.setOnClickListener(v -> { paused = session != null; refresh(); });
        if (paused || !foreground) return;
        if (!permitted()) {
            boolean settingsOnly = getPreferences(MODE_PRIVATE).getBoolean("asked", false)
                    && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA);
            show(R.string.offline, R.string.access_title, settingsOnly ? R.string.blocked : R.string.access_hint,
                    settingsOnly ? R.string.settings : R.string.start);
            action.setOnClickListener(v -> {
                if (settingsOnly) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
                else permission.launch(Manifest.permission.CAMERA);
            });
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
        findViewById(R.id.empty).setVisibility(View.GONE);
        status.setText(R.string.starting);
        bind();
    }

    private void show(int badge, int heading, int description, int button) {
        status.setText(badge);
        status.setTextColor(badge == R.string.live ? 0xFF64E7C3 : 0xFFCBD6E7);
        title.setText(heading);
        hint.setText(description);
        action.setText(button);
        action.setBackgroundResource(button == R.string.stop ? R.drawable.panel : R.drawable.active);
        action.setTextColor(button == R.string.stop ? 0xFFE4ECFA : 0xFF102122);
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
