using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Threading;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Effects;
using System.Windows.Media.Imaging;
using System.Windows.Shapes;
using Microsoft.Win32;

namespace VetroWaveSetup
{
    public class Program
    {
        private const string AppVersion = "2.0.2";
        private const string PackageFileName = "VetroWave-Desktop-v2.0.2-win-x64-portable.zip";
        private const string DownloadUrl =
            "https://github.com/priyanshuujoshi/VetroWave-Desktop/releases/download/v2.0.2/VetroWave-Desktop-v2.0.2-win-x64-portable.zip";
        private const string UninstallRegPath = @"Software\Microsoft\Windows\CurrentVersion\Uninstall\VetroWave";

        [STAThread]
        public static int Main(string[] args)
        {
            ServicePointManager.SecurityProtocol =
                SecurityProtocolType.Tls12 | (SecurityProtocolType)3072; // TLS 1.2+

            bool uninstallMode = false;
            bool verifyOnly = false;
            string capturePath = null;
            for (int i = 0; i < args.Length; i++)
            {
                string arg = args[i];
                if (string.Equals(arg, "--uninstall", StringComparison.OrdinalIgnoreCase) ||
                    string.Equals(arg, "/uninstall", StringComparison.OrdinalIgnoreCase))
                {
                    uninstallMode = true;
                }
                else if (string.Equals(arg, "--verify-ui", StringComparison.OrdinalIgnoreCase))
                {
                    verifyOnly = true;
                }
                else if (string.Equals(arg, "--screenshot", StringComparison.OrdinalIgnoreCase) && i + 1 < args.Length)
                {
                    capturePath = args[++i];
                    verifyOnly = true;
                }
            }

            var app = new Application();
            var win = new SetupWindow(uninstallMode, verifyOnly, capturePath);
            app.Run(win);
            return win.ExitCodeResult;
        }

        private sealed class SetupWindow : Window
        {
            private int _exitCodeResult;
            public int ExitCodeResult { get { return _exitCodeResult; } }

            private readonly bool _uninstallMode;
            private readonly bool _verifyOnly;
            private readonly string _capturePath;

            private TextBox _pathBox;
            private CheckBox _desktopCheck;
            private CheckBox _startMenuCheck;
            private CheckBox _launchCheck;
            private TextBlock _statusTitle;
            private TextBlock _statusDetail;
            private TextBlock _percentLabel;
            private Border _progressFill;
            private Grid _progressHost;
            private StackPanel _optionsPanel;
            private Button _primaryBtn;
            private Button _secondaryBtn;
            private Button _browseBtn;

            private CancellationTokenSource _cts;
            private bool _busy;
            private bool _finished;
            private string _installedExePath;

            public SetupWindow(bool uninstallMode, bool verifyOnly, string capturePath)
            {
                _uninstallMode = uninstallMode;
                _verifyOnly = verifyOnly;
                _capturePath = capturePath;

                Title = uninstallMode ? "Uninstall VetroWave Desktop" : "VetroWave Desktop Setup";
                Width = 548;
                Height = 440;
                WindowStartupLocation = WindowStartupLocation.CenterScreen;
                WindowStyle = WindowStyle.None;
                AllowsTransparency = true;
                Background = Brushes.Transparent;
                ResizeMode = ResizeMode.CanMinimize;

                Icon = LoadEmbeddedIcon();
                Content = BuildUi();

                if (_verifyOnly)
                {
                    Loaded += (_, __) =>
                    {
                        var timer = new System.Windows.Threading.DispatcherTimer
                        {
                            Interval = TimeSpan.FromMilliseconds(350)
                        };
                        timer.Tick += (s, e) =>
                        {
                            timer.Stop();
                            if (!string.IsNullOrEmpty(_capturePath))
                            {
                                try
                                {
                                    var target = Content as FrameworkElement;
                                    if (target != null)
                                    {
                                        int w = (int)Math.Ceiling(target.ActualWidth);
                                        int h = (int)Math.Ceiling(target.ActualHeight);
                                        if (w > 0 && h > 0)
                                        {
                                            var rtb = new RenderTargetBitmap(w, h, 96, 96, PixelFormats.Pbgra32);
                                            rtb.Render(target);
                                            var enc = new PngBitmapEncoder();
                                            enc.Frames.Add(BitmapFrame.Create(rtb));
                                            using (var fs = File.Create(_capturePath)) enc.Save(fs);
                                        }
                                    }
                                }
                                catch { }
                            }
                            Close();
                        };
                        timer.Start();
                    };
                }
            }

