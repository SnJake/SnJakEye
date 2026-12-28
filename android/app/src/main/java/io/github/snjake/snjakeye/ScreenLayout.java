package io.github.snjake.snjakeye;

import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

final class ScreenLayout {
    static void insets(View root, int margin) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, window) -> {
            var bars = window.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left + margin, bars.top + margin, bars.right + margin, bars.bottom + margin);
            return window;
        });
        root.requestApplyInsets();
    }

    static void arrange(LinearLayout root) {
        var resources = root.getResources();
        var config = resources.getConfiguration();
        boolean wide = config.orientation == Configuration.ORIENTATION_LANDSCAPE;
        root.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        int margin = Math.round(18 * resources.getDisplayMetrics().density);
        insets(root, margin);
        View display = root.getChildAt(0);
        display.getLayoutParams().height = wide ? ViewGroup.LayoutParams.MATCH_PARENT : 0;
        display.getLayoutParams().width = wide ? 0 : ViewGroup.LayoutParams.MATCH_PARENT;
        View panel = root.findViewById(R.id.controls);
        LinearLayout.LayoutParams controls = (LinearLayout.LayoutParams) panel.getLayoutParams();
        controls.width = wide ? Math.round(resources.getDisplayMetrics().widthPixels * 0.39f)
                : ViewGroup.LayoutParams.MATCH_PARENT;
        controls.setMarginStart(wide ? margin : 0);
        panel.setLayoutParams(controls);
        float widthDp = wide ? controls.width / resources.getDisplayMetrics().density : config.screenWidthDp - 36;
        LinearLayout links = root.findViewById(R.id.guideLinks);
        links.setOrientation(widthDp < 270 * config.fontScale ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
    }
}
