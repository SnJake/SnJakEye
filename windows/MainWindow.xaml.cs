using System.ComponentModel;
using System.Net;
using System.Net.Sockets;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using Microsoft.Win32;
using SnJakEye.Transport;
using SnJakEye.Video;

namespace SnJakEye;

public partial class MainWindow : Window
{
    private const string Settings = @"Software\SnJakEye";
    private readonly WriteableBitmap preview = new(FrameDecoder.Width, FrameDecoder.Height, 96, 96, PixelFormats.Bgr24, null);
    private VirtualCamera? camera;
    private PhoneConnection? connection;
    private CancellationTokenSource? active;
    private volatile bool mirror;
    private bool closing;

    public MainWindow() => InitializeComponent();

    private void OnLoaded(object sender, RoutedEventArgs e)
    {
        Mirror.Content = T("Mirror", "Зеркально");
        Mirror.ToolTip = T(
            "Flip the preview and webcam output for both cameras. Enable for mirrored Telegram video messages.",
            "Отразить предпросмотр и выход веб-камеры для обеих камер. Включите, если Telegram зеркалит кружки.");
        using var settings = Registry.CurrentUser.CreateSubKey(Settings);
        mirror = settings.GetValue("Mirror") is 1;
        Mirror.IsChecked = mirror;
        Address.Text = settings.GetValue("Address") as string ?? "";
        Wifi.IsChecked = settings.GetValue("Wifi") is 1;
        try
        {
            camera = new VirtualCamera();
            SetInstalled(settings.GetValue("Enabled", 1) is 1);
        }
        catch (Exception ex)
        {
            Install.IsEnabled = false;
            ShowProblem(ex.Message);
        }
    }

    private void ToggleInstall(object sender, RoutedEventArgs e) => SetInstalled(!CameraRegistration.Installed);

    private void SetInstalled(bool enabled)
    {
        try
        {
            CameraRegistration.SetInstalled(enabled);
            using var settings = Registry.CurrentUser.CreateSubKey(Settings);
            settings.SetValue("Enabled", enabled ? 1 : 0);
        }
        catch (Exception error) { ShowProblem(error.Message); }
        bool installed = CameraRegistration.Installed;
        Install.Content = installed ? T("Remove", "Удалить") : T("Install", "Установить");
        OutputText.Text = installed ? OutputHint : T("Install the camera to use it in other apps.",
            "Установите камеру, чтобы использовать её в других приложениях.");
    }

    private void ModeChanged(object sender, RoutedEventArgs e)
    {
        bool wifi = Wifi.IsChecked == true;
        Hint.Text = wifi ? WifiHint : UsbHint;
        AddressPanel.Visibility = wifi ? Visibility.Visible : Visibility.Collapsed;
        Message.Text = Ready;
    }

    private async void ConnectClick(object sender, RoutedEventArgs e)
    {
        if (active != null)
        {
            active.Cancel();
            return;
        }

        IPAddress? phone = null;
        if (Wifi.IsChecked == true && (!IPAddress.TryParse(Address.Text.Trim(), out phone)
                || phone.AddressFamily != AddressFamily.InterNetwork || Address.Text.Count(c => c == '.') != 3))
        {
            ShowProblem(InvalidIp);
            Address.Focus();
            return;
        }
        using var settings = Registry.CurrentUser.CreateSubKey(Settings);
        settings.SetValue("Wifi", phone == null ? 0 : 1);
        if (phone != null) settings.SetValue("Address", phone.ToString());

        using var cancel = new CancellationTokenSource();
        active = cancel;
        connection = new PhoneConnection();
        Options.IsEnabled = false;
        ConnectButton.Content = T("Cancel", "Отмена");
        Message.Text = State.Text = Waiting;
        var worker = new VideoSession(camera, preview, this);
        string info = Ready;
        try
        {
            await Task.Run(() => connection.RunAsync(phone, worker.Confirm, worker.Render, cancel.Token));
        }
        catch (Exception) when (cancel.IsCancellationRequested) { }
        catch (OperationCanceledException) { info = Words.Timeout; }
        catch (Exception ex) when (ex is SocketException or EndOfStreamException || ex.InnerException is SocketException)
        {
            info = T("Connection lost. Open SnJakEye on the phone and check the connection mode.",
                "Связь потеряна. Откройте SnJakEye на телефоне и проверьте режим подключения.");
        }
        catch (Exception ex) { info = ex.Message; }
        finally
        {
            camera?.Clear();
            active = null;
            connection = null;
            State.Text = Offline;
            StateDot.Fill = (Brush)FindResource("Dim");
            Preview.Source = null;
            Placeholder.Visibility = Visibility.Visible;
            FlipButton.IsEnabled = false;
            Options.IsEnabled = true;
            ConnectButton.Content = Connect;
            Message.Text = info;
            Stats.Text = Code.Text = "";
            if (closing) Close();
        }
    }

    private void ShowProblem(string message)
    {
        Message.Text = message;
        Code.Text = "";
    }

    private void Flip(object sender, RoutedEventArgs e) => connection?.SwitchCamera();
    private void MirrorChanged(object sender, RoutedEventArgs e)
    {
        bool value = Mirror.IsChecked == true;
        if (value == mirror) return;
        mirror = value;
        using var settings = Registry.CurrentUser.CreateSubKey(Settings);
        settings.SetValue("Mirror", mirror ? 1 : 0);
    }

    private void Minimize(object sender, RoutedEventArgs e) => WindowState = WindowState.Minimized;
    private void Maximize(object sender, RoutedEventArgs e) =>
        WindowState = WindowState == WindowState.Normal ? WindowState.Maximized : WindowState.Normal;
    private void Exit(object sender, RoutedEventArgs e) => Close();

    private void OnClosing(object? sender, CancelEventArgs e)
    {
        if (active != null)
        {
            closing = e.Cancel = true;
            active.Cancel();
            return;
        }
        camera?.Dispose();
    }
}

