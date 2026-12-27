using System.Buffers.Binary;
using System.IO;
using System.Net;
using System.Net.Security;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using SnJakEye.Transport;
using SnJakEye.Video;
using static SnJakEye.Video.FrameDecoder;

static void Check(bool condition, string name)
{
    if (!condition) throw new InvalidOperationException(name);
}

static byte[] TestPattern()
{
    // Red left half, blue right half.
    byte[] colors = new byte[Stride * Height];
    for (int i = 0; i < colors.Length; i += 3)
        colors[i + (i % Stride < Stride / 2 ? 2 : 0)] = 255;
    var bitmap = BitmapSource.Create(Width, Height, 96, 96, PixelFormats.Bgr24, null, colors, Stride);
    var encoder = new JpegBitmapEncoder();
    encoder.Frames.Add(BitmapFrame.Create(bitmap));
    using var jpeg = new MemoryStream();
    encoder.Save(jpeg);
    return jpeg.ToArray();
}

static void CheckConversion(byte[] jpeg)
{
    var decoder = new FrameDecoder();
    var pixels = decoder.Decode(jpeg, jpeg.Length, 0, false);
    Check(pixels[2] > 240 && pixels[Stride - 3] > 240, "BGR channel order");
    pixels = decoder.Decode(jpeg, jpeg.Length, 0, true);
    Check(pixels[0] > 240 && pixels[Stride - 1] > 240, "mirror");
    pixels = decoder.Decode(jpeg, jpeg.Length, 90, false);
    Check(pixels[0] == 0 && pixels[2] == 0 && pixels[^1] == 0, "letterbox clears old pixels");
    Check(pixels[Stride / 2 + 2] > 240 && pixels[^(Stride / 2)] > 240, "clockwise rotation");
    pixels = decoder.Decode(jpeg, jpeg.Length, 270, true);
    Check(pixels[Stride / 2] > 240 && pixels[^(Stride / 2 - 2)] > 240, "portrait front camera");
    pixels = decoder.Decode(jpeg, jpeg.Length, 180, false);
    Check(pixels[0] > 240, "reverse landscape");
}

static async Task CheckSession(byte[] jpeg)
{
    using var key = RSA.Create(2048);
    var request = new CertificateRequest("CN=SnJakEye", key, HashAlgorithmName.SHA256, RSASignaturePadding.Pkcs1);
    using var issued = request.CreateSelfSigned(DateTimeOffset.Now.AddMinutes(-1), DateTimeOffset.Now.AddDays(1));
    // Windows Schannel needs a key container for its server credentials.
    using var cert = X509CertificateLoader.LoadPkcs12(issued.Export(X509ContentType.Pfx), null);
    using var listener = new TcpListener(IPAddress.Loopback, PhoneConnection.Port);
    listener.Start();
    using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(15));
    var receiver = new PhoneConnection();
    var paired = new TaskCompletionSource<string>();
    int frames = 0;
    var receiving = Task.Run(() => receiver.RunAsync(IPAddress.Loopback, code => paired.SetResult(code),
        (buffer, length, angle, front) =>
        {
            Check(angle == 90 && front && jpeg.AsSpan().SequenceEqual(buffer.AsSpan(0, length)), "frame payload");
            if (++frames == 1) receiver.SwitchCamera();
        }, timeout.Token));
    using var socket = await listener.AcceptTcpClientAsync(timeout.Token);
    using var stream = new SslStream(socket.GetStream());
    await stream.AuthenticateAsServerAsync(new SslServerAuthenticationOptions { ServerCertificate = cert }, timeout.Token);
    byte[] hello = new byte[36];
    await stream.ReadExactlyAsync(hello, timeout.Token);
    Check(hello.AsSpan(0, 4).SequenceEqual("SJE1"u8), "protocol version");
    string code = Convert.ToHexString(SHA256.HashData([.. cert.RawData, .. hello[4..]]), 0, 6);
    Check(await paired.Task.WaitAsync(timeout.Token) == code.Insert(6, "  "), "pairing code");
    stream.ReadTimeout = 4000;
    stream.WriteByte(1);
    byte[] header = [0, 0, 0, 0, 1, 1];
    BinaryPrimitives.WriteInt32BigEndian(header, jpeg.Length);
    for (int i = 0; i < 2; i++)
    {
        Check(stream.ReadByte() == 1, "frame request");
        stream.Write(header, 0, 3);
        stream.Write(header, 3, 3);
        stream.Write(jpeg);
    }
    Check(stream.ReadByte() == 2, "switch request");
    BinaryPrimitives.WriteInt32BigEndian(header, int.MaxValue);
    stream.Write(header);
    try
    {
        await receiving;
        throw new InvalidOperationException("Accepted an oversized frame");
    }
    catch (InvalidDataException) { Check(frames == 2, "frame count"); }
}

byte[] jpeg = TestPattern();
CheckConversion(jpeg);
Console.WriteLine("PASS  BGR, mirror, rotation and padding");
await CheckSession(jpeg);
Console.WriteLine("PASS  TLS, pairing, fragmented frames, remote switch and size limits");
