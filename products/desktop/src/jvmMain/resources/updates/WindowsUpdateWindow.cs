using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using System.Windows.Forms;

namespace KNet
{
    // Runs in Windows PowerShell outside the installation being replaced.
    public sealed class WindowsUpdateWindow : Form
    {
        private const string UpgradeCode = "{6B9CA9A8-D3D6-4B4A-9BE5-1D1C3B4E9F20}";
        private const uint NoInstallerUi = 2;
        private const uint ElevationPromptOnly = 0x200;
        private const uint ProgressMessage = 0x0A000000;
        private const uint ActionDataMessage = 0x09000000;
        private const uint ProgressMessages = (1 << 10) | (1 << 9);
        private const uint DarkCaption = 20;
        private const uint CaptionColor = 35;
        private const uint CaptionTextColor = 36;

        private readonly int parentId;
        private readonly string package, hash, version, launcher, receipt;
        private readonly Color surface = ThemeColor("SURFACE", 0x111827);
        private readonly Color border = ThemeColor("BORDER", 0x1F2937);
        private readonly Color secondary = ThemeColor("SECONDARY", 0x9CA3AF);
        private readonly Color accent = ThemeColor("ACCENT", 0x3B82F6);
        private readonly Label status, detail, percentLabel;
        private readonly UpdateProgressBar progress;
        private readonly Button primaryButton, secondaryButton;
        private Icon launcherIcon;
        private Bitmap logo;
        private bool working = true;

        private WindowsUpdateWindow(int parentId, string package, string hash, string version, string launcher, string receipt)
        {
            this.parentId = parentId;
            this.package = package;
            this.hash = hash;
            this.version = version;
            this.launcher = launcher;
            this.receipt = receipt;

            Text = "KNet Update";
            Font = new Font("Segoe UI", 10);
            AutoScaleMode = AutoScaleMode.Dpi;
            BackColor = ThemeColor("BACKGROUND", 0x0B1016);
            ForeColor = ThemeColor("TEXT", 0xE5E7EB);
            ClientSize = new Size(464, 232);
            FormBorderStyle = FormBorderStyle.FixedDialog;
            MaximizeBox = false;
            MinimizeBox = false;
            StartPosition = FormStartPosition.CenterScreen;

            LoadLauncherIcon();
            var branding = new PictureBox {
                Bounds = new Rectangle(22, 21, 38, 38),
                Image = logo,
                SizeMode = PictureBoxSizeMode.Zoom,
                BackColor = surface,
                Visible = logo != null
            };
            int headingLeft = logo == null ? 22 : 72;
            var heading = new Label {
                Text = "Updating KNet", Font = new Font(Font.FontFamily, 14, FontStyle.Bold),
                Bounds = new Rectangle(headingLeft, 15, 442 - headingLeft, 28)
            };
            var fromVersion = Environment.GetEnvironmentVariable("KNET_UPDATE_FROM_VERSION");
            var versionLabel = new Label {
                Text = String.IsNullOrWhiteSpace(fromVersion) ? version : fromVersion + "  →  " + version,
                Bounds = new Rectangle(headingLeft, 44, 442 - headingLeft, 23),
                ForeColor = secondary
            };

            var card = new Panel { Bounds = new Rectangle(22, 82, 420, 99), BackColor = surface };
            card.Paint += (sender, e) => {
                using (var outline = new Pen(border))
                    e.Graphics.DrawRectangle(outline, 0, 0, card.ClientSize.Width - 1, card.ClientSize.Height - 1);
            };
            status = new Label {
                Text = "Waiting for KNet to close…", Font = new Font(Font, FontStyle.Bold),
                Bounds = new Rectangle(13, 13, 390, 23)
            };
            percentLabel = new Label {
                Bounds = new Rectangle(346, 13, 57, 23), ForeColor = accent,
                TextAlign = ContentAlignment.MiddleRight
            };
            progress = new UpdateProgressBar(accent, border) { Bounds = new Rectangle(15, 44, 390, 7) };
            detail = new Label {
                Text = "KNet will reopen when installation finishes.", ForeColor = secondary,
                Bounds = new Rectangle(13, 62, 392, 28)
            };
            card.Controls.AddRange(new Control[] { percentLabel, status, progress, detail });
            primaryButton = CreateAction(new Rectangle(304, 192, 138, 32), accent, BackColor);
            secondaryButton = CreateAction(new Rectangle(180, 192, 116, 32), surface, ForeColor);
            secondaryButton.FlatAppearance.BorderColor = border;
            secondaryButton.FlatAppearance.BorderSize = 1;
            Controls.AddRange(new Control[] { branding, heading, versionLabel, card, secondaryButton, primaryButton });
        }

