using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Threading;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Controls.Primitives;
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
        private const string AppVersion = "2.0.9";
        private const string PackageFileName = "VetroWave-Desktop-v2.0.9-win-x64-portable.zip";
        private const string DownloadUrl =
            "https://github.com/priyanshuujoshi/VetroWave-Desktop/releases/download/v2.0.9/VetroWave-Desktop-v2.0.9-win-x64-portable.zip";
        private const string UninstallRegPath = @"Software\Microsoft\Windows\CurrentVersion\Uninstall\VetroWave";

        [STAThread]
        public static int Main(string[] args)
        {
            ServicePointManager.SecurityProtocol =
                SecurityProtocolType.Tls12 | (SecurityProtocolType)3072;

            bool uninstallMode = false;
            bool silentMode = false;
            bool launchAfterInstall = false;
            bool verifyOnly = false;
            string capturePath = null;
            string previewPage = null;
            string langOverride = null;

            for (int i = 0; i < args.Length; i++)
            {
                string arg = args[i];
                if (string.Equals(arg, "--uninstall", StringComparison.OrdinalIgnoreCase) ||
                    string.Equals(arg, "/uninstall", StringComparison.OrdinalIgnoreCase))
                {
                    uninstallMode = true;
                }
                else if (string.Equals(arg, "--silent", StringComparison.OrdinalIgnoreCase) ||
                         string.Equals(arg, "/silent", StringComparison.OrdinalIgnoreCase) ||
                         string.Equals(arg, "/qn", StringComparison.OrdinalIgnoreCase))
                {
                    silentMode = true;
                }
                else if (string.Equals(arg, "--launch", StringComparison.OrdinalIgnoreCase))
                {
                    launchAfterInstall = true;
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
                else if (string.Equals(arg, "--page", StringComparison.OrdinalIgnoreCase) && i + 1 < args.Length)
                {
                    previewPage = args[++i];
                }
                else if (string.Equals(arg, "--lang", StringComparison.OrdinalIgnoreCase) && i + 1 < args.Length)
                {
                    langOverride = args[++i];
                }
            }

            SetupL10n.Init(langOverride);

            if (silentMode)
            {
                return RunSilent(uninstallMode, launchAfterInstall);
            }

            var app = new Application();
            var win = new SetupWindow(uninstallMode, verifyOnly, capturePath, previewPage);
            app.Run(win);
            return win.ExitCodeResult;
        }

        private static int RunSilent(bool uninstall, bool launchAfterInstall)
        {
            try
            {
                var core = new InstallerCore();
                string defaultDir = System.IO.Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                    "VetroWave");
                if (uninstall)
                    core.RunUninstall(null);
                else
                {
                    core.RunInstall(defaultDir, desktopShortcut: true, startShortcut: true, token: CancellationToken.None, onProgress: null);
                    if (launchAfterInstall && !string.IsNullOrEmpty(core.InstalledExePath) && File.Exists(core.InstalledExePath))
                    {
                        Process.Start(new ProcessStartInfo
                        {
                            FileName = core.InstalledExePath,
                            WorkingDirectory = defaultDir,
                            UseShellExecute = true
                        });
                    }
                }
                return 0;
            }
            catch
            {
                return 1;
            }
        }

        private sealed class InstallerCore
        {
            public string InstalledExePath { get; private set; }

            public void RunInstall(
                string targetDir,
                bool desktopShortcut,
                bool startShortcut,
                CancellationToken token,
                Action<double, string, string, int> onProgress)
            {
                Action<double, string, string, int> report = (f, t, d, stage) =>
                {
                    if (onProgress != null) onProgress(f, t, d, stage);
                };

                Directory.CreateDirectory(targetDir);
                StopRunningVetroWave();

                string exeDir = AppDomain.CurrentDomain.BaseDirectory;
                string localZip = System.IO.Path.Combine(exeDir, PackageFileName);
                if (!File.Exists(localZip))
                {
                    // Also check current working directory in case invoked via MSI CustomAction
                    string cwdZip = System.IO.Path.Combine(Environment.CurrentDirectory, PackageFileName);
                    if (File.Exists(cwdZip)) localZip = cwdZip;
                }

                string zipPath = localZip;
                bool deleteTempZip = false;

                if (File.Exists(localZip))
                {
                    report(0.28, "Verified local archive", "Installing offline from " + PackageFileName, 1);
                }
                else
                {
                    zipPath = System.IO.Path.Combine(
                        System.IO.Path.GetTempPath(),
                        "VetroWave-Setup-" + Guid.NewGuid().ToString("N") + ".zip");
                    deleteTempZip = true;
                    DownloadFileWithProgress(DownloadUrl, zipPath, token, report);
                }

                try
                {
                    report(0.68, "Extracting runtime & assets...", "Writing into " + targetDir, 2);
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
                                throw new InvalidDataException("Blocked unsafe zip entry: " + entry.FullName);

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
                                double frac = 0.68 + 0.25 * ((double)done / totalEntries);
                                report(frac, "Extracting VetroWave Desktop...", rel, 2);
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

                report(0.95, "Finalizing installation...", "Creating shortcuts & Windows registration", 3);
                InstalledExePath = System.IO.Path.Combine(targetDir, "VetroWave.exe");
                if (!File.Exists(InstalledExePath))
                    throw new FileNotFoundException("VetroWave.exe missing after extraction", InstalledExePath);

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
                    CreateShortcut(desk, InstalledExePath, targetDir);
                }

                if (startShortcut)
                {
                    string programs = System.IO.Path.Combine(
                        Environment.GetFolderPath(Environment.SpecialFolder.Programs),
                        "VetroWave.lnk");
                    CreateShortcut(programs, InstalledExePath, targetDir);
                }

                using (RegistryKey key = Registry.CurrentUser.CreateSubKey(UninstallRegPath))
                {
                    if (key != null)
                    {
                        key.SetValue("DisplayName", "VetroWave Desktop");
                        key.SetValue("DisplayVersion", AppVersion);
                        key.SetValue("Publisher", "Priyanshu Joshi");
                        key.SetValue("InstallLocation", targetDir);
                        key.SetValue("DisplayIcon", InstalledExePath);
                        key.SetValue("UninstallString", "\"" + uninstallExe + "\" --uninstall");
                        key.SetValue("NoModify", 1, RegistryValueKind.DWord);
                        key.SetValue("NoRepair", 1, RegistryValueKind.DWord);
                    }
                }

                report(1.0, "VetroWave Desktop installed", targetDir, 3);
            }

            public void RunUninstall(Action<double, string, string, int> onProgress)
            {
                Action<double, string, string, int> report = (f, t, d, stage) =>
                {
                    if (onProgress != null) onProgress(f, t, d, stage);
                };

                report(0.25, "Stopping running instances...", "Ensuring clean file removal", 0);
                StopRunningVetroWave();

                string installDir = null;
                using (RegistryKey key = Registry.CurrentUser.OpenSubKey(UninstallRegPath, writable: false))
                {
                    installDir = key != null ? key.GetValue("InstallLocation") as string : null;
                }
                if (string.IsNullOrWhiteSpace(installDir))
                    installDir = System.IO.Path.GetDirectoryName(Assembly.GetExecutingAssembly().Location);

                report(0.55, "Removing shortcuts & registration...", "Desktop, Start Menu & Apps list", 1);
                TryDeleteFile(System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), "VetroWave.lnk"));
                TryDeleteFile(System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), "VetroWave.lnk"));
                try { Registry.CurrentUser.DeleteSubKeyTree(UninstallRegPath, throwOnMissingSubKey: false); } catch { }

                report(0.85, "Cleaning application runtime...", installDir, 2);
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
                    Process.Start(new ProcessStartInfo
                    {
                        FileName = "cmd.exe",
                        Arguments = "/c ping 127.0.0.1 -n 3 > nul & rd /s /q \"" + installDir + "\"",
                        CreateNoWindow = true,
                        WindowStyle = ProcessWindowStyle.Hidden
                    });
                }

                report(1.0, "VetroWave Desktop removed", "Personal settings preserved in AppData.", 3);
            }

            private static void DownloadFileWithProgress(
                string url,
                string destPath,
                CancellationToken token,
                Action<double, string, string, int> report)
            {
                report(0.04, "Connecting to GitHub Release...", "Requesting VetroWave v" + AppVersion, 0);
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
                    DateTime started = DateTime.UtcNow;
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
                            double sec = Math.Max(0.2, (now - started).TotalSeconds);
                            double speed = mbDone / sec;
                            if (total > 0)
                            {
                                double mbTotal = total / (1024.0 * 1024.0);
                                double frac = 0.06 + 0.62 * ((double)downloaded / total);
                                report(
                                    frac,
                                    "Downloading VetroWave Desktop...",
                                    string.Format("{0:0.0} / {1:0.0} MB  •  {2:0.0} MB/s", mbDone, mbTotal, speed),
                                    1);
                            }
                            else
                            {
                                report(
                                    0.35,
                                    "Downloading VetroWave Desktop...",
                                    string.Format("{0:0.0} MB received  •  {1:0.0} MB/s", mbDone, speed),
                                    1);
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

        private static class SetupL10n
        {
            public static readonly string[] SupportedOrder = new[]
            {
                "en", "hi", "es", "pt", "fr", "de", "ru", "ja", "ko", "it", "tr", "id", "vi", "th", "pl", "sv", "zh", "ar", "ur"
            };

            public static string Lang = "en";

            private static readonly Dictionary<string, string> NativeNames = new Dictionary<string, string>
            {
                { "en", "English" }, { "hi", "हिन्दी" }, { "es", "Español" }, { "pt", "Português" },
                { "fr", "Français" }, { "de", "Deutsch" }, { "ru", "Русский" }, { "ja", "日本語" },
                { "ko", "한국어" }, { "it", "Italiano" }, { "tr", "Türkçe" }, { "id", "Bahasa" },
                { "vi", "Tiếng Việt" }, { "th", "ไทย" }, { "pl", "Polski" }, { "sv", "Svenska" },
                { "zh", "中文" }, { "ar", "العربية" }, { "ur", "اردو" }
            };

            private static readonly Dictionary<string, Dictionary<string, string>> Maps = new Dictionary<string, Dictionary<string, string>>
            {
                { "en", new Dictionary<string, string> {
                    { "win_title", "VetroWave Desktop Setup" },
                    { "win_uninstall", "Uninstall VetroWave Desktop" },
                    { "hdr_title", "VetroWave Desktop" },
                    { "hdr_uninstall", "Uninstall VetroWave" },
                    { "hdr_sub", "Light Setup Wizard" },
                    { "hdr_sub_uninst", "Clean Uninstaller" },
                    { "hero_title", "Music, Crafted in Clear Liquid Glass." },
                    { "hero_sub", "Lightweight installer pulls verified x64 runtime files directly from GitHub Releases or local package next to Setup." },
                    { "f1_t", "Vio (Beta) Voice Assistant & Liquid Glass" },
                    { "f1_s", "Multilingual voice control, 187+ Piper voices, 27+ Aura themes & centered art" },
                    { "f2_t", "Word-Synced Motion Lyrics & Borderless Video" },
                    { "f2_s", "Apple Music syllable lyrics + slide-out Lyrics, Queue & Video fallback" },
                    { "f3_t", "Phone Handoff, LAN Transfer & Full Localization" },
                    { "f3_s", "Sync playback with VetroWave Mobile & drop music over Wi-Fi in any language" },
                    { "customize", "Customize" },
                    { "express", "Express Install" },
                    { "back", "Back" },
                    { "cancel", "Cancel" },
                    { "close", "Close" },
                    { "done", "Done" },
                    { "retry", "Retry" },
                    { "install_now", "Install Now" },
                    { "uninstall_now", "Uninstall Now" },
                    { "installing", "Installing..." },
                    { "removing", "Removing..." },
                    { "launch_app", "Launch VetroWave" },
                    { "browse", "Browse" },
                    { "folder_lbl", "Install Folder" },
                    { "space_hint", "Estimated footprint: ~390 MB extracted • No admin UAC prompt required" },
                    { "desk_t", "Create Desktop shortcut" },
                    { "desk_s", "Pin quick-launch icon to Desktop" },
                    { "start_t", "Add to Start Menu" },
                    { "start_s", "Register VetroWave Desktop in Programs list" },
                    { "launch_t", "Launch after setup" },
                    { "launch_s", "Open VetroWave Desktop immediately when done" },
                    { "rm_title", "Remove VetroWave Desktop v" },
                    { "rm_body", "Removes VetroWave application files, Start Menu shortcut, Desktop shortcut, and Windows Apps entry cleanly. Your personal playlists and settings in AppData remain untouched." },
                    { "p0", "Connect" }, { "p1", "Download" }, { "p2", "Extract" }, { "p3", "Finalize" },
                    { "u0", "Stop App" }, { "u1", "Shortcuts" }, { "u2", "Clean Files" }, { "u3", "Done" },
                    { "prep", "Preparing installation..." },
                    { "chk_cache", "Checking local archive cache and GitHub Releases..." },
                    { "extracting", "Extracting VetroWave Desktop..." },
                    { "finalizing", "Finalizing installation..." },
                    { "ready_title", "VetroWave Desktop is Ready" },
                    { "uninst_title", "VetroWave Desktop Uninstalled" },
                    { "installed_into", "Installed into " },
                    { "uninst_sub", "Shortcuts and registry entries have been cleanly removed." },
                    { "footer_meta", "GPL-3.0 • Windows 10/11 (x64) • Multilingual Wizard" },
                }},
                { "hi", new Dictionary<string, string> {
                    { "win_title", "VetroWave डेस्कटॉप सेटअप" }, { "win_uninstall", "VetroWave डेस्कटॉप हटाएं" },
                    { "hdr_title", "VetroWave डेस्कटॉप" }, { "hdr_uninstall", "VetroWave हटाएं" },
                    { "hdr_sub", "तेज़ सेटअप विज़ार्ड" }, { "hdr_sub_uninst", "क्लीन अनइंस्टॉलर" },
                    { "hero_title", "क्लियर लिक्विड ग्लास में संगीत का अनुभव।" },
                    { "hero_sub", "हल्का इंस्टॉलर GitHub रिलीज़ या पास के ऑफ़लाइन पैकेज से सुरक्षित x64 फ़ाइलें इंस्टॉल करता है।" },
                    { "f1_t", "Vio (बीटा) वॉइस असिस्टेंट और लिक्विड ग्लास" },
                    { "f1_s", "बहुभाषी वॉइस कंट्रोल, 187+ Piper आवाज़ें और 27+ Aura थीम" },
                    { "f2_t", "सिंक्ड लिरिक्स और बॉर्डरलेस वीडियो" },
                    { "f2_s", "वर्ड-सिंक्ड लिरिक्स + स्लाइड-आउट कतार और वीडियो प्लेबैक" },
                    { "f3_t", "फ़ोन हैंडऑफ़, Wi-Fi ट्रांसफ़र और पूर्ण अनुवाद" },
                    { "f3_s", "VetroWave मोबाइल के साथ सिंक करें और हर भाषा में चलाएं" },
                    { "customize", "कस्टमाइज़" }, { "express", "त्वरित इंस्टॉल" }, { "back", "पीछे" },
                    { "cancel", "रद्द करें" }, { "close", "बंद करें" }, { "done", "पूर्ण" }, { "retry", "पुनः प्रयास" },
                    { "install_now", "अभी इंस्टॉल करें" }, { "uninstall_now", "अभी हटाएं" },
                    { "installing", "इंस्टॉल हो रहा है..." }, { "removing", "हटाया जा रहा है..." },
                    { "launch_app", "VetroWave खोलें" }, { "browse", "ब्राउज़" },
                    { "folder_lbl", "इंस्टॉल फ़ोल्डर" },
                    { "space_hint", "अनुमानित स्पेस: ~390 MB • एडमिन अनुमति की आवश्यकता नहीं" },
                    { "desk_t", "डेस्कटॉप शॉर्टकट बनाएं" }, { "desk_s", "डेस्कटॉप पर आइकन पिन करें" },
                    { "start_t", "स्टार्ट मेनू में जोड़ें" }, { "start_s", "प्रोग्राम सूची में VetroWave जोड़ें" },
                    { "launch_t", "सेटअप के बाद खोलें" }, { "launch_s", "इंस्टॉल पूरा होते ही VetroWave शुरू करें" },
                    { "rm_title", "VetroWave डेस्कटॉप हटाएं v" },
                    { "rm_body", "ऐप फ़ाइलें, डेस्कटॉप और स्टार्ट मेनू शॉर्टकट साफ़ हटाता है। AppData में आपकी सेटिंग्स सुरक्षित रहती हैं।" },
                    { "p0", "कनेक्ट" }, { "p1", "डाउनलोड" }, { "p2", "एक्सट्रैक्ट" }, { "p3", "पूर्ण" },
                    { "u0", "ऐप बंद" }, { "u1", "शॉर्टकट" }, { "u2", "फ़ाइल सफ़ाई" }, { "u3", "पूर्ण" },
                    { "prep", "इंस्टॉलेशन तैयार हो रहा है..." },
                    { "chk_cache", "लोकल कैश और GitHub रिलीज़ की जांच..." },
                    { "extracting", "VetroWave डेस्कटॉप निकाला जा रहा है..." },
                    { "finalizing", "इंस्टॉलेशन पूरा किया जा रहा है..." },
                    { "ready_title", "VetroWave डेस्कटॉप तैयार है" },
                    { "uninst_title", "VetroWave डेस्कटॉप हटा दिया गया" },
                    { "installed_into", "इंस्टॉल स्थान: " },
                    { "uninst_sub", "शॉर्टकट और रजिस्ट्री एंट्री साफ़ हटा दी गई हैं।" },
                    { "footer_meta", "GPL-3.0 • Windows 10/11 (x64) • बहुभाषी विज़ार्ड" },
                }},
                { "es", new Dictionary<string, string> {
                    { "win_title", "Instalador de VetroWave Desktop" }, { "win_uninstall", "Desinstalar VetroWave Desktop" },
                    { "hdr_title", "VetroWave Desktop" }, { "hdr_uninstall", "Desinstalar VetroWave" },
                    { "hdr_sub", "Asistente de instalación" }, { "hdr_sub_uninst", "Desinstalador limpio" },
                    { "hero_title", "Música diseñada en Cristal Líquido." },
                    { "hero_sub", "Instalador ligero que descarga archivos x64 verificados desde GitHub Releases o usa el paquete local." },
                    { "f1_t", "Asistente Vio (Beta) y Cristal Líquido" }, { "f1_s", "Control por voz multilingüe, 187+ voces Piper y 27+ temas Aura" },
                    { "f2_t", "Letras sincronizadas y Video sin bordes" }, { "f2_s", "Letras palabra por palabra + cola y respaldo de video" },
                    { "f3_t", "Handoff móvil, Transferencia Wi-Fi y Multidioma" }, { "f3_s", "Sincroniza con VetroWave Mobile y disfruta en tu idioma" },
                    { "customize", "Personalizar" }, { "express", "Instalación rápida" }, { "back", "Atrás" },
                    { "cancel", "Cancelar" }, { "close", "Cerrar" }, { "done", "Listo" }, { "retry", "Reintentar" },
                    { "install_now", "Instalar ahora" }, { "uninstall_now", "Desinstalar ahora" },
                    { "installing", "Instalando..." }, { "removing", "Eliminando..." },
                    { "launch_app", "Abrir VetroWave" }, { "browse", "Examinar" }, { "folder_lbl", "Carpeta de instalación" },
                    { "space_hint", "Espacio estimado: ~390 MB • Sin solicitud de administrador" },
                    { "desk_t", "Crear acceso directo en el Escritorio" }, { "desk_s", "Fijar icono rápido en el Escritorio" },
                    { "start_t", "Añadir al Menú Inicio" }, { "start_s", "Registrar VetroWave en la lista de Programas" },
                    { "launch_t", "Iniciar al finalizar" }, { "launch_s", "Abrir VetroWave Desktop automáticamente al terminar" },
                    { "rm_title", "Eliminar VetroWave Desktop v" },
                    { "rm_body", "Elimina los archivos del programa y accesos directos. Tus listas y ajustes personales en AppData se conservan." },
                    { "p0", "Conectar" }, { "p1", "Descargar" }, { "p2", "Extraer" }, { "p3", "Finalizar" },
                    { "u0", "Detener" }, { "u1", "Accesos" }, { "u2", "Limpiar" }, { "u3", "Listo" },
                    { "prep", "Preparando instalación..." }, { "chk_cache", "Comprobando caché local y GitHub Releases..." },
                    { "extracting", "Extrayendo VetroWave Desktop..." }, { "finalizing", "Finalizando instalación..." },
                    { "ready_title", "VetroWave Desktop está listo" }, { "uninst_title", "VetroWave Desktop desinstalado" },
                    { "installed_into", "Instalado en " }, { "uninst_sub", "Accesos directos y entradas del sistema eliminados." },
                    { "footer_meta", "GPL-3.0 • Windows 10/11 (x64) • Instalador multilingüe" },
                }},
                { "pt", new Dictionary<string, string> {
                    { "win_title", "Instalação do VetroWave Desktop" }, { "hdr_sub", "Assistente de Instalação" },
                    { "hero_title", "Música em Vidro Líquido Transparente." },
                    { "hero_sub", "Instalador leve que baixa os arquivos x64 verificados do GitHub Releases ou pacote local." },
                    { "customize", "Personalizar" }, { "express", "Instalação Expressa" }, { "back", "Voltar" },
                    { "cancel", "Cancelar" }, { "close", "Fechar" }, { "done", "Concluir" }, { "retry", "Tentar novamente" },
                    { "install_now", "Instalar Agora" }, { "uninstall_now", "Desinstalar Agora" },
                    { "installing", "Instalando..." }, { "removing", "Removendo..." }, { "launch_app", "Abrir VetroWave" },
                    { "browse", "Procurar" }, { "folder_lbl", "Pasta de Instalação" },
                    { "desk_t", "Criar atalho na Área de Trabalho" }, { "start_t", "Adicionar ao Menu Iniciar" }, { "launch_t", "Iniciar após concluir" },
                    { "prep", "Preparando instalação..." }, { "ready_title", "VetroWave Desktop está pronto" },
                    { "installed_into", "Instalado em " }, { "footer_meta", "GPL-3.0 • Windows 10/11 (x64) • Instalador multilíngue" },
                }},
                { "fr", new Dictionary<string, string> {
                    { "win_title", "Installation de VetroWave Desktop" }, { "hdr_sub", "Assistant d'installation" },
                    { "hero_title", "La musique en Verre Liquide." },
                    { "hero_sub", "Installeur léger téléchargeant les fichiers x64 vérifiés depuis GitHub Releases ou le paquet local." },
                    { "customize", "Personnaliser" }, { "express", "Installation Express" }, { "back", "Retour" },
                    { "cancel", "Annuler" }, { "close", "Fermer" }, { "done", "Terminé" }, { "retry", "Réessayer" },
                    { "install_now", "Installer" }, { "uninstall_now", "Désinstaller" },
                    { "installing", "Installation..." }, { "removing", "Suppression..." }, { "launch_app", "Lancer VetroWave" },
                    { "browse", "Parcourir" }, { "folder_lbl", "Dossier d'installation" },
                    { "desk_t", "Créer un raccourci Bureau" }, { "start_t", "Ajouter au menu Démarrer" }, { "launch_t", "Lancer après l'installation" },
                    { "prep", "Préparation de l'installation..." }, { "ready_title", "VetroWave Desktop est prêt" },
                    { "installed_into", "Installé dans " }, { "footer_meta", "GPL-3.0 • Windows 10/11 (x64) • Installeur multilingue" },
                }},
                { "de", new Dictionary<string, string> {
                    { "win_title", "VetroWave Desktop Setup" }, { "hdr_sub", "Setup-Assistent" },
                    { "hero_title", "Musik in klarem Liquid Glass." },
                    { "hero_sub", "Leichtes Setup lädt verifizierte x64-Dateien direkt von GitHub Releases oder lokal." },
                    { "customize", "Anpassen" }, { "express", "Express-Installation" }, { "back", "Zurück" },
                    { "cancel", "Abbrechen" }, { "close", "Schließen" }, { "done", "Fertig" }, { "retry", "Wiederholen" },
                    { "install_now", "Jetzt installieren" }, { "uninstall_now", "Jetzt deinstallieren" },
                    { "installing", "Wird installiert..." }, { "removing", "Wird entfernt..." }, { "launch_app", "VetroWave starten" },
                    { "browse", "Durchsuchen" }, { "folder_lbl", "Installationsordner" },
                    { "desk_t", "Desktop-Verknüpfung erstellen" }, { "start_t", "Zum Startmenü hinzufügen" }, { "launch_t", "Nach Einrichtung starten" },
                    { "prep", "Installation wird vorbereitet..." }, { "ready_title", "VetroWave Desktop ist bereit" },
                    { "installed_into", "Installiert in " }, { "footer_meta", "GPL-3.0 • Windows 10/11 (x64) • Mehrsprachiges Setup" },
                }},
                { "ru", new Dictionary<string, string> {
                    { "win_title", "Установка VetroWave Desktop" }, { "hdr_sub", "Мастер установки" },
                    { "hero_title", "Музыка в стиле Liquid Glass." },
                    { "customize", "Настроить" }, { "express", "Быстрая установка" }, { "back", "Назад" },
                    { "cancel", "Отмена" }, { "close", "Закрыть" }, { "done", "Готово" }, { "retry", "Повторить" },
                    { "install_now", "Установить" }, { "uninstall_now", "Удалить" },
                    { "installing", "Установка..." }, { "removing", "Удаление..." }, { "launch_app", "Запустить VetroWave" },
                    { "browse", "Обзор" }, { "folder_lbl", "Папка установки" },
                    { "desk_t", "Ярлык на рабочем столе" }, { "start_t", "Добавить в меню Пуск" }, { "launch_t", "Запустить после установки" },
                    { "prep", "Подготовка к установке..." }, { "ready_title", "VetroWave Desktop готов" },
                    { "installed_into", "Установлено в " },
                }},
                { "ja", new Dictionary<string, string> {
                    { "win_title", "VetroWave Desktop セットアップ" }, { "hdr_sub", "セットアップウィザード" },
                    { "hero_title", "クリア Liquid Glass で音楽を。" },
                    { "customize", "カスタマイズ" }, { "express", "今すぐインストール" }, { "back", "戻る" },
                    { "cancel", "キャンセル" }, { "close", "閉じる" }, { "done", "完了" }, { "retry", "再試行" },
                    { "install_now", "インストール" }, { "installing", "インストール中..." }, { "launch_app", "VetroWave を起動" },
                    { "browse", "参照" }, { "folder_lbl", "インストール先フォルダー" },
                    { "desk_t", "デスクトップにショートカットを作成" }, { "start_t", "スタートメニューに追加" }, { "launch_t", "完了後に起動" },
                    { "prep", "インストールを準備しています..." }, { "ready_title", "VetroWave Desktop の準備が完了しました" },
                }},
                { "ko", new Dictionary<string, string> {
                    { "win_title", "VetroWave Desktop 설치" }, { "hdr_sub", "설치 마법사" },
                    { "hero_title", "투명 리퀴드 글래스 음악 경험." },
                    { "customize", "사용자 지정" }, { "express", "빠른 설치" }, { "back", "뒤로" },
                    { "cancel", "취소" }, { "close", "닫기" }, { "done", "완료" }, { "retry", "다시 시도" },
                    { "install_now", "지금 설치" }, { "installing", "설치 중..." }, { "launch_app", "VetroWave 실행" },
                    { "browse", "찾아보기" }, { "folder_lbl", "설치 폴더" },
                    { "desk_t", "바탕 화면 바로 가기 만들기" }, { "start_t", "시작 메뉴에 추가" }, { "launch_t", "설치 후 실행" },
                    { "prep", "설치 준비 중..." }, { "ready_title", "VetroWave Desktop 준비 완료" },
                }},
                { "it", new Dictionary<string, string> {
                    { "win_title", "Installazione di VetroWave Desktop" }, { "customize", "Personalizza" }, { "express", "Installazione rapida" },
                    { "back", "Indietro" }, { "cancel", "Annulla" }, { "close", "Chiudi" }, { "done", "Fatto" },
                    { "install_now", "Installa ora" }, { "installing", "Installazione..." }, { "launch_app", "Avvia VetroWave" },
                    { "ready_title", "VetroWave Desktop è pronto" },
                }},
                { "tr", new Dictionary<string, string> {
                    { "win_title", "VetroWave Desktop Kurulumu" }, { "customize", "Özelleştir" }, { "express", "Hızlı Kurulum" },
                    { "back", "Geri" }, { "cancel", "İptal" }, { "close", "Kapat" }, { "done", "Bitti" },
                    { "install_now", "Şimdi Kur" }, { "installing", "Kuruluyor..." }, { "launch_app", "VetroWave'i Başlat" },
                    { "ready_title", "VetroWave Desktop Hazır" },
                }},
                { "id", new Dictionary<string, string> {
                    { "win_title", "Penginstal VetroWave Desktop" }, { "customize", "Sesuaikan" }, { "express", "Instal Cepat" },
                    { "back", "Kembali" }, { "cancel", "Batal" }, { "close", "Tutup" }, { "done", "Selesai" },
                    { "install_now", "Instal Sekarang" }, { "installing", "Menginstal..." }, { "launch_app", "Buka VetroWave" },
                    { "ready_title", "VetroWave Desktop Siap" },
                }},
                { "vi", new Dictionary<string, string> {
                    { "win_title", "Cài đặt VetroWave Desktop" }, { "customize", "Tùy chỉnh" }, { "express", "Cài đặt nhanh" },
                    { "back", "Quay lại" }, { "cancel", "Hủy" }, { "close", "Đóng" }, { "done", "Xong" },
                    { "install_now", "Cài đặt ngay" }, { "installing", "Đang cài đặt..." }, { "launch_app", "Mở VetroWave" },
                    { "ready_title", "VetroWave Desktop đã sẵn sàng" },
                }},
                { "th", new Dictionary<string, string> {
                    { "win_title", "ติดตั้ง VetroWave Desktop" }, { "customize", "กำหนดเอง" }, { "express", "ติดตั้งด่วน" },
                    { "back", "ย้อนกลับ" }, { "cancel", "ยกเลิก" }, { "close", "ปิด" }, { "done", "เสร็จสิ้น" },
                    { "install_now", "ติดตั้งตอนนี้" }, { "installing", "กำลังติดตั้ง..." }, { "launch_app", "เปิด VetroWave" },
                    { "ready_title", "VetroWave Desktop พร้อมใช้งาน" },
                }},
                { "pl", new Dictionary<string, string> {
                    { "win_title", "Instalator VetroWave Desktop" }, { "customize", "Dostosuj" }, { "express", "Szybka instalacja" },
                    { "back", "Wstecz" }, { "cancel", "Anuluj" }, { "close", "Zamknij" }, { "done", "Gotowe" },
                    { "install_now", "Zainstaluj teraz" }, { "installing", "Instalowanie..." }, { "launch_app", "Uruchom VetroWave" },
                    { "ready_title", "VetroWave Desktop gotowy" },
                }},
                { "sv", new Dictionary<string, string> {
                    { "win_title", "Installation av VetroWave Desktop" }, { "customize", "Anpassa" }, { "express", "Snabbinstallation" },
                    { "back", "Tillbaka" }, { "cancel", "Avbryt" }, { "close", "Stäng" }, { "done", "Klar" },
                    { "install_now", "Installera nu" }, { "installing", "Installerar..." }, { "launch_app", "Starta VetroWave" },
                    { "ready_title", "VetroWave Desktop är redo" },
                }},
                { "zh", new Dictionary<string, string> {
                    { "win_title", "VetroWave Desktop 安装程序" }, { "hdr_sub", "轻量安装向导" },
                    { "hero_title", "通透液态玻璃音乐体验。" },
                    { "customize", "自定义" }, { "express", "快速安装" }, { "back", "返回" },
                    { "cancel", "取消" }, { "close", "关闭" }, { "done", "完成" }, { "retry", "重试" },
                    { "install_now", "立即安装" }, { "installing", "正在安装..." }, { "launch_app", "启动 VetroWave" },
                    { "browse", "浏览" }, { "folder_lbl", "安装文件夹" },
                    { "desk_t", "创建桌面快捷方式" }, { "start_t", "添加到开始菜单" }, { "launch_t", "安装后启动" },
                    { "prep", "正在准备安装..." }, { "ready_title", "VetroWave Desktop 已就绪" },
                }},
                { "ar", new Dictionary<string, string> {
                    { "win_title", "تثبيت VetroWave Desktop" }, { "customize", "تخصيص" }, { "express", "تثبيت سريع" },
                    { "back", "رجوع" }, { "cancel", "إلغاء" }, { "close", "إغلاق" }, { "done", "تم" },
                    { "install_now", "التثبيت الآن" }, { "installing", "جاري التثبيت..." }, { "launch_app", "تشغيل VetroWave" },
                    { "ready_title", "برنامج VetroWave Desktop جاهز" },
                }},
                { "ur", new Dictionary<string, string> {
                    { "win_title", "VetroWave ڈیسک ٹاپ انسٹالیشن" }, { "customize", "حسب ضرورت" }, { "express", "فوری انسٹال" },
                    { "back", "واپس" }, { "cancel", "منسوخ" }, { "close", "بند کریں" }, { "done", "مکمل" },
                    { "install_now", "ابھی انسٹال کریں" }, { "installing", "انسٹال ہو رہا ہے..." }, { "launch_app", "VetroWave کھولیں" },
                    { "ready_title", "VetroWave ڈیسک ٹاپ تیار ہے" },
                }}
            };

            public static void Init(string explicitLang)
            {
                string code = !string.IsNullOrWhiteSpace(explicitLang)
                    ? explicitLang.Trim().ToLowerInvariant()
                    : CultureInfo.CurrentUICulture.TwoLetterISOLanguageName.ToLowerInvariant();
                if (code.Contains("-")) code = code.Split('-')[0];
                Lang = Maps.ContainsKey(code) ? code : "en";
            }

            public static string T(string key)
            {
                Dictionary<string, string> dict;
                if (Maps.TryGetValue(Lang, out dict))
                {
                    string v;
                    if (dict.TryGetValue(key, out v)) return v;
                }
                string fallback;
                return Maps["en"].TryGetValue(key, out fallback) ? fallback : key;
            }

            public static string PillText()
            {
                string name;
                return NativeNames.TryGetValue(Lang, out name) ? name : "English";
            }

            public static void CycleLanguage()
            {
                int idx = Array.IndexOf(SupportedOrder, Lang);
                Lang = SupportedOrder[(idx + 1) % SupportedOrder.Length];
            }
        }

        private sealed class SetupWindow : Window
        {
            private int _exitCodeResult;
            public int ExitCodeResult { get { return _exitCodeResult; } }

            private enum Page { Welcome, Customize, Progress, Finish }

            private readonly bool _uninstallMode;
            private readonly bool _verifyOnly;
            private readonly string _capturePath;
            private readonly string _previewPage;
            private readonly InstallerCore _core = new InstallerCore();
            private readonly FontFamily _font = new FontFamily("Segoe UI Variable, Segoe UI");

            private Page _page = Page.Welcome;
            private UIElement _welcomeView;
            private UIElement _customizeView;
            private UIElement _progressView;
            private UIElement _finishView;

            private Border[] _stepDots;
            private Border[] _stagePills;

            private TextBox _pathBox;
            private TextBlock _spaceHint;
            private ToggleButton _desktopToggle;
            private ToggleButton _startMenuToggle;
            private ToggleButton _launchToggle;

            private TextBlock _statusTitle;
            private TextBlock _statusDetail;
            private TextBlock _percentLabel;
            private Border _progressFill;
            private Grid _progressHost;
            private TextBlock _finishPathLabel;

            private Button _leftBtn;
            private Button _rightBtn;
            private TextBlock _footerMeta;

            private CancellationTokenSource _cts;
            private bool _busy;
            private string _selectedTargetDir;

            public SetupWindow(bool uninstallMode, bool verifyOnly, string capturePath, string previewPage)
            {
                _uninstallMode = uninstallMode;
                _verifyOnly = verifyOnly;
                _capturePath = capturePath;
                _previewPage = previewPage;

                _selectedTargetDir = System.IO.Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                    "VetroWave");

                Title = uninstallMode ? SetupL10n.T("win_uninstall") : SetupL10n.T("win_title");
                Width = 592;
                Height = 472;
                WindowStartupLocation = WindowStartupLocation.CenterScreen;
                WindowStyle = WindowStyle.None;
                AllowsTransparency = true;
                Background = Brushes.Transparent;
                ResizeMode = ResizeMode.CanMinimize;

                Icon = LoadEmbeddedIcon();
                Content = BuildShell();

                if (_uninstallMode)
                    ShowPage(Page.Customize);
                else if (string.Equals(_previewPage, "customize", StringComparison.OrdinalIgnoreCase))
                    ShowPage(Page.Customize);
                else if (string.Equals(_previewPage, "progress", StringComparison.OrdinalIgnoreCase))
                {
                    ShowPage(Page.Progress);
                    UpdateProgressUi(0.62, "Downloading VetroWave Desktop...", "89.4 / 144.0 MB  •  24.8 MB/s", 1);
                }
                else if (string.Equals(_previewPage, "finish", StringComparison.OrdinalIgnoreCase))
                {
                    ShowPage(Page.Finish);
                }
                else
                {
                    ShowPage(Page.Welcome);
                }

                if (_verifyOnly)
                {
                    Loaded += (_, __) =>
                    {
                        var timer = new System.Windows.Threading.DispatcherTimer
                        {
                            Interval = TimeSpan.FromMilliseconds(380)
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
                    using (Stream s = Assembly.GetExecutingAssembly().GetManifestResourceStream("logo_minimal.png"))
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

            private UIElement BuildShell()
            {
                var outer = new Border
                {
                    Margin = new Thickness(16),
                    CornerRadius = new CornerRadius(22),
                    BorderThickness = new Thickness(1),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(58, 255, 255, 255)),
                    Background = new LinearGradientBrush(
                        Color.FromRgb(9, 11, 17),
                        Color.FromRgb(15, 13, 24),
                        new Point(0, 0),
                        new Point(1, 1)),
                    Effect = new DropShadowEffect
                    {
                        Color = Colors.Black,
                        BlurRadius = 26,
                        ShadowDepth = 8,
                        Opacity = 0.72
                    }
                };

                var backdropGrid = new Grid { ClipToBounds = true };
                backdropGrid.SizeChanged += (_, __) =>
                {
                    backdropGrid.Clip = new RectangleGeometry(
                        new Rect(0, 0, backdropGrid.ActualWidth, backdropGrid.ActualHeight),
                        21,
                        21);
                };
                outer.Child = backdropGrid;

                // Top specular glass sheen + ambient obsidian nebula glows
                var glowCanvas = new Canvas { IsHitTestVisible = false };
                var topIndigo = new Ellipse
                {
                    Width = 390,
                    Height = 360,
                    Fill = new RadialGradientBrush(
                        Color.FromArgb(72, 92, 128, 255),
                        Color.FromArgb(0, 92, 128, 255))
                };
                Canvas.SetLeft(topIndigo, -100);
                Canvas.SetTop(topIndigo, -135);
                glowCanvas.Children.Add(topIndigo);

                var bottomCrimson = new Ellipse
                {
                    Width = 350,
                    Height = 340,
                    Fill = new RadialGradientBrush(
                        Color.FromArgb(56, 250, 45, 72),
                        Color.FromArgb(0, 250, 45, 72))
                };
                Canvas.SetRight(bottomCrimson, -85);
                Canvas.SetBottom(bottomCrimson, -125);
                glowCanvas.Children.Add(bottomCrimson);

                var centerCyan = new Ellipse
                {
                    Width = 260,
                    Height = 220,
                    Fill = new RadialGradientBrush(
                        Color.FromArgb(26, 56, 214, 245),
                        Color.FromArgb(0, 56, 214, 245))
                };
                Canvas.SetRight(centerCyan, 40);
                Canvas.SetTop(centerCyan, -70);
                glowCanvas.Children.Add(centerCyan);
                backdropGrid.Children.Add(glowCanvas);

                var root = new DockPanel { Margin = new Thickness(24, 20, 24, 22) };
                backdropGrid.Children.Add(root);

                // Draggable Top Header Bar
                var header = new Grid { Margin = new Thickness(0, 0, 0, 16), Background = Brushes.Transparent };
                header.MouseLeftButtonDown += (_, e) =>
                {
                    if (e.ButtonState == MouseButtonState.Pressed) DragMove();
                };
                header.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
                header.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                header.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

                var logoCard = new Border
                {
                    Width = 46,
                    Height = 46,
                    CornerRadius = new CornerRadius(13),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(56, 255, 255, 255)),
                    BorderThickness = new Thickness(1),
                    Margin = new Thickness(0, 0, 14, 0)
                };
                var logoImg = LoadEmbeddedLogo();
                if (logoImg != null)
                {
                    logoCard.Background = new ImageBrush(logoImg) { Stretch = Stretch.UniformToFill };
                }
                else
                {
                    logoCard.Background = new SolidColorBrush(Color.FromArgb(30, 255, 255, 255));
                    logoCard.Child = new TextBlock
                    {
                        Text = "V",
                        FontFamily = _font,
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
                    Text = _uninstallMode ? SetupL10n.T("hdr_uninstall") : SetupL10n.T("hdr_title"),
                    FontFamily = _font,
                    FontSize = 18.5,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = Brushes.White
                });
                titleRow.Children.Add(new Border
                {
                    Margin = new Thickness(10, 1, 0, 0),
                    Padding = new Thickness(8, 2, 8, 2),
                    CornerRadius = new CornerRadius(99),
                    Background = new SolidColorBrush(Color.FromArgb(38, 107, 138, 255)),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(72, 107, 138, 255)),
                    BorderThickness = new Thickness(1),
                    VerticalAlignment = VerticalAlignment.Center,
                    Child = new TextBlock
                    {
                        Text = "v" + AppVersion,
                        FontFamily = _font,
                        FontSize = 10.5,
                        FontWeight = FontWeights.SemiBold,
                        Foreground = new SolidColorBrush(Color.FromRgb(192, 208, 255))
                    }
                });
                titleStack.Children.Add(titleRow);

                // Step indicator dots + crisp tagline
                var subRow = new StackPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 4, 0, 0) };
                _stepDots = new Border[4];
                for (int i = 0; i < 4; i++)
                {
                    var dot = new Border
                    {
                        Width = 14,
                        Height = 4,
                        CornerRadius = new CornerRadius(2),
                        Margin = new Thickness(0, 0, 5, 0),
                        Background = new SolidColorBrush(Color.FromArgb(42, 255, 255, 255))
                    };
                    _stepDots[i] = dot;
                    subRow.Children.Add(dot);
                }
                subRow.Children.Add(new TextBlock
                {
                    Text = _uninstallMode ? SetupL10n.T("hdr_sub_uninst") : SetupL10n.T("hdr_sub"),
                    FontFamily = _font,
                    FontSize = 11.5,
                    Margin = new Thickness(6, -1, 0, 0),
                    Foreground = new SolidColorBrush(Color.FromArgb(150, 255, 255, 255))
                });
                titleStack.Children.Add(subRow);
                Grid.SetColumn(titleStack, 1);
                header.Children.Add(titleStack);

                var winControls = new StackPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Top };
                var langBtn = CreatePillButton(SetupL10n.PillText() + " ▾", primary: false, onClick: () =>
                {
                    if (_busy) return;
                    SetupL10n.CycleLanguage();
                    Page cur = _page;
                    Title = _uninstallMode ? SetupL10n.T("win_uninstall") : SetupL10n.T("win_title");
                    Content = BuildShell();
                    ShowPage(cur);
                });
                langBtn.Padding = new Thickness(10, 4, 10, 4);
                langBtn.FontSize = 11;
                langBtn.Margin = new Thickness(0, 0, 8, 0);
                winControls.Children.Add(langBtn);

                var minBtn = CreateHeaderButton("—", () => WindowState = WindowState.Minimized);
                minBtn.Margin = new Thickness(0, 0, 8, 0);
                var closeBtn = CreateHeaderButton("✕", CancelOrClose);
                winControls.Children.Add(minBtn);
                winControls.Children.Add(closeBtn);
                Grid.SetColumn(winControls, 2);
                header.Children.Add(winControls);

                DockPanel.SetDock(header, Dock.Top);
                root.Children.Add(header);

                // Footer Buttons Row
                var footer = new Grid { Margin = new Thickness(0, 16, 0, 0) };
                footer.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                footer.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
                footer.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

                _footerMeta = new TextBlock
                {
                    Text = SetupL10n.T("footer_meta"),
                    FontFamily = _font,
                    FontSize = 11,
                    Foreground = new SolidColorBrush(Color.FromArgb(120, 255, 255, 255)),
                    VerticalAlignment = VerticalAlignment.Center
                };
                Grid.SetColumn(_footerMeta, 0);
                footer.Children.Add(_footerMeta);

                _leftBtn = CreatePillButton(SetupL10n.T("customize"), primary: false, onClick: OnLeftClick);
                _leftBtn.Margin = new Thickness(0, 0, 10, 0);
                Grid.SetColumn(_leftBtn, 1);
                footer.Children.Add(_leftBtn);

                _rightBtn = CreatePillButton(SetupL10n.T("express"), primary: true, onClick: OnRightClick);
                Grid.SetColumn(_rightBtn, 2);
                footer.Children.Add(_rightBtn);

                DockPanel.SetDock(footer, Dock.Bottom);
                root.Children.Add(footer);

                // Center Glass Body Container
                var bodyCard = new Border
                {
                    CornerRadius = new CornerRadius(16),
                    Padding = new Thickness(18),
                    Background = new SolidColorBrush(Color.FromArgb(17, 255, 255, 255)),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(32, 255, 255, 255)),
                    BorderThickness = new Thickness(1)
                };
                var pageHost = new Grid();
                _welcomeView = BuildWelcomeView();
                _customizeView = BuildCustomizeView();
                _progressView = BuildProgressView();
                _finishView = BuildFinishView();

                pageHost.Children.Add(_welcomeView);
                pageHost.Children.Add(_customizeView);
                pageHost.Children.Add(_progressView);
                pageHost.Children.Add(_finishView);
                bodyCard.Child = pageHost;
                root.Children.Add(bodyCard);

                return outer;
            }

            private UIElement BuildWelcomeView()
            {
                var stack = new StackPanel { VerticalAlignment = VerticalAlignment.Center };
                stack.Children.Add(new TextBlock
                {
                    Text = SetupL10n.T("hero_title"),
                    FontFamily = _font,
                    FontSize = 19,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = Brushes.White
                });
                stack.Children.Add(new TextBlock
                {
                    Text = SetupL10n.T("hero_sub"),
                    TextWrapping = TextWrapping.Wrap,
                    FontFamily = _font,
                    FontSize = 12,
                    LineHeight = 18,
                    Foreground = new SolidColorBrush(Color.FromArgb(165, 255, 255, 255)),
                    Margin = new Thickness(0, 5, 0, 14)
                });

                stack.Children.Add(BuildFeatureRow("glass", SetupL10n.T("f1_t"), SetupL10n.T("f1_s")));
                stack.Children.Add(BuildFeatureRow("music", SetupL10n.T("f2_t"), SetupL10n.T("f2_s")));
                stack.Children.Add(BuildFeatureRow("sync", SetupL10n.T("f3_t"), SetupL10n.T("f3_s")));
                return stack;
            }

            private UIElement BuildFeatureRow(string icon, string title, string subtitle)
            {
                var row = new Border
                {
                    CornerRadius = new CornerRadius(11),
                    Padding = new Thickness(11, 9, 11, 9),
                    Margin = new Thickness(0, 0, 0, 8),
                    Background = new SolidColorBrush(Color.FromArgb(14, 255, 255, 255)),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(20, 255, 255, 255)),
                    BorderThickness = new Thickness(1)
                };
                var grid = new Grid();
                grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
                grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });

                var badge = new Border
                {
                    Width = 32,
                    Height = 32,
                    CornerRadius = new CornerRadius(9),
                    Background = new SolidColorBrush(Color.FromArgb(40, 107, 138, 255)),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(62, 126, 160, 255)),
                    BorderThickness = new Thickness(1),
                    Margin = new Thickness(0, 0, 12, 0),
                    Child = BuildVectorIcon(icon)
                };
                Grid.SetColumn(badge, 0);
                grid.Children.Add(badge);

                var txt = new StackPanel { VerticalAlignment = VerticalAlignment.Center };
                txt.Children.Add(new TextBlock
                {
                    Text = title,
                    FontFamily = _font,
                    FontSize = 12.5,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = Brushes.White
                });
                txt.Children.Add(new TextBlock
                {
                    Text = subtitle,
                    FontFamily = _font,
                    FontSize = 11.2,
                    Foreground = new SolidColorBrush(Color.FromArgb(148, 255, 255, 255)),
                    Margin = new Thickness(0, 1, 0, 0)
                });
                Grid.SetColumn(txt, 1);
                grid.Children.Add(txt);

                row.Child = grid;
                return row;
            }

            private static UIElement BuildVectorIcon(string kind)
            {
                string pathData;
                if (kind == "glass")
                {
                    // Four-point sparkle prism
                    pathData = "M12,2 L14.4,9.6 L22,12 L14.4,14.4 L12,22 L9.6,14.4 L2,12 L9.6,9.6 Z";
                }
                else if (kind == "music")
                {
                    // Beamed eighth note
                    pathData = "M10,4 L20,2.5 L20,15.5 C20,17.4 18.4,19 16.5,19 C14.6,19 13,17.4 13,15.5 C13,13.6 14.6,12 16.5,12 C17.1,12 17.6,12.15 18,12.4 L18,6.5 L12,7.4 L12,17.5 C12,19.4 10.4,21 8.5,21 C6.6,21 5,19.4 5,17.5 C5,15.6 6.6,14 8.5,14 C9.1,14 9.6,14.15 10,14.4 Z";
                }
                else
                {
                    // Concentric wireless transfer waves
                    pathData = "M12,18 C13.1,18 14,18.9 14,20 C14,21.1 13.1,22 12,22 C10.9,22 10,21.1 10,20 C10,18.9 10.9,18 12,18 Z M7.8,14.6 C9.0,13.4 10.5,12.8 12,12.8 C13.5,12.8 15.0,13.4 16.2,14.6 L14.8,16 C14.0,15.2 13.0,14.8 12,14.8 C11.0,14.8 10.0,15.2 9.2,16 Z M4.6,11.4 C6.6,9.4 9.2,8.4 12,8.4 C14.8,8.4 17.4,9.4 19.4,11.4 L18,12.8 C16.3,11.1 14.2,10.3 12,10.3 C9.8,10.3 7.7,11.1 6,12.8 Z";
                }
                return new System.Windows.Shapes.Path
                {
                    Data = Geometry.Parse(pathData),
                    Fill = Brushes.White,
                    Width = 15,
                    Height = 15,
                    Stretch = Stretch.Uniform,
                    HorizontalAlignment = HorizontalAlignment.Center,
                    VerticalAlignment = VerticalAlignment.Center
                };
            }

            private UIElement BuildCustomizeView()
            {
                var stack = new StackPanel { VerticalAlignment = VerticalAlignment.Center };
                if (_uninstallMode)
                {
                    stack.Children.Add(new TextBlock
                    {
                        Text = SetupL10n.T("rm_title") + AppVersion,
                        FontFamily = _font,
                        FontSize = 17,
                        FontWeight = FontWeights.SemiBold,
                        Foreground = Brushes.White,
                        Margin = new Thickness(0, 0, 0, 8)
                    });
                    stack.Children.Add(new TextBlock
                    {
                        Text = SetupL10n.T("rm_body"),
                        TextWrapping = TextWrapping.Wrap,
                        FontFamily = _font,
                        FontSize = 12.5,
                        LineHeight = 19,
                        Foreground = new SolidColorBrush(Color.FromArgb(185, 255, 255, 255))
                    });
                    return stack;
                }

                stack.Children.Add(new TextBlock
                {
                    Text = SetupL10n.T("folder_lbl"),
                    FontFamily = _font,
                    FontSize = 12.5,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = new SolidColorBrush(Color.FromArgb(220, 255, 255, 255)),
                    Margin = new Thickness(0, 0, 0, 6)
                });

                var pathRow = new Grid { Margin = new Thickness(0, 0, 0, 6) };
                pathRow.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                pathRow.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

                _pathBox = CreateRoundedTextBox(_selectedTargetDir);
                Grid.SetColumn(_pathBox, 0);
                pathRow.Children.Add(_pathBox);

                var browseBtn = CreatePillButton(SetupL10n.T("browse"), primary: false, onClick: BrowseFolder);
                browseBtn.Margin = new Thickness(8, 0, 0, 0);
                browseBtn.Padding = new Thickness(14, 7, 14, 7);
                Grid.SetColumn(browseBtn, 1);
                pathRow.Children.Add(browseBtn);
                stack.Children.Add(pathRow);

                _spaceHint = new TextBlock
                {
                    Text = SetupL10n.T("space_hint"),
                    FontFamily = _font,
                    FontSize = 11,
                    Foreground = new SolidColorBrush(Color.FromArgb(135, 255, 255, 255)),
                    Margin = new Thickness(2, 0, 0, 14)
                };
                stack.Children.Add(_spaceHint);

                _desktopToggle = AddSwitchRow(stack, SetupL10n.T("desk_t"), SetupL10n.T("desk_s"), true);
                _startMenuToggle = AddSwitchRow(stack, SetupL10n.T("start_t"), SetupL10n.T("start_s"), true);
                _launchToggle = AddSwitchRow(stack, SetupL10n.T("launch_t"), SetupL10n.T("launch_s"), true);
                return stack;
            }

            private ToggleButton AddSwitchRow(StackPanel parent, string label, string sub, bool checkedByDefault)
            {
                var row = new Grid { Margin = new Thickness(0, 4, 0, 8) };
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                row.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

                var txt = new StackPanel { VerticalAlignment = VerticalAlignment.Center };
                txt.Children.Add(new TextBlock
                {
                    Text = label,
                    FontFamily = _font,
                    FontSize = 12.5,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = Brushes.White
                });
                txt.Children.Add(new TextBlock
                {
                    Text = sub,
                    FontFamily = _font,
                    FontSize = 11,
                    Foreground = new SolidColorBrush(Color.FromArgb(138, 255, 255, 255))
                });
                Grid.SetColumn(txt, 0);
                row.Children.Add(txt);

                var sw = CreateIosSwitch(checkedByDefault);
                Grid.SetColumn(sw, 1);
                row.Children.Add(sw);
                parent.Children.Add(row);
                return sw;
            }

            private UIElement BuildProgressView()
            {
                var stack = new StackPanel { VerticalAlignment = VerticalAlignment.Center };

                var stageRow = new StackPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 0, 0, 18) };
                string[] labels = _uninstallMode
                    ? new[] { SetupL10n.T("u0"), SetupL10n.T("u1"), SetupL10n.T("u2"), SetupL10n.T("u3") }
                    : new[] { SetupL10n.T("p0"), SetupL10n.T("p1"), SetupL10n.T("p2"), SetupL10n.T("p3") };
                _stagePills = new Border[4];
                for (int i = 0; i < 4; i++)
                {
                    var pill = new Border
                    {
                        Margin = new Thickness(0, 0, 8, 0),
                        Padding = new Thickness(10, 4, 10, 4),
                        CornerRadius = new CornerRadius(11),
                        Background = new SolidColorBrush(Color.FromArgb(20, 255, 255, 255)),
                        BorderBrush = new SolidColorBrush(Color.FromArgb(30, 255, 255, 255)),
                        BorderThickness = new Thickness(1),
                        Child = new TextBlock
                        {
                            Text = labels[i],
                            FontFamily = _font,
                            FontSize = 11,
                            FontWeight = FontWeights.SemiBold,
                            Foreground = new SolidColorBrush(Color.FromArgb(150, 255, 255, 255))
                        }
                    };
                    _stagePills[i] = pill;
                    stageRow.Children.Add(pill);
                }
                stack.Children.Add(stageRow);

                var topRow = new Grid { Margin = new Thickness(0, 0, 0, 10) };
                topRow.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
                topRow.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

                _statusTitle = new TextBlock
                {
                    Text = SetupL10n.T("prep"),
                    FontFamily = _font,
                    FontSize = 16,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = Brushes.White
                };
                Grid.SetColumn(_statusTitle, 0);
                topRow.Children.Add(_statusTitle);

                _percentLabel = new TextBlock
                {
                    Text = "0%",
                    FontFamily = _font,
                    FontSize = 15,
                    FontWeight = FontWeights.Bold,
                    Foreground = new SolidColorBrush(Color.FromRgb(186, 206, 255))
                };
                Grid.SetColumn(_percentLabel, 1);
                topRow.Children.Add(_percentLabel);
                stack.Children.Add(topRow);

                _progressHost = new Grid { Height = 8, ClipToBounds = true };
                _progressHost.Children.Add(new Border
                {
                    CornerRadius = new CornerRadius(4),
                    Background = new SolidColorBrush(Color.FromArgb(36, 255, 255, 255))
                });
                _progressFill = new Border
                {
                    CornerRadius = new CornerRadius(4),
                    HorizontalAlignment = HorizontalAlignment.Left,
                    Width = 0,
                    Background = new LinearGradientBrush(
                        Color.FromRgb(92, 128, 255),
                        Color.FromRgb(255, 255, 255),
                        new Point(0, 0.5),
                        new Point(1, 0.5))
                };
                _progressHost.Children.Add(_progressFill);
                stack.Children.Add(_progressHost);

                _statusDetail = new TextBlock
                {
                    Text = SetupL10n.T("chk_cache"),
                    FontFamily = _font,
                    FontSize = 12,
                    Foreground = new SolidColorBrush(Color.FromArgb(155, 255, 255, 255)),
                    Margin = new Thickness(0, 10, 0, 0),
                    TextTrimming = TextTrimming.CharacterEllipsis
                };
                stack.Children.Add(_statusDetail);
                return stack;
            }

            private UIElement BuildFinishView()
            {
                var stack = new StackPanel
                {
                    VerticalAlignment = VerticalAlignment.Center,
                    HorizontalAlignment = HorizontalAlignment.Center
                };
                var badge = new Border
                {
                    Width = 54,
                    Height = 54,
                    CornerRadius = new CornerRadius(27),
                    HorizontalAlignment = HorizontalAlignment.Center,
                    Margin = new Thickness(0, 0, 0, 14),
                    Background = new LinearGradientBrush(
                        Color.FromRgb(92, 128, 255),
                        Color.FromRgb(46, 196, 182),
                        new Point(0, 0),
                        new Point(1, 1)),
                    Child = new TextBlock
                    {
                        Text = "✓",
                        FontSize = 26,
                        FontWeight = FontWeights.Bold,
                        Foreground = Brushes.White,
                        HorizontalAlignment = HorizontalAlignment.Center,
                        VerticalAlignment = VerticalAlignment.Center
                    }
                };
                stack.Children.Add(badge);

                stack.Children.Add(new TextBlock
                {
                    Text = _uninstallMode ? SetupL10n.T("uninst_title") : SetupL10n.T("ready_title"),
                    FontFamily = _font,
                    FontSize = 19,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = Brushes.White,
                    HorizontalAlignment = HorizontalAlignment.Center
                });

                _finishPathLabel = new TextBlock
                {
                    Text = _uninstallMode
                        ? SetupL10n.T("uninst_sub")
                        : SetupL10n.T("installed_into") + _selectedTargetDir,
                    FontFamily = _font,
                    FontSize = 12,
                    Foreground = new SolidColorBrush(Color.FromArgb(160, 255, 255, 255)),
                    Margin = new Thickness(0, 6, 0, 0),
                    HorizontalAlignment = HorizontalAlignment.Center,
                    TextTrimming = TextTrimming.CharacterEllipsis
                };
                stack.Children.Add(_finishPathLabel);
                return stack;
            }

            private void ShowPage(Page page)
            {
                _page = page;
                _welcomeView.Visibility = page == Page.Welcome ? Visibility.Visible : Visibility.Collapsed;
                _customizeView.Visibility = page == Page.Customize ? Visibility.Visible : Visibility.Collapsed;
                _progressView.Visibility = page == Page.Progress ? Visibility.Visible : Visibility.Collapsed;
                _finishView.Visibility = page == Page.Finish ? Visibility.Visible : Visibility.Collapsed;

                int idx = (int)page;
                for (int i = 0; i < _stepDots.Length; i++)
                {
                    _stepDots[i].Width = i == idx ? 22 : 10;
                    _stepDots[i].Background = i <= idx
                        ? new SolidColorBrush(Color.FromRgb(126, 154, 255))
                        : new SolidColorBrush(Color.FromArgb(40, 255, 255, 255));
                }

                switch (page)
                {
                    case Page.Welcome:
                        _leftBtn.Visibility = Visibility.Visible;
                        _leftBtn.Content = SetupL10n.T("customize");
                        _rightBtn.IsEnabled = true;
                        _rightBtn.Content = SetupL10n.T("express");
                        break;
                    case Page.Customize:
                        _leftBtn.Visibility = Visibility.Visible;
                        _leftBtn.Content = _uninstallMode ? SetupL10n.T("cancel") : SetupL10n.T("back");
                        _rightBtn.IsEnabled = true;
                        _rightBtn.Content = _uninstallMode ? SetupL10n.T("uninstall_now") : SetupL10n.T("install_now");
                        break;
                    case Page.Progress:
                        _leftBtn.Visibility = Visibility.Visible;
                        _leftBtn.Content = SetupL10n.T("cancel");
                        _rightBtn.IsEnabled = false;
                        _rightBtn.Content = _uninstallMode ? SetupL10n.T("removing") : SetupL10n.T("installing");
                        break;
                    case Page.Finish:
                        _leftBtn.Visibility = _uninstallMode ? Visibility.Collapsed : Visibility.Visible;
                        _leftBtn.Content = SetupL10n.T("close");
                        _rightBtn.IsEnabled = true;
                        _rightBtn.Content = _uninstallMode ? SetupL10n.T("done") : SetupL10n.T("launch_app");
                        if (!_uninstallMode && _finishPathLabel != null)
                            _finishPathLabel.Text = SetupL10n.T("installed_into") + _selectedTargetDir;
                        break;
                }
            }

            private void OnLeftClick()
            {
                if (_page == Page.Welcome)
                {
                    ShowPage(Page.Customize);
                }
                else if (_page == Page.Customize && !_uninstallMode)
                {
                    ShowPage(Page.Welcome);
                }
                else
                {
                    CancelOrClose();
                }
            }

            private void OnRightClick()
            {
                if (_page == Page.Welcome || _page == Page.Customize)
                {
                    if (_pathBox != null)
                        _selectedTargetDir = _pathBox.Text.Trim();
                    StartExecution();
                }
                else if (_page == Page.Finish)
                {
                    if (!_uninstallMode && !string.IsNullOrEmpty(_core.InstalledExePath) && File.Exists(_core.InstalledExePath))
                    {
                        try
                        {
                            Process.Start(new ProcessStartInfo
                            {
                                FileName = _core.InstalledExePath,
                                WorkingDirectory = System.IO.Path.GetDirectoryName(_core.InstalledExePath),
                                UseShellExecute = true
                            });
                        }
                        catch { }
                    }
                    _exitCodeResult = 0;
                    Close();
                }
            }

            private void CancelOrClose()
            {
                if (_busy)
                {
                    if (_cts != null) _cts.Cancel();
                }
                else
                {
                    if (_page != Page.Finish) _exitCodeResult = 2; // User exit
                    Close();
                }
            }

            private async void StartExecution()
            {
                if (_busy) return;
                _busy = true;
                _cts = new CancellationTokenSource();
                ShowPage(Page.Progress);

                bool desktop = _desktopToggle == null || _desktopToggle.IsChecked == true;
                bool start = _startMenuToggle == null || _startMenuToggle.IsChecked == true;
                bool autoLaunch = _launchToggle != null && _launchToggle.IsChecked == true;
                string targetDir = string.IsNullOrWhiteSpace(_selectedTargetDir)
                    ? System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "VetroWave")
                    : _selectedTargetDir;
                _selectedTargetDir = targetDir;

                try
                {
                    if (_uninstallMode)
                    {
                        await Task.Run(() => _core.RunUninstall(UpdateProgressUi));
                    }
                    else
                    {
                        await Task.Run(() => _core.RunInstall(targetDir, desktop, start, _cts.Token, UpdateProgressUi));
                    }

                    ShowPage(Page.Finish);
                    _exitCodeResult = 0;

                    if (!_uninstallMode && autoLaunch && !_verifyOnly &&
                        !string.IsNullOrEmpty(_core.InstalledExePath) && File.Exists(_core.InstalledExePath))
                    {
                        // Auto-launch cleanly only when user didn't pick Express or checked Launch
                        if (_page == Page.Finish && _rightBtn != null)
                            _rightBtn.Focus();
                    }
                }
                catch (OperationCanceledException)
                {
                    _exitCodeResult = 2;
                    UpdateProgressUi(0, "Setup cancelled", "No changes were kept.", 0);
                    _rightBtn.IsEnabled = true;
                    _rightBtn.Content = "Retry";
                }
                catch (Exception ex)
                {
                    _exitCodeResult = 1;
                    UpdateProgressUi(0, "Setup encountered an issue", ex.Message, 0);
                    _rightBtn.IsEnabled = true;
                    _rightBtn.Content = "Retry";
                }
                finally
                {
                    _busy = false;
                }
            }

            private void UpdateProgressUi(double fraction, string title, string detail, int activeStage)
            {
                Dispatcher.InvokeAsync(() =>
                {
                    double clamped = Math.Max(0.0, Math.Min(1.0, fraction));
                    double hostW = _progressHost.ActualWidth > 0 ? _progressHost.ActualWidth : 490;
                    _progressFill.Width = hostW * clamped;
                    _statusTitle.Text = title;
                    _statusDetail.Text = detail;
                    _percentLabel.Text = ((int)Math.Round(clamped * 100)) + "%";

                    for (int i = 0; i < _stagePills.Length; i++)
                    {
                        bool active = i == activeStage;
                        bool passed = i < activeStage;
                        _stagePills[i].Background = active
                            ? new SolidColorBrush(Color.FromArgb(62, 107, 138, 255))
                            : passed
                                ? new SolidColorBrush(Color.FromArgb(34, 46, 196, 182))
                                : new SolidColorBrush(Color.FromArgb(16, 255, 255, 255));
                        _stagePills[i].BorderBrush = active
                            ? new SolidColorBrush(Color.FromArgb(145, 126, 160, 255))
                            : new SolidColorBrush(Color.FromArgb(26, 255, 255, 255));
                        var tb = _stagePills[i].Child as TextBlock;
                        if (tb != null)
                        {
                            tb.Foreground = (active || passed)
                                ? Brushes.White
                                : new SolidColorBrush(Color.FromArgb(128, 255, 255, 255));
                        }
                    }
                });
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

            private TextBox CreateRoundedTextBox(string initial)
            {
                var box = new TextBox
                {
                    Text = initial,
                    FontFamily = _font,
                    FontSize = 12.2,
                    Foreground = Brushes.White,
                    CaretBrush = Brushes.White,
                    Background = new SolidColorBrush(Color.FromArgb(52, 0, 0, 0)),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(44, 255, 255, 255)),
                    BorderThickness = new Thickness(1),
                    Padding = new Thickness(11, 7, 11, 7),
                    VerticalContentAlignment = VerticalAlignment.Center
                };
                var tpl = new ControlTemplate(typeof(TextBox));
                var bd = new FrameworkElementFactory(typeof(Border));
                bd.SetValue(Border.CornerRadiusProperty, new CornerRadius(10));
                bd.SetValue(Border.BackgroundProperty, new TemplateBindingExtension(TextBox.BackgroundProperty));
                bd.SetValue(Border.BorderBrushProperty, new TemplateBindingExtension(TextBox.BorderBrushProperty));
                bd.SetValue(Border.BorderThicknessProperty, new TemplateBindingExtension(TextBox.BorderThicknessProperty));
                var sv = new FrameworkElementFactory(typeof(ScrollViewer));
                sv.Name = "PART_ContentHost";
                bd.AppendChild(sv);
                tpl.VisualTree = bd;
                box.Template = tpl;
                return box;
            }

            private static ToggleButton CreateIosSwitch(bool isChecked)
            {
                var sw = new ToggleButton
                {
                    IsChecked = isChecked,
                    Width = 44,
                    Height = 24,
                    Cursor = Cursors.Hand
                };
                sw.Checked += (_, __) => ApplySwitchVisual(sw);
                sw.Unchecked += (_, __) => ApplySwitchVisual(sw);
                sw.Loaded += (_, __) => ApplySwitchVisual(sw);
                return sw;
            }

            private static void ApplySwitchVisual(ToggleButton sw)
            {
                bool on = sw.IsChecked == true;
                var track = new Border
                {
                    Width = 44,
                    Height = 24,
                    CornerRadius = new CornerRadius(12),
                    Background = on
                        ? new SolidColorBrush(Color.FromRgb(107, 138, 255))
                        : new SolidColorBrush(Color.FromArgb(46, 255, 255, 255)),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(52, 255, 255, 255)),
                    BorderThickness = new Thickness(1),
                    Padding = new Thickness(2)
                };
                var knob = new Border
                {
                    Width = 18,
                    Height = 18,
                    CornerRadius = new CornerRadius(9),
                    Background = Brushes.White,
                    HorizontalAlignment = on ? HorizontalAlignment.Right : HorizontalAlignment.Left
                };
                track.Child = knob;
                var tpl = new ControlTemplate(typeof(ToggleButton));
                var host = new FrameworkElementFactory(typeof(ContentPresenter));
                tpl.VisualTree = host;
                sw.Template = tpl;
                sw.Content = track;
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
                    FontSize = 11.5,
                    Cursor = Cursors.Hand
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

            private Button CreatePillButton(string text, bool primary, Action onClick)
            {
                var btn = new Button
                {
                    Content = text,
                    Padding = new Thickness(18, 8, 18, 8),
                    FontFamily = _font,
                    FontSize = 12.5,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = primary ? new SolidColorBrush(Color.FromRgb(12, 13, 18)) : Brushes.White,
                    Background = primary
                        ? Brushes.White
                        : new SolidColorBrush(Color.FromArgb(28, 255, 255, 255)),
                    BorderBrush = new SolidColorBrush(Color.FromArgb(44, 255, 255, 255)),
                    BorderThickness = new Thickness(1),
                    Cursor = Cursors.Hand
                };
                var tpl = new ControlTemplate(typeof(Button));
                var bd = new FrameworkElementFactory(typeof(Border));
                bd.SetValue(Border.CornerRadiusProperty, new CornerRadius(16));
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
        }
    }
}
