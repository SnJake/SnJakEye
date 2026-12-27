using System.Diagnostics;

namespace SnJakEye.Transport;

internal sealed class UsbTunnel(int port) : IAsyncDisposable
{
    public int Port => port;

    public static async Task<UsbTunnel> OpenAsync()
    {
        string result = await AdbAsync("forward", "tcp:0", $"tcp:{PhoneConnection.Port}");
        if (!int.TryParse(result, out int port) || port is < 1 or > 65535)
            throw new IOException(UsbError);
        return new UsbTunnel(port);
    }

    private static string FindAdb()
    {
        string[] roots = [
            AppContext.BaseDirectory,
            Environment.GetEnvironmentVariable("ANDROID_HOME") ?? "",
            Environment.GetEnvironmentVariable("ANDROID_SDK_ROOT") ?? "",
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Android", "Sdk")
        ];
        var folders = roots.Where(s => s.Length > 0).Select(s => Path.Combine(s, "platform-tools"))
            .Concat((Environment.GetEnvironmentVariable("PATH") ?? "").Split(';'));
        return folders.Where(Path.IsPathFullyQualified).Select(s => Path.Combine(s, "adb.exe"))
            .FirstOrDefault(File.Exists) ?? throw new FileNotFoundException(AdbMissing);
    }

    private static async Task<string> AdbAsync(params string[] args)
    {
        var info = new ProcessStartInfo(FindAdb()) {
            RedirectStandardOutput = true, RedirectStandardError = true, CreateNoWindow = true,
            UseShellExecute = false
        };
        info.ArgumentList.Add("-d"); // Do not silently use wireless debugging or an emulator.
        foreach (string arg in args) info.ArgumentList.Add(arg);
        using var adb = Process.Start(info) ?? throw new IOException(UsbError);
        using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(8));
        var output = adb.StandardOutput.ReadToEndAsync(timeout.Token);
        var errors = adb.StandardError.ReadToEndAsync(timeout.Token);
        try { await adb.WaitForExitAsync(timeout.Token); }
        catch (OperationCanceledException)
        {
            if (!adb.HasExited) adb.Kill();
            throw new IOException(UsbError);
        }
        await errors;
        if (adb.ExitCode != 0) throw new IOException(UsbError);
        return (await output).Trim();
    }

    public async ValueTask DisposeAsync()
    {
        try { await AdbAsync("forward", "--remove", $"tcp:{Port}"); }
        catch (Exception e) { Debug.WriteLine(e); } // The cable may already be unplugged.
    }
}
