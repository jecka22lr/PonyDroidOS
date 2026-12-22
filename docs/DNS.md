# DNS and split DNS

PonyDroidOS uses Android 11's built-in resolver. PonyTweaks > DNS sets the
system-wide Private DNS mode (off, automatic, Cloudflare, Quad9, AdGuard or a
custom DoT hostname).

Android 11 has no built-in per-domain split DNS. VPN apps that have it
(Tailscale, WG Tunnel and others) can only answer their own domains when a fixed
Private DNS server isn't taking every query. "VPN split DNS" (off by default)
makes Outer Lab watch for a VPN: while one is connected, a fixed Private DNS
server is switched off, and it comes back when the VPN closes. "Automatic" is
left alone, it doesn't get in the way. While it is switched off, queries outside
the VPN are not encrypted either, which is why this is a choice.
