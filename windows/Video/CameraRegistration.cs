using Microsoft.Win32;

namespace SnJakEye.Video;

internal static class CameraRegistration
{
    private const string Id = "{6CD7C004-BCAF-414D-B5B1-00C3E7E1848B}";
    private const string Class = @"Software\Classes\CLSID\" + Id;
    private const string Device = @"Software\Classes\CLSID\{860BB310-5D01-11D0-BD3B-00A0C911CE86}\Instance\" + Id;
    private const string Name = "SnJakEye Camera";

    private static readonly (RegistryView View, string Folder)[] Targets =
        [(RegistryView.Registry64, "x64"), (RegistryView.Registry32, "Win32")];

    public static bool Installed => Targets.All(target =>
    {
        using var user = RegistryKey.OpenBaseKey(RegistryHive.CurrentUser, target.View);
        using var server = user.OpenSubKey(Class + @"\InprocServer32");
        using var device = user.OpenSubKey(Device);
        return device?.GetValue("CLSID") as string == Id && File.Exists(server?.GetValue(null) as string);
    });

    public static void SetInstalled(bool enabled)
    {
        foreach (var (view, folder) in Targets)
        {
            using var user = RegistryKey.OpenBaseKey(RegistryHive.CurrentUser, view);
            if (!enabled)
            {
                user.DeleteSubKeyTree(Device, false);
                user.DeleteSubKeyTree(Class, false);
                continue;
            }

            var path = Path.Combine(AppContext.BaseDirectory, "camera", folder, "SnJakEyeCamera.dll");
            if (!File.Exists(path)) throw new FileNotFoundException(path);
            using var filter = user.CreateSubKey(Class);
            filter.SetValue(null, Name);
            using var server = filter.CreateSubKey("InprocServer32");
            server.SetValue(null, path);
            server.SetValue("ThreadingModel", "Both");
            using var device = user.CreateSubKey(Device);
            device.SetValue("FriendlyName", Name);
            device.SetValue("CLSID", Id);
        }
    }
}
