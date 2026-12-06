using System.Diagnostics;
using System.Net;
using System.Net.NetworkInformation;
using System.Text.Json;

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
    private readonly Label status = new() { AutoSize = true, Font = new Font("Segoe UI", 14, FontStyle.Bold), ForeColor = Color.DarkOrange, Text = "آماده اتصال" };
    private readonly Label detail = new() { AutoSize = true, MaximumSize = new Size(490, 0), Text = "موتور مستقل MASQUE با تونل Wintun؛ برای اتصال اول باید ثبت‌نام انجام شود." };
    private readonly Button register = new() { Text = "ثبت‌نام اولیه", Width = 140, Height = 42 };
    private readonly Button connect = new() { Text = "اتصال VPN", Width = 140, Height = 48, BackColor = Color.FromArgb(30, 130, 90), ForeColor = Color.White, FlatStyle = FlatStyle.Flat };
    private readonly Button disconnect = new() { Text = "قطع اتصال", Width = 140, Height = 48, BackColor = Color.FromArgb(170, 65, 65), ForeColor = Color.White, FlatStyle = FlatStyle.Flat };
    private readonly TextBox log = new() { Multiline = true, ReadOnly = true, ScrollBars = ScrollBars.Vertical, Dock = DockStyle.Fill, BackColor = Color.FromArgb(247, 248, 250) };
    private Process? tunnel;
    private string? endpoint4;
    private string? endpoint6;
    private string? tunnelGateway4;
    private string? tunnelGateway6;
    private int tunnelIndex = -1;
    private int tunnelIndex6 = -1;
    private int physicalIndex4 = -1;
    private int physicalIndex6 = -1;
    private string? physicalGateway4;
    private string? physicalGateway6;
    private bool connected;
    private bool closing;

    private string BaseDir => AppContext.BaseDirectory;
    private string Engine => Path.Combine(BaseDir, "usque.exe");
    private string Config => Path.Combine(BaseDir, "config.json");

    public MainForm()
    {
        Text = "Dev.Cop-VPN";
        MinimumSize = new Size(560, 500);
        Size = new Size(640, 590);
        StartPosition = FormStartPosition.CenterScreen;
        RightToLeft = RightToLeft.Yes;
        RightToLeftLayout = true;
        BackColor = Color.White;

        var root = new TableLayoutPanel { Dock = DockStyle.Fill, Padding = new Padding(24), ColumnCount = 1, RowCount = 5 };
        root.RowStyles.Add(new RowStyle(SizeType.AutoSize));
        root.RowStyles.Add(new RowStyle(SizeType.AutoSize));
        root.RowStyles.Add(new RowStyle(SizeType.AutoSize));
        root.RowStyles.Add(new RowStyle(SizeType.AutoSize));
        root.RowStyles.Add(new RowStyle(SizeType.Percent, 100));
        Controls.Add(root);
        root.Controls.Add(new Label { Text = "Dev.Cop-VPN", AutoSize = true, Font = new Font("Segoe UI", 25, FontStyle.Bold), ForeColor = Color.FromArgb(35, 55, 85) });
        root.Controls.Add(new Label { Text = "Windows • Cloudflare MASQUE • HTTP/3 / HTTP/2 • Wintun", AutoSize = true, ForeColor = Color.DimGray, Padding = new Padding(0, 0, 0, 16) });
        root.Controls.Add(status);
        root.Controls.Add(detail);
        var actions = new FlowLayoutPanel { AutoSize = true, FlowDirection = FlowDirection.LeftToRight, Padding = new Padding(0, 16, 0, 12), WrapContents = true };
        actions.Controls.Add(register); actions.Controls.Add(connect); actions.Controls.Add(disconnect);
        root.Controls.Add(actions);
        root.Controls.Add(log);

        register.Click += async (_, _) => await RegisterAsync();
        connect.Click += async (_, _) => await ConnectAsync();
        disconnect.Click += async (_, _) => await DisconnectAsync();
        Shown += (_, _) => RefreshState();
        FormClosing += async (_, e) =>
        {
            if (closing) return;
            e.Cancel = true;
            closing = true;
            await DisconnectAsync();
            BeginInvoke(new Action(Close));
        };
    }

    private void RefreshState()
    {
        var ready = File.Exists(Engine) && File.Exists(Path.Combine(BaseDir, "wintun.dll"));
        var registered = File.Exists(Config);
        detail.Text = !ready ? "فایل موتور یا Wintun پیدا نشد. بسته نصب ناقص است."
            : registered ? "حساب MASQUE ثبت شده است. برای ایجاد تونل اتصال را بزن."
            : "برای شروع، ثبت‌نام اولیه را انجام بده.";
        register.Enabled = ready && !registered && !connected;
        connect.Enabled = ready && registered && !connected;
        disconnect.Enabled = connected;
    }

    private void SetStatus(string text, Color color, string? info = null)
    {
        status.Text = text; status.ForeColor = color;
        if (info != null) detail.Text = info;
        RefreshState();
    }

    private void AddLog(string line)
    {
        if (InvokeRequired) { BeginInvoke(() => AddLog(line)); return; }
        log.AppendText($"[{DateTime.Now:HH:mm:ss}] {line}{Environment.NewLine}");
    }

    private async Task<(int ExitCode, string Output)> RunEngineAsync(string args, int timeoutSeconds = 180)
    {
        var psi = new ProcessStartInfo(Engine, args) { WorkingDirectory = BaseDir, UseShellExecute = false, CreateNoWindow = true, RedirectStandardOutput = true, RedirectStandardError = true };
        using var p = new Process { StartInfo = psi };
        var output = new System.Text.StringBuilder();
        p.OutputDataReceived += (_, e) => { if (e.Data != null) AddLog(e.Data); };
        p.ErrorDataReceived += (_, e) => { if (e.Data != null) AddLog(e.Data); };
        p.Start(); p.BeginOutputReadLine(); p.BeginErrorReadLine();
        using var cts = new CancellationTokenSource(TimeSpan.FromSeconds(timeoutSeconds));
        try { await p.WaitForExitAsync(cts.Token); }
        catch (OperationCanceledException) { try { p.Kill(true); } catch { } return (-1, "مهلت اجرای موتور تمام شد."); }
        return (p.ExitCode, output.ToString());
    }

    private async Task RegisterAsync()
    {
        if (!File.Exists(Engine)) { MessageBox.Show(this, "موتور usque پیدا نشد."); return; }
        register.Enabled = false;
        SetStatus("در حال ثبت‌نام...", Color.DarkOrange, "در حال ساخت حساب و کلید دستگاه در سرویس Cloudflare.");
        var result = await RunEngineAsync("register", 240);
        if (result.ExitCode == 0 && File.Exists(Config))
        {
            SetStatus("ثبت‌نام انجام شد", Color.SeaGreen, "حساب ثبت شد. حالا می‌توانی اتصال VPN را شروع کنی.");
            MessageBox.Show(this, "ثبت‌نام با موفقیت انجام شد.", "Dev.Cop-VPN");
        }
        else SetStatus("ثبت‌نام ناموفق بود", Color.Firebrick, "اتصال اینترنت یا محدودیت ثبت‌نام سرویس را بررسی کن.");
        RefreshState();
    }

    private async Task ConnectAsync()
    {
        if (connected || !File.Exists(Config)) return;
        try
        {
            var cfg = JsonDocument.Parse(await File.ReadAllTextAsync(Config)).RootElement;
            endpoint4 = GetString(cfg, "endpoint_v4");
            endpoint6 = GetString(cfg, "endpoint_v6");
            if (endpoint4 == null && endpoint6 == null) throw new InvalidOperationException("آدرس سرور در config.json وجود ندارد.");
            if (endpoint4 != null && (!IPAddress.TryParse(endpoint4, out var parsed4) || parsed4.AddressFamily != System.Net.Sockets.AddressFamily.InterNetwork))
                throw new InvalidOperationException("آدرس IPv4 سرور در config.json معتبر نیست.");
            if (endpoint6 != null && (!IPAddress.TryParse(endpoint6, out var parsed6) || parsed6.AddressFamily != System.Net.Sockets.AddressFamily.InterNetworkV6))
                throw new InvalidOperationException("آدرس IPv6 سرور در config.json معتبر نیست.");

            var physical = NetworkInterface.GetAllNetworkInterfaces()
                .Where(n => n.OperationalStatus == OperationalStatus.Up && n.NetworkInterfaceType != NetworkInterfaceType.Loopback && !n.Name.Contains("usque", StringComparison.OrdinalIgnoreCase))
                .Select(n => new { Adapter = n, Props = n.GetIPProperties() })
                .Select(x => new { x.Adapter, IPv4 = x.Props.GatewayAddresses.FirstOrDefault(g => g.Address.AddressFamily == System.Net.Sockets.AddressFamily.InterNetwork)?.Address, IPv6 = x.Props.GatewayAddresses.FirstOrDefault(g => g.Address.AddressFamily == System.Net.Sockets.AddressFamily.InterNetworkV6 && !g.Address.IsIPv6LinkLocal)?.Address })
                .FirstOrDefault(x => x.IPv4 != null || x.IPv6 != null);
            if (physical == null) throw new InvalidOperationException("درگاه اینترنت اصلی پیدا نشد.");
            if (physical.IPv4 != null) { physicalGateway4 = physical.IPv4.ToString(); physicalIndex4 = physical.Adapter.GetIPProperties().GetIPv4Properties()?.Index ?? -1; }
            if (physical.IPv6 != null) { physicalGateway6 = physical.IPv6.ToString(); physicalIndex6 = physical.Adapter.GetIPProperties().GetIPv6Properties()?.Index ?? -1; }

            SetStatus("در حال ایجاد تونل...", Color.DarkOrange, "در حال راه‌اندازی موتور MASQUE و رابط Wintun.");
            tunnel = new Process { StartInfo = new ProcessStartInfo(Engine, "nativetun") { WorkingDirectory = BaseDir, UseShellExecute = false, CreateNoWindow = true, RedirectStandardOutput = true, RedirectStandardError = true } };
            tunnel.OutputDataReceived += (_, e) => { if (e.Data != null) AddLog(e.Data); };
            tunnel.ErrorDataReceived += (_, e) => { if (e.Data != null) AddLog(e.Data); };
            tunnel.Start(); tunnel.BeginOutputReadLine(); tunnel.BeginErrorReadLine();

            NetworkInterface? tun = null;
            for (var i = 0; i < 40 && tunnel is { HasExited: false }; i++)
            {
                tun = NetworkInterface.GetAllNetworkInterfaces().FirstOrDefault(n => n.OperationalStatus == OperationalStatus.Up && n.Name.Contains("usque", StringComparison.OrdinalIgnoreCase));
                if (tun != null) break;
                await Task.Delay(500);
            }
            if (tun == null) throw new InvalidOperationException("رابط Wintun ایجاد نشد. خروجی موتور را در گزارش ببین.");
            tunnelIndex = tun.GetIPProperties().GetIPv4Properties()?.Index ?? -1;
            tunnelIndex6 = tun.GetIPProperties().GetIPv6Properties()?.Index ?? -1;
            tunnelGateway4 = tun.GetIPProperties().GatewayAddresses.FirstOrDefault(g => g.Address.AddressFamily == System.Net.Sockets.AddressFamily.InterNetwork)?.Address.ToString();
            tunnelGateway6 = tun.GetIPProperties().GatewayAddresses.FirstOrDefault(g => g.Address.AddressFamily == System.Net.Sockets.AddressFamily.InterNetworkV6 && !g.Address.IsIPv6LinkLocal)?.Address.ToString();
            if (tunnelIndex < 0 || (tunnelGateway4 == null && tunnelGateway6 == null))
                throw new InvalidOperationException("درگاه رابط تونل دریافت نشد؛ برای جلوگیری از قطع اینترنت، مسیر پیش‌فرض اضافه نشد.");

            if (endpoint4 != null)
            {
                if (physicalGateway4 == null || physicalIndex4 < 1)
                    throw new InvalidOperationException("مسیر مستقیم به سرور MASQUE از کارت شبکه اصلی IPv4 قابل ایجاد نیست.");
                await RouteAsync("ADD", endpoint4, "MASK 255.255.255.255 " + physicalGateway4 + " METRIC 1 IF " + physicalIndex4);
            }
            if (endpoint6 != null)
            {
                if (physicalGateway6 == null || physicalIndex6 < 1)
                    throw new InvalidOperationException("مسیر مستقیم IPv6 به سرور MASQUE قابل ایجاد نیست.");
                await RouteAsync("ADD", endpoint6 + "/128", physicalGateway6 + " METRIC 1 IF " + physicalIndex6);
            }

            if (tunnelGateway4 != null)
                await RouteAsync("ADD", "0.0.0.0", "MASK 0.0.0.0 " + tunnelGateway4 + " METRIC 1 IF " + tunnelIndex);
            if (tunnelGateway6 != null)
                await RouteAsync("ADD", "::/0", tunnelGateway6 + " IF " + (tunnelIndex6 > 0 ? tunnelIndex6 : tunnelIndex));

            connected = true;
            SetStatus("متصل به MASQUE", Color.SeaGreen, "تونل Wintun فعال شد. برای قطع اتصال از دکمه قرمز استفاده کن.");
            AddLog("Full-tunnel routes installed.");
        }
        catch (Exception ex)
        {
            AddLog("ERROR: " + ex.Message);
            await CleanupRoutesAsync();
            if (tunnel is { HasExited: false }) { try { tunnel.Kill(true); } catch { } }
            tunnel?.Dispose(); tunnel = null;
            connected = false;
            SetStatus("اتصال ناموفق", Color.Firebrick, ex.Message);
            MessageBox.Show(this, ex.Message, "خطا در اتصال");
        }
        RefreshState();
    }

    private static string? GetString(JsonElement root, string key) =>
        root.TryGetProperty(key, out var value) && value.ValueKind == JsonValueKind.String ? value.GetString() : null;

    private async Task RouteAsync(string verb, string destination, string arguments)
    {
        var psi = new ProcessStartInfo("route.exe", $"{verb} {destination} {arguments}") { UseShellExecute = false, CreateNoWindow = true, RedirectStandardOutput = true, RedirectStandardError = true };
        using var p = Process.Start(psi) ?? throw new InvalidOperationException("route.exe اجرا نشد.");
        var stdout = await p.StandardOutput.ReadToEndAsync();
        var stderr = await p.StandardError.ReadToEndAsync();
        await p.WaitForExitAsync();
        AddLog($"route {verb} {destination}: {(stdout + stderr).Trim()}");
        if (p.ExitCode != 0) throw new InvalidOperationException("تنظیم مسیر شبکه ناموفق بود: " + (stdout + stderr));
    }

    private async Task DisconnectAsync()
    {
        await CleanupRoutesAsync();
        if (tunnel is { HasExited: false })
        {
            try { tunnel.Kill(true); await tunnel.WaitForExitAsync(); } catch { }
        }
        tunnel?.Dispose(); tunnel = null;
        connected = false;
        SetStatus("قطع اتصال", Color.DimGray, "تونل بسته شد.");
        RefreshState();
    }

    private async Task CleanupRoutesAsync()
    {
        async Task TryDelete(string destination, string arguments)
        {
            try { await RouteAsync("DELETE", destination, arguments); }
            catch (Exception ex) { AddLog("Route cleanup: " + ex.Message); }
        }
        if (tunnelGateway4 != null && tunnelIndex > 0)
            await TryDelete("0.0.0.0", "MASK 0.0.0.0 " + tunnelGateway4 + " IF " + tunnelIndex);
        if (tunnelGateway6 != null && (tunnelIndex6 > 0 || tunnelIndex > 0))
            await TryDelete("::/0", tunnelGateway6 + " IF " + (tunnelIndex6 > 0 ? tunnelIndex6 : tunnelIndex));
        if (endpoint4 != null && physicalGateway4 != null && physicalIndex4 > 0)
            await TryDelete(endpoint4, "MASK 255.255.255.255 " + physicalGateway4 + " IF " + physicalIndex4);
        if (endpoint6 != null && physicalGateway6 != null && physicalIndex6 > 0)
            await TryDelete(endpoint6 + "/128", physicalGateway6 + " IF " + physicalIndex6);
    }
}