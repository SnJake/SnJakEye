package io.github.snjake.snjakeye;

import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.util.Size;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.core.resolutionselector.AspectRatioStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.lifecycle.LifecycleOwner;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class CameraFeed {
    private final ExecutorService analyzer = Executors.newSingleThreadExecutor();
    private final ProcessCameraProvider provider;
    private final ByteArrayOutputStream jpeg = new ByteArrayOutputStream(192 * 1024);
    private byte[] nv21 = new byte[0];

    CameraFeed(ProcessCameraProvider provider) {
        this.provider = provider;
    }

    boolean has(boolean front) {
        try { return provider.hasCamera(selector(front)); }
        catch (Exception e) { return false; }
    }

    private CameraSelector selector(boolean front) {
        return front ? CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA;
    }

    void bind(LifecycleOwner owner, PreviewView view, boolean front, CameraServer server) {
        stop();
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(view.getSurfaceProvider());
        ResolutionSelector resolution = new ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(new ResolutionStrategy(new Size(1280, 720),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
                .build();
        ImageAnalysis analysis = new ImageAnalysis.Builder()
                .setResolutionSelector(resolution)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_NV21)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();
        analysis.setAnalyzer(analyzer, image -> {
            try {
                if (server.needsFrames()) server.publish(encode(image, front));
            } finally {
                image.close();
            }
        });
        provider.bindToLifecycle(owner, selector(front), preview, analysis);
    }

    private Frame encode(ImageProxy image, boolean front) {
        int w = image.getWidth(), h = image.getHeight();
        int size = w * h * 3 / 2;
        if (nv21.length != size) nv21 = new byte[size];
        ImageProxy.PlaneProxy[] planes = image.getPlanes();
        copyRows(planes[0], 0, w, h);
        // CameraX exposes interleaved VU in the third plane for OUTPUT_IMAGE_FORMAT_NV21.
        copyRows(planes[2], w * h, w, h / 2);
        jpeg.reset();
        new YuvImage(nv21, ImageFormat.NV21, w, h, null)
                .compressToJpeg(new Rect(0, 0, w, h), 82, jpeg);
        return new Frame(jpeg.toByteArray(), image.getImageInfo().getRotationDegrees(), front);
    }

    private void copyRows(ImageProxy.PlaneProxy plane, int offset, int width, int height) {
        ByteBuffer data = plane.getBuffer().duplicate();
        int stride = plane.getRowStride();
        if (stride == width && data.remaining() >= width * height) {
            data.get(nv21, offset, width * height);
            return;
        }
        int start = data.position();
        for (int row = 0; row < height; row++) {
            data.position(start + row * stride);
            data.get(nv21, offset + row * width, Math.min(data.remaining(), width));
        }
    }

    void stop() { provider.unbindAll(); }
    void release() {
        stop();
        analyzer.shutdown();
    }
}
