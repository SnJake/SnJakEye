using System.Buffers.Binary;
using System.Net;
using System.Net.Security;
using System.Net.Sockets;
using System.Security.Cryptography;

namespace SnJakEye.Transport;

internal sealed class PhoneConnection
{
    internal const int Port = 49731;
    private int switchRequested;

    public void SwitchCamera() => Interlocked.Exchange(ref switchRequested, 1);

    // Runs on a worker. Cancellation closes the socket even during a blocking TLS read.
    public async Task RunAsync(IPAddress? phone, Action<string> confirm, Action<byte[], int, int, bool> onFrame,
        CancellationToken token)
    {
        await using var usb = phone == null ? await UsbTunnel.OpenAsync() : null;
        using var tcp = new TcpClient { NoDelay = true, ReceiveTimeout = 8000, SendTimeout = 8000 };
        using var cancel = token.Register(tcp.Dispose);
        using var timeout = CancellationTokenSource.CreateLinkedTokenSource(token);
        timeout.CancelAfter(TimeSpan.FromSeconds(8));
        await tcp.ConnectAsync(phone ?? IPAddress.Loopback, usb?.Port ?? Port, timeout.Token);

        // The user authenticates the self-signed phone certificate by comparing the
        // session code on both displays before Android releases any camera frames.
        using var stream = new SslStream(tcp.GetStream(), false, (_, cert, _, _) => cert != null);
        try
        {
            await stream.AuthenticateAsClientAsync(new SslClientAuthenticationOptions {
                TargetHost = "SnJakEye"
            }, timeout.Token);
        }
        catch (IOException ex)
        {
            throw new IOException(T("Cannot reach SnJakEye. Open the app and check the connection mode.",
                "Нет связи со SnJakEye. Откройте приложение на телефоне и проверьте режим подключения."), ex);
        }
        byte[] nonce = RandomNumberGenerator.GetBytes(32);
        byte[] cert = stream.RemoteCertificate!.GetRawCertData();
        string code = Convert.ToHexString(SHA256.HashData([.. cert, .. nonce]), 0, 6);
        stream.Write("SJE1"u8);
        stream.Write(nonce);
        confirm(code.Insert(6, "  "));
        stream.ReadTimeout = 40000;
        if (stream.ReadByte() != 1)
            throw new IOException(T("Camera access declined or timed out.", "Доступ отклонён или время ожидания истекло."));
        stream.ReadTimeout = 8000;
        Receive(stream, onFrame, token);
    }

    private void Receive(Stream stream, Action<byte[], int, int, bool> onFrame, CancellationToken token)
    {
        byte[] header = new byte[6];
        byte[] jpeg = new byte[256 * 1024];
        stream.WriteByte(1);
        while (!token.IsCancellationRequested)
        {
            stream.ReadExactly(header);
            int length = BinaryPrimitives.ReadInt32BigEndian(header);
            if (length is <= 0 or > 4194304 || header[4] > 3 || header[5] > 1)
                throw new InvalidDataException();
            if (jpeg.Length < length) jpeg = new byte[length];
            stream.ReadExactly(jpeg, 0, length);
            // Keep at most one new frame in flight while decoding this one.
            stream.WriteByte(Interlocked.Exchange(ref switchRequested, 0) == 1 ? (byte)2 : (byte)1);
            onFrame(jpeg, length, header[4] * 90, header[5] != 0);
        }
    }
}