        /// <summary>Hosts the updater until it starts KNet or the user closes the result.</summary>
        public static void Run(int parentId, string package, string hash, string version, string launcher, string receipt)
        {
            Application.EnableVisualStyles();
            using (var window = new WindowsUpdateWindow(parentId, package, hash, version, launcher, receipt))
                Application.Run(window);
        }

        protected override void OnLoad(EventArgs e)
        {
            base.OnLoad(e);
            int dark = 1;
            int background = ColorTranslator.ToWin32(BackColor);
            int text = ColorTranslator.ToWin32(ForeColor);
            DwmSetWindowAttribute(Handle, DarkCaption, ref dark, sizeof(int));
            DwmSetWindowAttribute(Handle, CaptionColor, ref background, sizeof(int));
            DwmSetWindowAttribute(Handle, CaptionTextColor, ref text, sizeof(int));
            PositionOverParent();
        }

        protected override void OnShown(EventArgs e)
        {
            base.OnShown(e);
            var owner = Handle;
            Console.WriteLine("KNet updater ready");
            Console.Out.Flush();
            new Thread(() => Install(owner)) { IsBackground = true }.Start();
        }

        protected override void OnFormClosing(FormClosingEventArgs e)
        {
            base.OnFormClosing(e);
            if (working && e.CloseReason == CloseReason.UserClosing) e.Cancel = true;
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                if (logo != null) logo.Dispose();
                if (launcherIcon != null) launcherIcon.Dispose();
            }
            base.Dispose(disposing);
        }

        private void LoadLauncherIcon()
        {
            try
            {
                launcherIcon = Icon.ExtractAssociatedIcon(launcher);
                if (launcherIcon == null) return;
                Icon = launcherIcon;
                logo = launcherIcon.ToBitmap();
            }
            catch (ArgumentException) { /* A missing launcher can still be reported in the updater. */ }
        }

        private void PositionOverParent()
        {
            IntPtr owner;
            try
            {
                using (var parent = Process.GetProcessById(parentId)) owner = parent.MainWindowHandle;
            }
            catch (ArgumentException) { return; }
            catch (InvalidOperationException) { return; }

            WindowRectangle parentBounds;
            if (owner == IntPtr.Zero || !GetWindowRect(owner, out parentBounds)) return;
            var area = Screen.FromHandle(owner).WorkingArea;
            int x = parentBounds.Left + (parentBounds.Right - parentBounds.Left - Width) / 2;
            int y = parentBounds.Top + (parentBounds.Bottom - parentBounds.Top - Height) / 2;
            StartPosition = FormStartPosition.Manual;
            Location = new Point(Math.Max(area.Left, Math.Min(x, area.Right - Width)),
                Math.Max(area.Top, Math.Min(y, area.Bottom - Height)));
        }

        private static Color ThemeColor(string token, int fallback)
        {
            int argb;
            return Int32.TryParse(Environment.GetEnvironmentVariable("KNET_UPDATE_COLOR_" + token), out argb)
                ? Color.FromArgb(argb) : Color.FromArgb(unchecked((int)0xFF000000) | fallback);
        }

        private static Button CreateAction(Rectangle bounds, Color background, Color text)
        {
            var button = new Button {
                Bounds = bounds, BackColor = background, ForeColor = text,
                FlatStyle = FlatStyle.Flat, UseVisualStyleBackColor = false, Visible = false
            };
            button.FlatAppearance.BorderSize = 0;
            return button;
        }

