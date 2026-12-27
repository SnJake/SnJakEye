using System.Diagnostics;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using SnJakEye.Video;
using static SnJakEye.Video.FrameDecoder;

namespace SnJakEye;

public partial class MainWindow
{
    private sealed class VideoSession(VirtualCamera? camera, WriteableBitmap bitmap, MainWindow ui)
    {
        private readonly FrameDecoder decoder = new();
        private readonly Stopwatch timer = new();
        private int count, fps;

        public void Confirm(string code) => ui.Dispatcher.Invoke(() =>
        {
            ui.Message.Text = Verify;
            ui.Code.Text = code;
        });

        public void Render(byte[] jpeg, int length, int rotation, bool front)
        {
            byte[] pixels = decoder.Decode(jpeg, length, rotation, ui.mirror);
            camera?.Send(pixels);
            if (!timer.IsRunning) timer.Start();
            count++;
            if (timer.ElapsedMilliseconds >= 1000)
            {
                fps = (int)Math.Round(count / timer.Elapsed.TotalSeconds);
                timer.Restart();
                count = 0;
            }
            ui.Dispatcher.Invoke(() =>
            {
                if (ui.Preview.Source == null)
                {
                    ui.Placeholder.Visibility = Visibility.Collapsed;
                    ui.Preview.Source = bitmap;
                    ui.FlipButton.IsEnabled = true;
                    ui.State.Text = Live;
                    ui.StateDot.Fill = (Brush)ui.FindResource("Mint");
                    ui.ConnectButton.Content = T("Disconnect", "Отключиться");
                }
                bitmap.WritePixels(new Int32Rect(0, 0, FrameDecoder.Width, FrameDecoder.Height), pixels, Stride, 0);
                string lens = front ? T("Front", "Фронт.") : T("Rear", "Основная");
                ui.Stats.Text = fps == 0 ? lens : $"{lens}   ·   {fps} FPS";
            });
        }
    }
}