            private static BitmapFrame LoadEmbeddedIcon()
            {
                try
                {
                    using (Stream s = Assembly.GetExecutingAssembly().GetManifestResourceStream("vetrowave.ico"))
                    {
                        if (s != null) return BitmapFrame.Create(s);
                    }
                }
                catch { }
                return null;
            }

            private static ImageSource LoadEmbeddedLogo()
            {
                try
                {
                    using (Stream s = Assembly.GetExecutingAssembly().GetManifestResourceStream("logo_og.png"))
                    {
                        if (s != null)
                        {
                            var bmp = new BitmapImage();
                            bmp.BeginInit();
                            bmp.CacheOption = BitmapCacheOption.OnLoad;
                            bmp.StreamSource = s;
                            bmp.EndInit();
                            bmp.Freeze();
                            return bmp;
                        }
                    }
                }
                catch { }
                return null;
            }

            private UIElement BuildUi()
            {
                var font = new FontFamily("Segoe UI Variable, Segoe UI");

                var outer = new Border
                {
                    Margin = new Thickness(14),
                    CornerRadius = new CornerRadius(20),
                    BorderThickness = new Thickness(1),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(54, 255, 255, 255)),
                    Background = new LinearGradientBrush(
                        Color.FromRgb(11, 13, 20),
                        Color.FromRgb(16, 14, 26),
                        new Point(0, 0),
                        new Point(1, 1)),
                    Effect = new DropShadowEffect
                    {
                        Color = Colors.Black,
                        BlurRadius = 22,
                        ShadowDepth = 6,
                        Opacity = 0.65
                    }
                };

                var backdropGrid = new Grid { ClipToBounds = true };
                backdropGrid.SizeChanged += (_, __) =>
                {
                    backdropGrid.Clip = new RectangleGeometry(
                        new Rect(0, 0, backdropGrid.ActualWidth, backdropGrid.ActualHeight),
                        19,
                        19);
                };
                outer.Child = backdropGrid;

                // Subtle VetroWave obsidian aura glows matching mobile & desktop apps
                var glowCanvas = new Canvas { IsHitTestVisible = false };
                var indigoGlow = new Ellipse
                {
                    Width = 340,
                    Height = 340,
                    Fill = new RadialGradientBrush(
                        Color.FromArgb(62, 107, 138, 255),
                        Color.FromArgb(0, 107, 138, 255))
                };
                Canvas.SetLeft(indigoGlow, -90);
                Canvas.SetTop(indigoGlow, -110);
                glowCanvas.Children.Add(indigoGlow);

                var roseGlow = new Ellipse
                {
                    Width = 300,
                    Height = 300,
                    Fill = new RadialGradientBrush(
                        Color.FromArgb(46, 250, 45, 72),
                        Color.FromArgb(0, 250, 45, 72))
                };
                Canvas.SetRight(roseGlow, -70);
                Canvas.SetBottom(roseGlow, -100);
                glowCanvas.Children.Add(roseGlow);
                backdropGrid.Children.Add(glowCanvas);

                var root = new DockPanel { Margin = new Thickness(24, 20, 24, 22) };
                backdropGrid.Children.Add(root);

                // Top draggable header bar
                var header = new Grid { Margin = new Thickness(0, 0, 0, 18), Background = Brushes.Transparent };
                header.MouseLeftButtonDown += (_, e) =>
                {
                    if (e.ButtonState == MouseButtonState.Pressed) DragMove();
                };

                header.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
                header.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                header.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

                var logoCard = new Border
                {
                    Width = 44,
                    Height = 44,
                    CornerRadius = new CornerRadius(12),
                    Background = new SolidColorBrush(Color.FromArgb(30, 255, 255, 255)),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(44, 255, 255, 255)),
                    BorderThickness = new Thickness(1),
                    Margin = new Thickness(0, 0, 14, 0)
                };
                var logoImg = LoadEmbeddedLogo();
                if (logoImg != null)
                {
                    logoCard.Background = new ImageBrush(logoImg)
                    {
                        Stretch = Stretch.UniformToFill
                    };
                }
                else
                {
                    logoCard.Child = new TextBlock
                    {
                        Text = "V",
                        FontFamily = font,
                        FontSize = 22,
                        FontWeight = FontWeights.Bold,
                        Foreground = Brushes.White,
                        HorizontalAlignment = HorizontalAlignment.Center,
                        VerticalAlignment = VerticalAlignment.Center
                    };
                }
                Grid.SetColumn(logoCard, 0);
                header.Children.Add(logoCard);