        private void Install(IntPtr owner)
        {
            bool parentClosed = false;
            int result = -1;
            string alreadyInstalled = null;
            try
            {
                parentClosed = WaitForParentExit();
                if (!parentClosed)
                {
                    ShowResult("KNet is still running", "Close this window and try the update again.", -1);
                    return;
                }

                // An unpacked copy can be older than the MSI already registered on the same machine.
                alreadyInstalled = FindInstalledVersion();
                if (alreadyInstalled != null) result = 0;
                else
                {
                    Report("Verifying the installer…", -1);
                    // Keep the checked bytes locked against modification until Windows Installer finishes reading them.
                    using (var file = File.Open(package, FileMode.Open, FileAccess.Read, FileShare.Read))
                    using (var sha = SHA256.Create())
                    {
                        string actual = BitConverter.ToString(sha.ComputeHash(file)).Replace("-", "");
                        if (!String.Equals(actual, hash, StringComparison.OrdinalIgnoreCase))
                            throw new IOException("The update file changed after download.");
                        Report("Installing update…", -1);
                        result = InstallMsi(owner);
                    }
                    // The target can be installed between the registration check and the MSI transaction.
                    if (result == 1638)
                    {
                        alreadyInstalled = FindInstalledVersion();
                        if (alreadyInstalled != null) result = 0;
                    }
                }
            }
            catch (Exception)
            {
                result = -1;
            }
            finally
            {
                if (parentClosed)
                {
                    try { File.WriteAllText(receipt, result.ToString()); } catch (IOException) { } catch (UnauthorizedAccessException) { }
                }
                try
                {
                    File.Delete(package);
                    Directory.Delete(Path.GetDirectoryName(package));
                }
                catch (IOException) { }
                catch (UnauthorizedAccessException) { }
            }

            if (alreadyInstalled != null)
                ShowResult("KNet " + version + " is already installed", "Open the installed copy to continue.", null, alreadyInstalled);
            else if (result == 0)
            {
                Report("Opening KNet…", 100);
                if (TryOpenLauncher(FindInstalledVersion())) Post(delegate { working = false; Close(); });
                else ShowResult("Update installed", "Open KNet from the Windows Start menu.", null);
            }
            else if (result == 3010 || result == 1641)
                ShowResult("Windows restart required", "Restart Windows to finish updating KNet.", result);
            else if (result == 1602 || result == 1223)
                ShowResult("Installation cancelled", "Open KNet to try again.", null);
            else if (result == 1618)
                ShowResult("Another installation is running", "When it finishes, open KNet and try again.", result);
            else if (result == 1638)
                ShowResult("KNet installation conflict", "Windows found a conflicting installation. Open KNet from the Start menu.", result);
            else
                ShowResult("Couldn’t install the update",
                    result < 0 ? "KNet couldn’t prepare the installer. Open KNet to try again."
                        : "Windows Installer couldn’t complete the update. Open KNet to try again.", result);
        }

        private bool WaitForParentExit()
        {
            Process parent;
            try { parent = Process.GetProcessById(parentId); }
            catch (ArgumentException) { return true; }
            using (parent) return parent.WaitForExit(90000);
        }

        private int InstallMsi(IntPtr owner)
        {
            var progressState = new InstallerProgress();
            int lastPercent = -2;
            InstallerCallback callback = delegate(IntPtr context, uint type, uint record)
            {
                uint message = type & 0xFF000000;
                if (record != 0 && (message == ProgressMessage || message == ActionDataMessage))
                {
                    int percent = message == ActionDataMessage
                        ? progressState.AdvanceAction()
                        : progressState.Apply(MsiRecordGetInteger(record, 1), MsiRecordGetInteger(record, 2),
                            MsiRecordGetInteger(record, 3), MsiRecordGetInteger(record, 4));
                    if (percent != lastPercent)
                    {
                        lastPercent = percent;
                        Report(percent < 0 ? "Windows Installer is working…" : "Installing update", percent);
                    }
                }
                // Windows Installer retains responsibility for installation and elevation.
                return 0;
            };
            MsiSetInternalUI(NoInstallerUi | ElevationPromptOnly, ref owner);
            IntPtr previous;
            int registration = MsiSetExternalUIRecord(callback, ProgressMessages, IntPtr.Zero, out previous);
            if (registration != 0) return registration;
            try { return MsiInstallProduct(package, "REBOOT=ReallySuppress"); }
            finally
            {
                MsiSetExternalUIRecord(null, 0, IntPtr.Zero, out previous);
                GC.KeepAlive(callback);
            }
        }

