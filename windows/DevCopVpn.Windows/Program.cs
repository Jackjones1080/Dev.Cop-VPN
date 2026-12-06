using System.Diagnostics;
using System.Drawing;
using System.Security.Principal;
using System.Text;

namespace DevCopVpn.Windows;

internal static class Program
{
    [STAThread]
    private static void Main()
    {
        ApplicationConfiguration.Initialize();
        Application.Run(new MainForm());
    }
}

internal sealed class MainForm : Form
{
    private readonly Label status = new() { AutoSize = true, Font = new Font("Segoe UI", 13, FontStyle.Bold), ForeColor = Color.DarkOrange, Text = "در حال بررسی وضعیت..." };
    private readonly Label detail = new() { AutoSize = true, MaximumSize = new Size(480, 0), Text = "برای اتصال، Cloudflare WARP باید روی ویندوز نصب باشد." };
    private readonly Button connect = new() { Text = "اتصال", Width = 145, Height = 48, BackColor = Color.FromArgb(30, 130, 90), ForeColor = Color.White, FlatStyle = FlatStyle.Flat };
    private readonly Button disconnect = new() { Text = "قطع اتصال", Width = 145, Height = 48, BackColor = Color.FromArgb(170, 65, 65), ForeColor = Color.White, FlatStyle = FlatStyle.Flat };
    private readonly Button refresh = new() { Text = "بررسی مجدد", Width = 145, Height = 38 };
    private readonly Button openWarp = new() { Text = "باز کردن Cloudflare WARP", Width = 300, Height = 38 };
    private readonly LinkLabel install = new() { AutoSize = true, Text = "دریافت نسخه رسمی Cloudflare WARP برای ویندوز" };
    private readonly TextBox log = new() { Multiline = true, ReadOnly = true, ScrollBars = ScrollBars.Vertical, Dock = DockStyle.Fill, BackColor = Color.FromArgb(247, 248, 250) };
    private string? cliPath;

    public MainForm()
    {
        Text = "Dev.Cop-VPN";
        MinimumSize = new Size(560, 520);
        Size = new Size(620, 620);
        StartPosition = FormStartPosition.CenterScreen;
        RightToLeft = RightToLeft.Yes;
        RightToLeftLayout = true;
        BackColor = Color.White;

        var root = new TableLayoutPanel { Dock = DockStyle.Fill, Padding = new Padding(24), ColumnCount = 1, RowCount = 7 };
        root.RowStyles.Add(new RowStyle(SizeType.AutoSize));
        root.RowStyles.Add(new RowStyle(SizeType.AutoSize));
        root.RowStyles.Add(new RowStyle(SizeType.AutoSize));
        root.RowStyles.Add(new RowStyle(SizeType.AutoSize));
        root.RowStyles.Add(new RowStyle(SizeType.AutoSize));
        root.RowStyles.Add(new RowStyle(SizeType.AutoSize));
        root.RowStyles.Add(new RowStyle(SizeType.Percent, 100));
        Controls.Add(root);

        var heading = new Label { Text = "Dev.Cop-VPN", AutoSize = true, Font = new Font("Segoe UI", 24, FontStyle.Bold), ForeColor = Color.FromArgb(35, 55, 85) };
        root.Controls.Add(heading);
        root.Controls.Add(new Label { Text = "کلاینت ویندوزی با استفاده از موتور رسمی Cloudflare WARP", AutoSize = true, ForeColor = Color.DimGray, Padding = new Padding(0, 0, 0, 18) });
        root.Controls.Add(status);
        root.Controls.Add(detail);

        var actions = new FlowLayoutPanel { AutoSize = true, FlowDirection = FlowDirection.LeftToRight, Padding = new Padding(0, 18, 0, 8), WrapContents = true };
        actions.Controls.Add(connect); actions.Controls.Add(disconnect); actions.Controls.Add(refresh);
        root.Controls.Add(actions);
        var links = new FlowLayoutPanel { AutoSize = true, FlowDirection = FlowDirection.LeftToRight, Padding = new Padding(0, 4, 0, 14) };
        links.Controls.Add(openWarp); links.Controls.Add(install);
        root.Controls.Add(links);
        root.Controls.Add(log);

        connect.Click += async (_, _) => await RunAction("connect");
        disconnect.Click += async (_, _) => await RunAction("disconnect");
        refresh.Click += async (_, _) => await RefreshStatus();
        openWarp.Click += (_, _) => OpenWarp();
        install.LinkClicked += (_, _) => Process.Start(new ProcessStartInfo("https://developers.cloudflare.com/warp-client/get-started/windows/") { UseShellExecute = true });
        Shown += async (_, _) => await RefreshStatus();
    }