                var titleStack = new StackPanel { VerticalAlignment = VerticalAlignment.Center };
                var titleRow = new StackPanel { Orientation = Orientation.Horizontal };
                titleRow.Children.Add(new TextBlock
                {
                    Text = _uninstallMode ? "Uninstall VetroWave" : "VetroWave Desktop",
                    FontFamily = font,
                    FontSize = 19,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = Brushes.White
                });
                titleRow.Children.Add(new Border
                {
                    Margin = new Thickness(10, 2, 0, 0),
                    Padding = new Thickness(8, 2, 8, 2),
                    CornerRadius = new CornerRadius(99),
                    Background = new SolidColorBrush(Color.FromArgb(42, 107, 138, 255)),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(72, 107, 138, 255)),
                    BorderThickness = new Thickness(1),
                    VerticalAlignment = VerticalAlignment.Center,
                    Child = new TextBlock
                    {
                        Text = "v" + AppVersion,
                        FontFamily = font,
                        FontSize = 11,
                        FontWeight = FontWeights.SemiBold,
                        Foreground = new SolidColorBrush(Color.FromRgb(186, 204, 255))
                    }
                });
                titleStack.Children.Add(titleRow);
                titleStack.Children.Add(new TextBlock
                {
                    Text = _uninstallMode
                        ? "Remove VetroWave Desktop and shortcuts from your PC"
                        : "Light Web Setup • Liquid Glass YouTube Music Player",
                    FontFamily = font,
                    FontSize = 12,
                    Foreground = new SolidColorBrush(Color.FromArgb(165, 255, 255, 255)),
                    Margin = new Thickness(0, 3, 0, 0)
                });
                Grid.SetColumn(titleStack, 1);
                header.Children.Add(titleStack);

                var closeBtn = CreateHeaderButton("✕", () =>
                {
                    if (_busy)
                    {
                        if (_cts != null) _cts.Cancel();
                    }
                    else
                    {
                        Close();
                    }
                });
                Grid.SetColumn(closeBtn, 2);
                header.Children.Add(closeBtn);

                DockPanel.SetDock(header, Dock.Top);
                root.Children.Add(header);

                // Footer action buttons
                var footer = new Grid { Margin = new Thickness(0, 18, 0, 0) };
                footer.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                footer.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
                footer.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

                var footNote = new TextBlock
                {
                    Text = "GPL-3.0 • Windows 10/11 (x64)",
                    FontFamily = font,
                    FontSize = 11,
                    Foreground = new SolidColorBrush(Color.FromArgb(115, 255, 255, 255)),
                    VerticalAlignment = VerticalAlignment.Center
                };
                Grid.SetColumn(footNote, 0);
                footer.Children.Add(footNote);

                _secondaryBtn = CreatePillButton(
                    "Cancel",
                    primary: false,
                    onClick: () =>
                    {
                        if (_busy) { if (_cts != null) _cts.Cancel(); }
                        else Close();
                    });
                _secondaryBtn.Margin = new Thickness(0, 0, 10, 0);
                Grid.SetColumn(_secondaryBtn, 1);
                footer.Children.Add(_secondaryBtn);

                _primaryBtn = CreatePillButton(
                    _uninstallMode ? "Uninstall" : "Install",
                    primary: true,
                    onClick: OnPrimaryClick);
                Grid.SetColumn(_primaryBtn, 2);
                footer.Children.Add(_primaryBtn);

                DockPanel.SetDock(footer, Dock.Bottom);
                root.Children.Add(footer);

