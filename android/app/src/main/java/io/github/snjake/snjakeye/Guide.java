package io.github.snjake.snjakeye;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.view.WindowCompat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

final class Guide extends Dialog {
    private static final String PROJECT = "https://github.com/SnJake/SnJakEye";
    private static final String ZIP = PROJECT + "/releases/latest/download/SnJakEye-Windows-x64.zip";

    Guide(Activity activity, boolean desktop) {
        super(activity, R.style.AppTheme);
        setOwnerActivity(activity);
        setContentView(R.layout.guide);
        Window window = getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        ScreenLayout.insets(findViewById(R.id.guideRoot), 0);
        findViewById(R.id.closeGuide).setOnClickListener(v -> dismiss());

        TextView title = findViewById(R.id.guideTitle);
        title.setText(desktop ? R.string.desktop : R.string.privacy_title);
        getLayoutInflater().inflate(desktop ? R.layout.desktop : R.layout.privacy,
                (ViewGroup) findViewById(R.id.guideContent), true);
        if (desktop) setupDownload();
        else setupPrivacy();
        link(R.id.support, PROJECT + "/issues");
    }

    private void setupDownload() {
        findViewById(R.id.copyLink).setOnClickListener(v -> copy(ZIP, R.string.copied));
        findViewById(R.id.shareLink).setOnClickListener(v -> {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, getContext().getString(R.string.archive))
                    .putExtra(Intent.EXTRA_TEXT, ZIP);
            Intent share = Intent.createChooser(send, getContext().getString(R.string.share_pc));
            launch(share, ZIP);
        });
        link(R.id.downloadLink, ZIP);
    }

    private void setupPrivacy() {
        var language = getContext().getResources().getConfiguration().getLocales().get(0);
        String file = "ru".equals(language.getLanguage()) ? "ru.md" : "en.md";
        TextView text = findViewById(R.id.policy);
        try (var reader = new BufferedReader(new InputStreamReader(
                getContext().getAssets().open(file), StandardCharsets.UTF_8))) {
            text.setText(reader.lines().collect(Collectors.joining("\n")));
        } catch (IOException e) {
            text.setText(R.string.read_online);
        }
        link(R.id.policyLink, PROJECT + "/blob/main/docs/privacy/" + file);
    }

    private void link(int button, String url) {
        findViewById(button).setOnClickListener(v -> launch(new Intent(Intent.ACTION_VIEW, Uri.parse(url)), url));
    }

    private void launch(Intent intent, String url) {
        try {
            getContext().startActivity(intent);
        } catch (ActivityNotFoundException e) {
            copy(url, R.string.no_handler);
        }
    }

    private void copy(String url, int message) {
        getContext().getSystemService(ClipboardManager.class)
                .setPrimaryClip(ClipData.newPlainText("SnJakEye", url));
        if (Build.VERSION.SDK_INT < 33 || message == R.string.no_handler)
            Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
    }
}