    private string? FindCli()
    {
        var candidates = new[]
        {
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Cloudflare", "Cloudflare WARP", "warp-cli.exe"),
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Cloudflare", "Cloudflare WARP", "warp-cli.exe")
        };
        var direct = candidates.FirstOrDefault(File.Exists);
        if (direct is not null) return direct;
        var pathEntries = (Environment.GetEnvironmentVariable("PATH") ?? "").Split(Path.PathSeparator, StringSplitOptions.RemoveEmptyEntries);
        foreach (var entry in pathEntries)
        {
            var candidate = Path.Combine(entry.Trim('"'), "warp-cli.exe");
            if (File.Exists(candidate)) return candidate;
        }
        return null;
    }

    private async Task<(int Code, string Output)> Execute(string args)
    {
        cliPath = FindCli();
        if (cliPath is null) return (-1, "برنامه warp-cli پیدا نشد. ابتدا Cloudflare WARP رسمی را نصب کنید.");
        var psi = new ProcessStartInfo(cliPath, args) { UseShellExecute = false, CreateNoWindow = true, RedirectStandardOutput = true, RedirectStandardError = true };
        using var process = new Process { StartInfo = psi };
        var output = new StringBuilder();
        process.Start();
        var stdout = process.StandardOutput.ReadToEndAsync();
        var stderr = process.StandardError.ReadToEndAsync();
        await process.WaitForExitAsync();
        output.Append(await stdout);
        output.Append(await stderr);
        return (process.ExitCode, output.ToString().Trim());
    }

    private async Task RunAction(string command)
    {
        SetBusy(true);
        try
        {
            var result = await Execute(command);
            AddLog("$ warp-cli " + command + Environment.NewLine + result.Output);
            if (result.Code != 0) MessageBox.Show(this, result.Output, "خطا در اجرای فرمان", MessageBoxButtons.OK, MessageBoxIcon.Warning);
            await RefreshStatus();
        }
        catch (Exception ex) { MessageBox.Show(this, ex.Message, "خطا"); }
        finally { SetBusy(false); }
    }

    private async Task RefreshStatus()
    {
        SetBusy(true);
        try
        {
            if (FindCli() is null)
            {
                status.Text = "WARP نصب نیست";
                status.ForeColor = Color.DarkOrange;
                detail.Text = "برای کارکرد VPN، ابتدا نسخه رسمی Cloudflare WARP را نصب کنید. سپس این برنامه می‌تواند اتصال را کنترل کند.";
                connect.Enabled = disconnect.Enabled = false;
                AddLog("warp-cli یافت نشد.");
                return;
            }
            connect.Enabled = disconnect.Enabled = true;
            var result = await Execute("status");
            AddLog("$ warp-cli status" + Environment.NewLine + result.Output);
            var text = result.Output.ToLowerInvariant();
            if (text.Contains("disconnected"))
            {
                status.Text = "قطع";
                status.ForeColor = Color.Firebrick;
                detail.Text = "تونل WARP در حال حاضر قطع است.";
            }
            else if (text.Contains("connected"))
            {
                status.Text = "متصل";
                status.ForeColor = Color.ForestGreen;
                detail.Text = "وضعیت اتصال از ابزار رسمی Cloudflare دریافت شد.";
            }
            else
            {
                status.Text = "قطع";
                status.ForeColor = Color.Firebrick;
                detail.Text = "برای برقراری تونل روی اتصال بزنید. ممکن است اولین بار لازم باشد ثبت‌نام/راه‌اندازی WARP را در برنامه رسمی کامل کنید.";
            }
        }
        catch (Exception ex) { status.Text = "وضعیت نامشخص"; detail.Text = ex.Message; }
        finally { SetBusy(false); }
    }

    private void SetBusy(bool busy)
    {
        connect.Enabled = disconnect.Enabled = refresh.Enabled = !busy;
        Cursor = busy ? Cursors.WaitCursor : Cursors.Default;
    }

    private void AddLog(string message)
    {
        log.AppendText($"[{DateTime.Now:HH:mm:ss}] {message}{Environment.NewLine}{Environment.NewLine}");
    }

    private void OpenWarp()
    {
        var path = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Cloudflare", "Cloudflare WARP", "Cloudflare WARP.exe");
        if (File.Exists(path)) Process.Start(new ProcessStartInfo(path) { UseShellExecute = true });
        else Process.Start(new ProcessStartInfo("https://developers.cloudflare.com/warp-client/get-started/windows/") { UseShellExecute = true });
    }
}