        private string FindInstalledVersion()
        {
            try
            {
                string match = null;
                var code = new StringBuilder(39);
                for (uint index = 0; index < 100 && MsiEnumRelatedProducts(UpgradeCode, 0, index, code) == 0; index++)
                {
                    var product = code.ToString();
                    if (MsiQueryProductState(product) != 5 || GetProductInfo(product, "VersionString") != version) continue;
                    var location = GetProductInfo(product, "InstallLocation");
                    if (String.IsNullOrWhiteSpace(location) || !Path.IsPathRooted(location)) continue;
                    var candidate = Path.Combine(location, "KNet.exe");
                    if (!File.Exists(candidate)) continue;
                    if (String.Equals(candidate, launcher, StringComparison.OrdinalIgnoreCase)) return candidate;
                    if (match == null) match = candidate;
                }
                return match;
            }
            catch (Exception) { return null; }
        }

        private static bool TryOpenLauncher(string path)
        {
            if (path == null) return false;
            try
            {
                using (var opened = Process.Start(new ProcessStartInfo(path) {
                    WorkingDirectory = Path.GetDirectoryName(path), UseShellExecute = false
                })) return opened != null;
            }
            catch (Exception) { return false; }
        }

        private static string GetProductInfo(string product, string property)
        {
            var value = new StringBuilder(32768);
            uint length = (uint)value.Capacity;
            return MsiGetProductInfo(product, property, value, ref length) == 0 ? value.ToString() : null;
        }

        private void Report(string text, int percent)
        {
            Post(delegate
            {
                status.Text = text;
                percentLabel.Text = percent < 0 ? "" : percent + "%";
                progress.SetProgress(percent);
                if (percent == 100) detail.Text = "Starting the installed version.";
            });
        }

        private void ShowResult(string heading, string message, int? code, string installedLauncher = null)
        {
            Post(delegate
            {
                working = false;
                status.Text = heading;
                percentLabel.Text = "";
                progress.Hide();
                detail.Height += detail.Top - progress.Top;
                detail.Top = progress.Top;
                detail.Text = message;
                primaryButton.Text = installedLauncher == null ? "Close" : "Open KNet";
                primaryButton.Click += delegate
                {
                    if (installedLauncher == null || TryOpenLauncher(installedLauncher)) Close();
                    else detail.Text = "KNet couldn’t start. Open it from the Windows Start menu.";
                };
                primaryButton.Show();
                AcceptButton = primaryButton;
                if (code.HasValue)
                {
                    secondaryButton.Text = "Copy details";
                    secondaryButton.Click += delegate
                    {
                        try
                        {
                            string reason = code < 0 ? "Updater preparation failed" : "Windows Installer code " + code;
                            Clipboard.SetText("KNet " + version + Environment.NewLine + heading + Environment.NewLine + reason);
                            secondaryButton.Text = "Copied";
                        }
                        catch (ExternalException) { secondaryButton.Text = "Copy failed"; }
                    };
                    secondaryButton.Show();
                }
            });
        }

        private void Post(Action update)
        {
            try { BeginInvoke(update); }
            catch (InvalidOperationException) { /* The window was disposed during Windows shutdown. */ }
        }

        [UnmanagedFunctionPointer(CallingConvention.Winapi)]
        private delegate int InstallerCallback(IntPtr context, uint type, uint record);

        [StructLayout(LayoutKind.Sequential)]
        private struct WindowRectangle { public int Left, Top, Right, Bottom; }