                // Center card body
                var glassCard = new Border
                {
                    CornerRadius = new CornerRadius(14),
                    Padding = new Thickness(16),
                    Background = new SolidColorBrush(Color.FromArgb(18, 255, 255, 255)),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(30, 255, 255, 255)),
                    BorderThickness = new Thickness(1)
                };
                var cardStack = new StackPanel();
                glassCard.Child = cardStack;
                root.Children.Add(glassCard);

                _optionsPanel = new StackPanel();
                if (!_uninstallMode)
                {
                    _optionsPanel.Children.Add(new TextBlock
                    {
                        Text = "Install Location",
                        FontFamily = font,
                        FontSize = 12,
                        FontWeight = FontWeights.SemiBold,
                        Foreground = new SolidColorBrush(Color.FromArgb(205, 255, 255, 255)),
                        Margin = new Thickness(0, 0, 0, 6)
                    });

                    var pathRow = new Grid { Margin = new Thickness(0, 0, 0, 12) };
                    pathRow.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                    pathRow.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

                    string defaultDir = System.IO.Path.Combine(
                        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                        "VetroWave");

                    _pathBox = new TextBox
                    {
                        Text = defaultDir,
                        FontFamily = font,
                        FontSize = 12.5,
                        Foreground = Brushes.White,
                        CaretBrush = Brushes.White,
                        Background = new SolidColorBrush(Color.FromArgb(36, 0, 0, 0)),
                        BorderBrush = new SolidColorBrush(Color.FromArgb(38, 255, 255, 255)),
                        BorderThickness = new Thickness(1),
                        Padding = new Thickness(10, 7, 10, 7),
                        VerticalContentAlignment = VerticalAlignment.Center
                    };
                    Grid.SetColumn(_pathBox, 0);
                    pathRow.Children.Add(_pathBox);

                    _browseBtn = CreatePillButton("Browse", primary: false, onClick: BrowseFolder);
                    _browseBtn.Margin = new Thickness(8, 0, 0, 0);
                    _browseBtn.Padding = new Thickness(12, 6, 12, 6);
                    Grid.SetColumn(_browseBtn, 1);
                    pathRow.Children.Add(_browseBtn);
                    _optionsPanel.Children.Add(pathRow);

                    _desktopCheck = CreateCheck("Create Desktop shortcut", true, font);
                    _startMenuCheck = CreateCheck("Pin to Start Menu programs", true, font);
                    _launchCheck = CreateCheck("Launch VetroWave automatically when ready", true, font);
                    _optionsPanel.Children.Add(_desktopCheck);
                    _optionsPanel.Children.Add(_startMenuCheck);
                    _optionsPanel.Children.Add(_launchCheck);
                }
                else
                {
                    _optionsPanel.Children.Add(new TextBlock
                    {
                        Text = "VetroWave Desktop will be removed cleanly along with its shortcuts and Windows uninstaller entry. Your personal library preferences in AppData are preserved unless you delete them manually.",
                        TextWrapping = TextWrapping.Wrap,
                        FontFamily = font,
                        FontSize = 12.5,
                        LineHeight = 19,
                        Foreground = new SolidColorBrush(Color.FromArgb(200, 255, 255, 255)),
                        Margin = new Thickness(0, 4, 0, 14)
                    });
                }
                cardStack.Children.Add(_optionsPanel);

                // Status & smooth glass progress strip
                var progressBox = new StackPanel { Margin = new Thickness(0, 10, 0, 0) };
                var statusHeader = new Grid { Margin = new Thickness(0, 0, 0, 6) };
                statusHeader.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                statusHeader.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

                _statusTitle = new TextBlock
                {
                    Text = _uninstallMode ? "Ready to uninstall" : "Ready to install (~140 KB web setup)",
                    FontFamily = font,
                    FontSize = 12.5,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = Brushes.White
                };
                Grid.SetColumn(_statusTitle, 0);
                statusHeader.Children.Add(_statusTitle);

                _percentLabel = new TextBlock
                {
                    Text = "",
                    FontFamily = font,
                    FontSize = 12,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = new SolidColorBrush(Color.FromRgb(186, 204, 255))
                };
                Grid.SetColumn(_percentLabel, 1);
                statusHeader.Children.Add(_percentLabel);
                progressBox.Children.Add(statusHeader);

                _progressHost = new Grid
                {
                    Height = 6,
                    ClipToBounds = true
                };
                var track = new Border
                {
                    CornerRadius = new CornerRadius(3),
                    Background = new SolidColorBrush(Color.FromArgb(40, 255, 255, 255))
                };
                _progressFill = new Border
                {
                    CornerRadius = new CornerRadius(3),
                    HorizontalAlignment = HorizontalAlignment.Left,
                    Width = 0,
                    Background = new LinearGradientBrush(
                        Color.FromRgb(107, 138, 255),
                        Color.FromRgb(255, 255, 255),
                        new Point(0, 0.5),
                        new Point(1, 0.5))
                };
                _progressHost.Children.Add(track);
                _progressHost.Children.Add(_progressFill);
                progressBox.Children.Add(_progressHost);

                _statusDetail = new TextBlock
                {
                    Text = _uninstallMode
                        ? "Closes running instances before removing program files."
                        : "Downloads compressed runtime or uses a local archive beside Setup.",
                    FontFamily = font,
                    FontSize = 11.5,
                    Foreground = new SolidColorBrush(Color.FromArgb(148, 255, 255, 255)),
                    Margin = new Thickness(0, 6, 0, 0),
                    TextTrimming = TextTrimming.CharacterEllipsis
                };
                progressBox.Children.Add(_statusDetail);
                cardStack.Children.Add(progressBox);

                return outer;
            }

            private static Button CreateHeaderButton(string glyph, Action onClick)
            {
                var btn = new Button
                {
                    Content = glyph,
                    Width = 30,
                    Height = 30,
                    Foreground = Brushes.White,
                    Background = new SolidColorBrush(Color.FromArgb(24, 255, 255, 255)),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(34, 255, 255, 255)),
                    BorderThickness = new Thickness(1),
                    FontSize = 12,
                    Cursor = Cursors.Hand,
                    VerticalAlignment = VerticalAlignment.Top
                };
                var tpl = new ControlTemplate(typeof(Button));
                var bd = new FrameworkElementFactory(typeof(Border));
                bd.SetValue(Border.CornerRadiusProperty, new CornerRadius(15));
                bd.SetValue(Border.BackgroundProperty, new TemplateBindingExtension(Button.BackgroundProperty));
                bd.SetValue(Border.BorderBrushProperty, new TemplateBindingExtension(Button.BorderBrushProperty));
                bd.SetValue(Border.BorderThicknessProperty, new TemplateBindingExtension(Button.BorderThicknessProperty));
                var cp = new FrameworkElementFactory(typeof(ContentPresenter));
                cp.SetValue(ContentPresenter.HorizontalAlignmentProperty, HorizontalAlignment.Center);
                cp.SetValue(ContentPresenter.VerticalAlignmentProperty, VerticalAlignment.Center);
                bd.AppendChild(cp);
                tpl.VisualTree = bd;
                btn.Template = tpl;
                btn.Click += (_, __) => onClick();
                return btn;
            }

            private static Button CreatePillButton(string text, bool primary, Action onClick)
            {
                var btn = new Button
                {
                    Content = text,
                    Padding = new Thickness(18, 8, 18, 8),
                    FontFamily = new FontFamily("Segoe UI Variable, Segoe UI"),
                    FontSize = 12.5,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = primary ? new SolidColorBrush(Color.FromRgb(12, 13, 18)) : Brushes.White,
                    Background = primary
                        ? Brushes.White
                        : new SolidColorBrush(Color.FromArgb(26, 255, 255, 255)),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(44, 255, 255, 255)),
                    BorderThickness = new Thickness(1),
                    Cursor = Cursors.Hand
                };
                var tpl = new ControlTemplate(typeof(Button));
                var bd = new FrameworkElementFactory(typeof(Border));
                bd.SetValue(Border.CornerRadiusProperty, new CornerRadius(15));
                bd.SetValue(Border.BackgroundProperty, new TemplateBindingExtension(Button.BackgroundProperty));
                bd.SetValue(Border.BorderBrushProperty, new TemplateBindingExtension(Button.BorderBrushProperty));
                bd.SetValue(Border.BorderThicknessProperty, new TemplateBindingExtension(Button.BorderThicknessProperty));
                bd.SetValue(Border.PaddingProperty, new TemplateBindingExtension(Button.PaddingProperty));
                var cp = new FrameworkElementFactory(typeof(ContentPresenter));
                cp.SetValue(ContentPresenter.HorizontalAlignmentProperty, HorizontalAlignment.Center);
                cp.SetValue(ContentPresenter.VerticalAlignmentProperty, VerticalAlignment.Center);
                bd.AppendChild(cp);
                tpl.VisualTree = bd;
                btn.Template = tpl;
                btn.Click += (_, __) => onClick();
                return btn;
            }

            private static CheckBox CreateCheck(string label, bool isChecked, FontFamily font)
            {
                return new CheckBox
                {
                    Content = new TextBlock
                    {
                        Text = label,
                        FontFamily = font,
                        FontSize = 12.5,
                        Foreground = new SolidColorBrush(Color.FromArgb(220, 255, 255, 255))
                    },
                    IsChecked = isChecked,
                    Margin = new Thickness(0, 4, 0, 4),
                    Cursor = Cursors.Hand
                };
            }

            private void BrowseFolder()
            {
                using (var dlg = new System.Windows.Forms.FolderBrowserDialog())
                {
                    dlg.Description = "Choose where to install VetroWave Desktop";
                    dlg.SelectedPath = _pathBox.Text;
                    if (dlg.ShowDialog() == System.Windows.Forms.DialogResult.OK && !string.IsNullOrWhiteSpace(dlg.SelectedPath))
                    {
                        string chosen = dlg.SelectedPath.TrimEnd('\\');
                        if (!chosen.EndsWith("VetroWave", StringComparison.OrdinalIgnoreCase))
                            chosen = System.IO.Path.Combine(chosen, "VetroWave");
                        _pathBox.Text = chosen;
                    }
                }
            }

            private void SetProgress(double fraction, string title, string detail)
            {
                Dispatcher.InvokeAsync(() =>
                {
                    double clamped = Math.Max(0.0, Math.Min(1.0, fraction));
                    double hostW = _progressHost.ActualWidth > 0 ? _progressHost.ActualWidth : 440;
                    _progressFill.Width = hostW * clamped;
                    _statusTitle.Text = title;
                    _statusDetail.Text = detail;
                    _percentLabel.Text = ((int)Math.Round(clamped * 100)) + "%";
                });
            }

            private async void OnPrimaryClick()
            {
                if (_finished)
                {
                    if (!_uninstallMode && _launchCheck.IsChecked == true && File.Exists(_installedExePath))
                    {
                        try
                        {
                            Process.Start(new ProcessStartInfo
                            {
                                FileName = _installedExePath,
                                WorkingDirectory = System.IO.Path.GetDirectoryName(_installedExePath),
                                UseShellExecute = true
                            });
                        }
                        catch { }
                    }
                    Close();
                    return;
                }

                if (_busy) return;
                _busy = true;
                _cts = new CancellationTokenSource();

                _primaryBtn.IsEnabled = false;
                if (_browseBtn != null) _browseBtn.IsEnabled = false;
                if (_pathBox != null) _pathBox.IsEnabled = false;
                if (_desktopCheck != null) _desktopCheck.IsEnabled = false;
                if (_startMenuCheck != null) _startMenuCheck.IsEnabled = false;

                try
                {
                    if (_uninstallMode)
                    {
                        await Task.Run(() => RunUninstall());
                        _finished = true;
                        _secondaryBtn.Visibility = Visibility.Collapsed;
                        _primaryBtn.Content = "Finish";
                        _primaryBtn.IsEnabled = true;
                    }
                    else
                    {
                        string targetDir = _pathBox.Text.Trim();
                        bool mkDesktop = _desktopCheck.IsChecked == true;
                        bool mkStart = _startMenuCheck.IsChecked == true;
                        await Task.Run(() => RunInstall(targetDir, mkDesktop, mkStart, _cts.Token));
                        _finished = true;
                        _secondaryBtn.Visibility = Visibility.Collapsed;
                        _primaryBtn.Content = _launchCheck.IsChecked == true ? "Launch VetroWave" : "Finish";
                        _primaryBtn.IsEnabled = true;
                    }
                }
                catch (OperationCanceledException)
                {
                    SetProgress(0, "Setup cancelled", "No changes were kept.");
                    _primaryBtn.IsEnabled = true;
                    _secondaryBtn.Content = "Close";
                }
                catch (Exception ex)
                {
                    _exitCodeResult = 1;
                    SetProgress(0, "Setup encountered an issue", ex.Message);
                    _primaryBtn.IsEnabled = true;
                    if (_browseBtn != null) _browseBtn.IsEnabled = true;
                    if (_pathBox != null) _pathBox.IsEnabled = true;
                }
                finally
                {
                    _busy = false;
                }
            }

            private void RunInstall(string targetDir, bool desktopShortcut, bool startShortcut, CancellationToken token)
            {
                Directory.CreateDirectory(targetDir);
                StopRunningVetroWave();

                string exeDir = AppDomain.CurrentDomain.BaseDirectory;
                string localZip = System.IO.Path.Combine(exeDir, PackageFileName);
                string zipPath = localZip;
                bool deleteTempZip = false;

                if (File.Exists(localZip))
                {
                    SetProgress(0.25, "Found local archive", "Installing directly from local package...");
                }
                else
                {
                    zipPath = System.IO.Path.Combine(System.IO.Path.GetTempPath(), "VetroWave-Setup-" + Guid.NewGuid().ToString("N") + ".zip");
                    deleteTempZip = true;
                    DownloadFileWithProgress(DownloadUrl, zipPath, token);
                }

                try
                {
                    SetProgress(0.70, "Extracting VetroWave Desktop...", "Unpacking app runtime cleanly into " + targetDir);
                    using (var archive = ZipFile.OpenRead(zipPath))
                    {
                        int totalEntries = Math.Max(1, archive.Entries.Count);
                        int done = 0;
                        foreach (ZipArchiveEntry entry in archive.Entries)
                        {
                            token.ThrowIfCancellationRequested();
                            string rel = entry.FullName.Replace('/', '\\');
                            if (rel.StartsWith(@"VetroWave\", StringComparison.OrdinalIgnoreCase))
                                rel = rel.Substring(@"VetroWave\".Length);
                            if (string.IsNullOrEmpty(rel))
                            {
                                done++;
                                continue;
                            }

                            string dest = System.IO.Path.GetFullPath(System.IO.Path.Combine(targetDir, rel));
                            string rootFull = System.IO.Path.GetFullPath(targetDir).TrimEnd('\\') + "\\";
                            if (!dest.StartsWith(rootFull, StringComparison.OrdinalIgnoreCase))
                                throw new InvalidDataException("Blocked unsafe path in archive: " + entry.FullName);

                            if (rel.EndsWith("\\", StringComparison.Ordinal))
                            {
                                Directory.CreateDirectory(dest);
                            }
                            else
                            {
                                Directory.CreateDirectory(System.IO.Path.GetDirectoryName(dest));
                                entry.ExtractToFile(dest, overwrite: true);
                            }

                            done++;
                            if (done % 18 == 0 || done == totalEntries)
                            {
                                double frac = 0.70 + 0.24 * ((double)done / totalEntries);
                                SetProgress(frac, "Extracting VetroWave Desktop...", rel);
                            }
                        }
                    }
                }
                finally
                {
                    if (deleteTempZip && File.Exists(zipPath))
                    {
                        try { File.Delete(zipPath); } catch { }
                    }
                }

                SetProgress(0.96, "Creating shortcuts & uninstaller...", "Finalizing VetroWave Desktop v" + AppVersion);
                _installedExePath = System.IO.Path.Combine(targetDir, "VetroWave.exe");
                if (!File.Exists(_installedExePath))
                    throw new FileNotFoundException("VetroWave.exe missing after extraction", _installedExePath);

                string selfPath = Assembly.GetExecutingAssembly().Location;
                string uninstallExe = System.IO.Path.Combine(targetDir, "VetroWave-Uninstall.exe");
                if (!string.IsNullOrEmpty(selfPath) && File.Exists(selfPath) &&
                    !string.Equals(selfPath, uninstallExe, StringComparison.OrdinalIgnoreCase))
                {
                    File.Copy(selfPath, uninstallExe, overwrite: true);
                }

                if (desktopShortcut)
                {
                    string desk = System.IO.Path.Combine(
                        Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory),
                        "VetroWave.lnk");
                    CreateShortcut(desk, _installedExePath, targetDir);
                }

                if (startShortcut)
                {
                    string programs = System.IO.Path.Combine(
                        Environment.GetFolderPath(Environment.SpecialFolder.Programs),
                        "VetroWave.lnk");
                    CreateShortcut(programs, _installedExePath, targetDir);
                }

                using (RegistryKey key = Registry.CurrentUser.CreateSubKey(UninstallRegPath))
                {
                    if (key != null)
                    {
                        key.SetValue("DisplayName", "VetroWave Desktop");
                        key.SetValue("DisplayVersion", AppVersion);
                        key.SetValue("Publisher", "Priyanshu Joshi");
                        key.SetValue("InstallLocation", targetDir);
                        key.SetValue("DisplayIcon", _installedExePath);
                        key.SetValue("UninstallString", "\"" + uninstallExe + "\" --uninstall");
                        key.SetValue("NoModify", 1, RegistryValueKind.DWord);
                        key.SetValue("NoRepair", 1, RegistryValueKind.DWord);
                    }
                }

                SetProgress(1.0, "VetroWave Desktop is ready", "Installed cleanly to " + targetDir);
            }

            private void RunUninstall()
            {
                SetProgress(0.25, "Stopping VetroWave Desktop...", "Closing running processes");
                StopRunningVetroWave();

                string installDir = null;
                using (RegistryKey key = Registry.CurrentUser.OpenSubKey(UninstallRegPath, writable: false))
                {
                    installDir = key != null ? key.GetValue("InstallLocation") as string : null;
                }
                if (string.IsNullOrWhiteSpace(installDir))
                    installDir = System.IO.Path.GetDirectoryName(Assembly.GetExecutingAssembly().Location);

                SetProgress(0.55, "Removing shortcuts...", "Cleaning Desktop and Start Menu");
                TryDeleteFile(System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), "VetroWave.lnk"));
                TryDeleteFile(System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), "VetroWave.lnk"));

                try { Registry.CurrentUser.DeleteSubKeyTree(UninstallRegPath, throwOnMissingSubKey: false); } catch { }

                SetProgress(0.85, "Removing application files...", installDir);
                if (!string.IsNullOrWhiteSpace(installDir) && Directory.Exists(installDir))
                {
                    foreach (string sub in Directory.GetDirectories(installDir))
                    {
                        try { Directory.Delete(sub, true); } catch { }
                    }
                    foreach (string file in Directory.GetFiles(installDir))
                    {
                        if (!file.EndsWith("VetroWave-Uninstall.exe", StringComparison.OrdinalIgnoreCase))
                            TryDeleteFile(file);
                    }
                    // Remove self & folder cleanly after wizard closes
                    Process.Start(new ProcessStartInfo
                    {
                        FileName = "cmd.exe",
                        Arguments = "/c ping 127.0.0.1 -n 3 > nul & rd /s /q \"" + installDir + "\"",
                        CreateNoWindow = true,
                        WindowStyle = ProcessWindowStyle.Hidden
                    });
                }

                SetProgress(1.0, "VetroWave Desktop uninstalled", "Cleanly removed from your PC.");
            }

            private void DownloadFileWithProgress(string url, string destPath, CancellationToken token)
            {
                SetProgress(0.03, "Connecting to GitHub Release...", "Requesting VetroWave v" + AppVersion);
                var req = (HttpWebRequest)WebRequest.Create(url);
                req.UserAgent = "VetroWave-Setup/" + AppVersion;
                req.AllowAutoRedirect = true;
                req.Timeout = 30000;

                using (var resp = (HttpWebResponse)req.GetResponse())
                using (Stream net = resp.GetResponseStream())
                using (var fs = new FileStream(destPath, FileMode.Create, FileAccess.Write, FileShare.None))
                {
                    long total = resp.ContentLength;
                    byte[] buf = new byte[64 * 1024];
                    long downloaded = 0;
                    int read;
                    DateTime lastUi = DateTime.MinValue;

                    while ((read = net.Read(buf, 0, buf.Length)) > 0)
                    {
                        token.ThrowIfCancellationRequested();
                        fs.Write(buf, 0, read);
                        downloaded += read;

                        DateTime now = DateTime.UtcNow;
                        if ((now - lastUi).TotalMilliseconds >= 80)
                        {
                            lastUi = now;
                            double mbDone = downloaded / (1024.0 * 1024.0);
                            if (total > 0)
                            {
                                double mbTotal = total / (1024.0 * 1024.0);
                                double frac = 0.05 + 0.65 * ((double)downloaded / total);
                                SetProgress(
                                    frac,
                                    "Downloading VetroWave Desktop...",
                                    string.Format("{0:0.0} MB of {1:0.0} MB", mbDone, mbTotal));
                            }
                            else
                            {
                                SetProgress(0.35, "Downloading VetroWave Desktop...", string.Format("{0:0.0} MB received", mbDone));
                            }
                        }
                    }
                }
            }

            private static void StopRunningVetroWave()
            {
                foreach (Process p in Process.GetProcessesByName("VetroWave"))
                {
                    try { p.Kill(); p.WaitForExit(3000); } catch { }
                }
            }

            private static void TryDeleteFile(string path)
            {
                try { if (File.Exists(path)) File.Delete(path); } catch { }
            }

            private static void CreateShortcut(string shortcutPath, string targetExe, string workDir)
            {
                try
                {
                    Type shellType = Type.GetTypeFromProgID("WScript.Shell");
                    if (shellType == null) return;
                    dynamic shell = Activator.CreateInstance(shellType);
                    dynamic sc = shell.CreateShortcut(shortcutPath);
                    sc.TargetPath = targetExe;
                    sc.WorkingDirectory = workDir;
                    sc.IconLocation = targetExe + ",0";
                    sc.Description = "VetroWave Desktop";
                    sc.Save();
                    Marshal.FinalReleaseComObject(sc);
                    Marshal.FinalReleaseComObject(shell);
                }
                catch { }
            }
        }
    }
}
