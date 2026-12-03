# Dev.Cop VPN

Dev.Cop VPN is an Android VPN client that uses IETF MASQUE (CONNECT-IP) to carry device traffic through a Cloudflare WARP gateway. It establishes a tunnel over HTTP/3 (QUIC) or HTTP/2 (TLS). No destination country or city can be selected: the app is not designed as a location-changing service. The phone stays where it is, but websites may infer a location from the tunnel's public egress IP, so location results and access depend on the network and each destination site.

## Get started

1. [Download the latest APK](https://github.com/RezaFKH/Dev.Cop-VPN/releases/latest).
2. Open **Key Gen** and tap **Generate New Key Pair**. Wait for device registration to finish.
3. Open **Endpoints**, tap **Scan Endpoints**, then select a server.
4. Return to **Home**, tap **CONNECT**, and approve Android's VPN request.

## Network and safety

While connected, device traffic (IPv4 and, if enabled, IPv6) goes through the VPN; per-app routing is not currently available. The app does not promise access only to non-sanctioned or otherwise unrestricted sites—availability depends on the destination and network policies. Endpoint scanning is manual and may temporarily use extra network, CPU, and battery. For APKs installed outside Google Play, Play Protect may offer a scan; scanning is recommended.

## Links

- Dev.Cop Panel Website: [rezafkh.github.io/devcop-landing](https://rezafkh.github.io/devcop-landing/)
- Dev.Cop Panel bot: [t.me/dev_cop_panel_bot](https://t.me/dev_cop_panel_bot)
- [All releases](https://github.com/RezaFKH/Dev.Cop-VPN/releases)

## Support development

If my projects have been useful to you, please support their maintenance and development:

- **USDT (TRC20):** `TQ4wrKTEtTwVWhzR6Wqtq2c2uqmqiYcFch`
- **Gram (TON):** `UQC_SaQepEKr3sUWmEpv869v9wROdwpRGD-i9JR9ceyULfYV`
- **TON (TON):** `UQA-Ib-yGnwXX8N1ffJVlk4CPpc70sF6F1HCSJKxJxH6yQAu`

---

# Dev.Cop VPN

Dev.Cop VPN یک کلاینت VPN اندروید مبتنی بر IETF MASQUE (CONNECT-IP) است که ترافیک دستگاه را از طریق درگاه Cloudflare WARP و تونل HTTP/3 (QUIC) یا HTTP/2 (TLS) عبور می‌دهد. امکان انتخاب کشور یا شهر وجود ندارد و برنامه برای تغییر موقعیت جغرافیایی طراحی نشده است. گوشی جابه‌جا نمی‌شود، اما سایت‌ها ممکن است موقعیت را از IP خروجی تونل حدس بزنند؛ بنابراین نتیجهٔ مکان‌یابی و دسترسی به هر سایت به شبکه و سیاست همان سایت بستگی دارد.

## شروع سریع

1. [آخرین APK را دریافت کنید](https://github.com/RezaFKH/Dev.Cop-VPN/releases/latest).
2. وارد بخش **کلیدها** شوید و **تولید جفت کلید جدید** را بزنید؛ تا پایان ثبت دستگاه صبر کنید.
3. وارد بخش **سرورها** شوید، **اسکن سرورها** را بزنید و یک سرور انتخاب کنید.
4. به **صفحه اصلی** برگردید، **اتصال** را بزنید و درخواست VPN اندروید را تأیید کنید.

هنگام اتصال، ترافیک دستگاه (IPv4 و در صورت فعال‌بودن IPv6) از VPN عبور می‌کند؛ انتخاب جداگانهٔ برنامه‌ها فعلاً پشتیبانی نمی‌شود. دسترسی فقط به سایت‌های غیرتحریمی یا بدون محدودیت تضمین نمی‌شود و به شبکه و سیاست مقصد بستگی دارد. اسکن دستی ممکن است موقتاً از شبکه، پردازنده و باتری بیشتری استفاده کند. هنگام نصب APK خارج از Google Play، Play Protect ممکن است اسکن پیشنهاد کند؛ اسکن‌کردن توصیه می‌شود.

## پیوندها

- وب‌سایت پنل Dev.Cop: [rezafkh.github.io/devcop-landing](https://rezafkh.github.io/devcop-landing/)
- بات پنل Dev.Cop: [t.me/dev_cop_panel_bot](https://t.me/dev_cop_panel_bot)
- [همهٔ انتشارها](https://github.com/RezaFKH/Dev.Cop-VPN/releases)

## حمایت از توسعه

اگر پروژه های بنده مفید واقع شده، ما را در زمینه نگهداری و توسعه یاری کنید:

- **USDT (TRC20):** `TQ4wrKTEtTwVWhzR6Wqtq2c2uqmqiYcFch`
- **Gram (TON):** `UQC_SaQepEKr3sUWmEpv869v9wROdwpRGD-i9JR9ceyULfYV`
- **TON (TON):** `UQA-Ib-yGnwXX8N1ffJVlk4CPpc70sF6F1HCSJKxJxH6yQAu`
