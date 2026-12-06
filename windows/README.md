# Dev.Cop-VPN for Windows (native MASQUE prototype)

This Windows client uses the open-source **usque** MASQUE CONNECT-IP engine as a separate process and Wintun as the Windows Layer-3 adapter. It does **not** call the official Cloudflare WARP GUI or `warp-cli`.

## Important implementation note

The Android app's Kotlin/Kwik implementation has not yet been directly ported to .NET/C#. This Windows prototype uses the same Cloudflare MASQUE CONNECT-IP protocol family and its own engine implementation (usque), not byte-for-byte identical Android source. HTTP/3 and HTTP/2 capabilities depend on the bundled engine/configuration.

## Included runtime

- usque Windows amd64 release binary (upstream release v4.2.1).
- Wintun 0.14.1 amd64 DLL, downloaded from the official Wintun distribution and SHA-256 verified.
- Dev.Cop-VPN WinForms front end.
- First-run device registration and native TUN launch.
- Best-effort endpoint host route and IPv4/IPv6 default route setup.

## Use

Run Dev.Cop-VPN as Administrator. On first launch press **ثبت‌نام اولیه** once. After a successful registration, press **اتصال VPN**. Press **قطع اتصال** to stop the tunnel.

This is an experimental Windows port. Do not rely on it as a tested production VPN until the build and full traffic, DNS, IPv4, IPv6, reconnect and crash-cleanup tests pass on a real Windows machine. If route setup fails, the app stops rather than claiming that the VPN is connected.

## Build

The GitHub Actions workflow downloads and verifies the upstream runtime dependencies, publishes a self-contained .NET 8 x64 executable and packages the runtime beside it. Upstream projects and licenses:
- usque: https://github.com/Diniboy1123/usque
- Wintun: https://www.wintun.net/
