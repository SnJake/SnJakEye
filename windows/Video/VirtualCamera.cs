using System.Runtime.InteropServices;
using static SnJakEye.Video.FrameDecoder;

namespace SnJakEye.Video;

internal sealed class VirtualCamera : IDisposable
{
    private const string Library = @"camera\x64\SnJakEyeCamera.dll";
    private readonly byte[] blank = new byte[Stride * Height];
    private IntPtr handle;

    public VirtualCamera()
    {
        handle = scCreateCamera(Width, Height, 30);
        if (handle == IntPtr.Zero)
            throw new IOException(T("Camera is busy. Close other SnJakEye windows.",
                "Камера занята. Закройте другие окна SnJakEye."));
        Clear();
    }

    public void Send(byte[] pixels)
    {
        if (pixels.Length != blank.Length) throw new ArgumentException(nameof(pixels));
        scSendFrame(handle, pixels);
    }

    public void Clear() => Send(blank);

    public void Dispose()
    {
        if (handle == IntPtr.Zero) return;
        Clear();
        scDeleteCamera(handle);
        handle = IntPtr.Zero;
    }

    [DllImport(Library, CallingConvention = CallingConvention.Cdecl)]
    private static extern IntPtr scCreateCamera(int width, int height, float fps);

    [DllImport(Library, CallingConvention = CallingConvention.Cdecl)]
    private static extern void scSendFrame(IntPtr camera, byte[] image);

    [DllImport(Library, CallingConvention = CallingConvention.Cdecl)]
    private static extern void scDeleteCamera(IntPtr camera);
}
