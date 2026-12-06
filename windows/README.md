# Dev.Cop-VPN for Windows

This is a Windows desktop control application for the official Cloudflare WARP client. It does **not** reimplement the Android MASQUE engine and does not redistribute Cloudflare binaries.

## Requirements
- Windows 10/11 x64.
- Official Cloudflare WARP for Windows installed from https://developers.cloudflare.com/warp-client/get-started/windows/
- .NET 8 is bundled in the published self-contained build.

## Use
1. Install the official Cloudflare WARP client.
2. Complete its first-run onboarding/registration in the official app if prompted.
3. Launch Dev.Cop-VPN and use Connect / Disconnect.
4. The app invokes the installed `warp-cli.exe`; WARP itself creates and manages the system tunnel.

The app intentionally does not request administrator privileges. If the WARP client is managed by an organization or its switch is locked, its policy may prevent these commands.

## Build locally
```powershell
dotnet publish .\DevCopVpn.Windows\DevCopVpn.Windows.csproj -c Release -r win-x64 --self-contained true -p:PublishSingleFile=true -o .\publish
```

The GitHub Actions workflow builds a ZIP artifact for Windows x64 on every push to this branch and creates a downloadable release when a `windows-v*` tag is pushed.