        [DllImport("user32.dll")] private static extern bool GetWindowRect(IntPtr window, out WindowRectangle rectangle);
        [DllImport("dwmapi.dll")] private static extern int DwmSetWindowAttribute(IntPtr window, uint attribute, ref int value, uint size);
        [DllImport("msi.dll")] private static extern uint MsiSetInternalUI(uint level, ref IntPtr owner);
        [DllImport("msi.dll")] private static extern int MsiSetExternalUIRecord(InstallerCallback callback, uint filter, IntPtr context, out IntPtr previous);
        [DllImport("msi.dll")] private static extern int MsiRecordGetInteger(uint record, uint field);
        [DllImport("msi.dll", CharSet = CharSet.Unicode)] private static extern int MsiInstallProduct(string package, string properties);
        [DllImport("msi.dll", CharSet = CharSet.Unicode)] private static extern int MsiEnumRelatedProducts(string upgrade, uint reserved, uint index, StringBuilder product);
        [DllImport("msi.dll", CharSet = CharSet.Unicode)] private static extern int MsiGetProductInfo(string product, string property, StringBuilder value, ref uint size);
        [DllImport("msi.dll", CharSet = CharSet.Unicode)] private static extern int MsiQueryProductState(string product);
    }

    // A compact bar uses the same accent in determinate and indeterminate stages.
    internal sealed class UpdateProgressBar : Control
    {
        private readonly Color fill, track;
        private readonly System.Windows.Forms.Timer animation;
        private int percent = -1;
        private int frame;

        internal UpdateProgressBar(Color fill, Color track)
        {
            this.fill = fill;
            this.track = track;
            AccessibleRole = AccessibleRole.ProgressBar;
            AccessibleName = "Update progress";
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint |
                ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
            animation = new System.Windows.Forms.Timer { Interval = 30 };
            animation.Tick += (sender, e) => {
                frame = (frame + 7) % Math.Max(1, Width + Width / 4);
                Invalidate();
            };
            SetProgress(-1);
        }

        internal void SetProgress(int value)
        {
            percent = value;
            AccessibleDescription = percent < 0 ? "In progress" : percent + "%";
            animation.Enabled = Visible && percent < 0;
            Invalidate();
        }

        protected override void OnVisibleChanged(EventArgs e)
        {
            base.OnVisibleChanged(e);
            if (animation != null) animation.Enabled = Visible && percent < 0;
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            e.Graphics.Clear(track);
            int segment = Width / 4;
            int start = percent < 0 ? frame - segment : 0;
            int length = percent < 0 ? segment : Width * percent / 100;
            using (var foreground = new SolidBrush(fill))
                e.Graphics.FillRectangle(foreground, start, 0, length, Height);
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing) animation.Dispose();
            base.Dispose(disposing);
        }
    }

    // The installer can reset its total or enter a phase without a useful percentage.
    internal sealed class InstallerProgress
    {
        private long total, completed;
        private int actionStep;
        private bool determinate;
        private bool totalResetAfterProgress;

        internal int Apply(int kind, int ticks, int directionOrEnabled, int phase)
        {
            switch (kind)
            {
                case 0:
                    // MSI can start a new phase after reaching the previous estimated total.
                    // Show activity for the remaining phases instead of jumping back to 0%.
                    totalResetAfterProgress |= determinate && completed > 0;
                    total = Math.Max(0, ticks);
                    completed = 0;
                    actionStep = 0;
                    determinate = !totalResetAfterProgress && directionOrEnabled == 0 && phase == 0;
                    break;
                case 1:
                    actionStep = directionOrEnabled == 1 ? Math.Max(0, ticks) : 0;
                    break;
                case 2:
                    completed += Math.Max(0, ticks);
                    break;
                case 3:
                    total += Math.Max(0, ticks);
                    break;
            }
            return Percent;
        }

        internal int AdvanceAction()
        {
            completed += actionStep;
            return Percent;
        }

        private int Percent
        {
            get { return determinate && total > 0 ? (int)Math.Min(99, completed * 100 / total) : -1; }
        }
    }
}
