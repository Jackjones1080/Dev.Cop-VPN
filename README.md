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

<div dir="rtl" align="left">
<h1>Dev.Cop VPN</h1>

<p>Dev.Cop VPN یک کلاینت VPN اندروید مبتنی بر <bdi dir="ltr">IETF MASQUE (CONNECT-IP)</bdi> است که ترافیک دستگاه را از طریق درگاه <bdi dir="ltr">Cloudflare WARP</bdi> و تونل <bdi dir="ltr">HTTP/3 (QUIC)</bdi> یا <bdi dir="ltr">HTTP/2 (TLS)</bdi> عبور می‌دهد. امکان انتخاب کشور یا شهر وجود ندارد و برنامه برای تغییر موقعیت جغرافیایی طراحی نشده است. گوشی جابه‌جا نمی‌شود، اما سایت‌ها ممکن است موقعیت را از <bdi dir="ltr">IP</bdi> خروجی تونل حدس بزنند؛ بنابراین نتیجهٔ مکان‌یابی و دسترسی به هر سایت به شبکه و سیاست همان سایت بستگی دارد.</p>

<h2>شروع سریع</h2>
<ol>
  <li><a href="https://github.com/RezaFKH/Dev.Cop-VPN/releases/latest">آخرین <bdi dir="ltr">APK</bdi> را دریافت کنید</a>.</li>
  <li>وارد بخش <b>کلیدها</b> شوید و <b>تولید جفت کلید جدید</b> را بزنید؛ تا پایان ثبت دستگاه صبر کنید.</li>
  <li>وارد بخش <b>سرورها</b> شوید، <b>اسکن سرورها</b> را بزنید و یک سرور انتخاب کنید.</li>
  <li>به <b>صفحه اصلی</b> برگردید، <b>اتصال</b> را بزنید و درخواست VPN اندروید را تأیید کنید.</li>
</ol>

<h2>شبکه و ایمنی</h2>
<p>هنگام اتصال، ترافیک دستگاه (<bdi dir="ltr">IPv4</bdi> و در صورت فعال‌بودن <bdi dir="ltr">IPv6</bdi>) از VPN عبور می‌کند؛ انتخاب جداگانهٔ برنامه‌ها فعلاً پشتیبانی نمی‌شود. دسترسی فقط به سایت‌های غیرتحریمی یا بدون محدودیت تضمین نمی‌شود و به شبکه و سیاست مقصد بستگی دارد. اسکن دستی ممکن است موقتاً از شبکه، پردازنده و باتری بیشتری استفاده کند. هنگام نصب <bdi dir="ltr">APK</bdi> خارج از <bdi dir="ltr">Google Play</bdi>، <bdi dir="ltr">Play Protect</bdi> ممکن است اسکن پیشنهاد کند؛ اسکن‌کردن توصیه می‌شود.</p>

<h2>پیوندها</h2>
<ul>
  <li>وب‌سایت پنل Dev.Cop: <a href="https://rezafkh.github.io/devcop-landing/"><bdi dir="ltr">rezafkh.github.io/devcop-landing</bdi></a></li>
  <li>بات پنل Dev.Cop: <a href="https://t.me/dev_cop_panel_bot"><bdi dir="ltr">t.me/dev_cop_panel_bot</bdi></a></li>
  <li><a href="https://github.com/RezaFKH/Dev.Cop-VPN/releases">همهٔ انتشارها</a></li>
</ul>

<h2>حمایت از توسعه</h2>
<p>اگر پروژه های بنده مفید واقع شده، ما را در زمینه نگهداری و توسعه یاری کنید:</p>
<ul>
  <li><bdi dir="ltr"><b>USDT (TRC20):</b></bdi> <code dir="ltr">TQ4wrKTEtTwVWhzR6Wqtq2c2uqmqiYcFch</code></li>
  <li><bdi dir="ltr"><b>Gram (TON):</b></bdi> <code dir="ltr">UQC_SaQepEKr3sUWmEpv869v9wROdwpRGD-i9JR9ceyULfYV</code></li>
  <li><bdi dir="ltr"><b>TON (TON):</b></bdi> <code dir="ltr">UQA-Ib-yGnwXX8N1ffJVlk4CPpc70sF6F1HCSJKxJxH6yQAu</code></li>
</ul>
</div>
