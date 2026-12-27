using System.Globalization;

namespace SnJakEye;

public static class Words
{
    static readonly bool Russian = CultureInfo.CurrentUICulture.TwoLetterISOLanguageName == "ru";
    internal static string T(string en, string ru) => Russian ? ru : en;
    public static string Connection => T("Connection", "Подключение");
    public static string UsbHint => T("Open SnJakEye on the phone and select USB. Connect the cable and allow USB debugging.",
        "Откройте SnJakEye на телефоне и выберите USB. Подключите кабель и разрешите отладку по USB.");
    public static string PhoneAddress => T("Phone IP address", "IP-адрес телефона");
    public static string WifiHint => T("Choose Wi-Fi on the phone. Both devices must be on the same network.",
        "Выберите Wi-Fi на телефоне. Оба устройства должны быть в одной сети.");
    public static string Output => T("Virtual webcam", "Виртуальная камера");
    public static string OutputHint => T("Choose SnJakEye Camera in your video app. Keep this window open.",
        "Выберите SnJakEye Camera в видеочате. Оставьте это окно открытым.");
    public static string Flip => T("Switch camera", "Сменить камеру");
    public static string Ready => T("Ready to connect", "Готово к подключению");
    public static string Preview => T("Camera preview", "Предпросмотр");
    public static string Connect => T("Connect", "Подключиться");
    public static string Waiting => T("Connecting…", "Подключение…");
    public static string Verify => T("Check this code on your phone", "Сверьте код на телефоне");
    public static string Offline => T("Disconnected", "Нет соединения");
    public static string Live => T("Live", "В эфире");
    public static string Timeout => T("No response. Check the phone and try again.", "Телефон не отвечает. Проверьте подключение и повторите попытку.");
    public static string InvalidIp => T("Enter the IPv4 address shown on your phone.", "Введите IPv4-адрес с экрана телефона.");
    public static string AdbMissing => T("ADB not found. Install Android Platform-Tools or put platform-tools next to SnJakEye.exe.",
        "ADB не найден. Установите Android Platform-Tools или положите папку platform-tools рядом с SnJakEye.exe.");
    public static string UsbError => T("Connect one phone over USB and approve debugging on its screen.",
        "Подключите один телефон по USB и подтвердите отладку на его экране.");
}
