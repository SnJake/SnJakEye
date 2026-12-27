using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Imaging;

namespace SnJakEye.Video;

internal sealed class FrameDecoder
{
    internal const int Width = 1280, Height = 720, Stride = Width * 3;
    private readonly byte[] pixels = new byte[Stride * Height];

    public byte[] Decode(byte[] jpeg, int length, int degrees, bool mirror)
    {
        using var buffer = new MemoryStream(jpeg, 0, length, false);
        BitmapSource frame = new JpegBitmapDecoder(buffer, BitmapCreateOptions.IgnoreColorProfile,
            BitmapCacheOption.None).Frames[0];
        if (frame.PixelWidth is <= 0 or > 4096 || frame.PixelHeight is <= 0 or > 4096)
            throw new InvalidDataException();
        int w = frame.PixelWidth, h = frame.PixelHeight;
        if (degrees is 90 or 270) (w, h) = (h, w);
        double scale = Math.Min((double)Width / w, (double)Height / h);
        var transform = Matrix.Identity;
        transform.Rotate(degrees);
        transform.Scale(mirror ? -scale : scale, scale);
        if (!transform.IsIdentity) frame = new TransformedBitmap(frame, new MatrixTransform(transform));
        if (frame.Format != PixelFormats.Bgr24)
            frame = new FormatConvertedBitmap(frame, PixelFormats.Bgr24, null, 0);
        int x = (Width - frame.PixelWidth) / 2, y = (Height - frame.PixelHeight) / 2;
        if (frame.PixelWidth != Width || frame.PixelHeight != Height) Array.Clear(pixels);
        frame.CopyPixels(Int32Rect.Empty, pixels, Stride, y * Stride + x * 3);
        return pixels;
    }
}
