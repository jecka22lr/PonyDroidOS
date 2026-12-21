# DNS and split DNS

PonyDroidOS uses Android 11's built-in resolver. PonyTweaks > DNS sets the
system-wide Private DNS mode (off, automatic, Cloudflare, Quad9, AdGuard or a
custom DoT hostname).

Android 11 has no built-in per-domain split DNS. VPN apps that implement it
(Tailscale, WG Tunnel, WireGuard clients with split DNS, etc.) can only answer
their own domains when Private DNS is not taking over every query. PonyTweaks'
"VPN split DNS" option (on by default) makes Outer Lab watch for a VPN network:
while a VPN is up it saves the current Private DNS mode and switches it off;
when the VPN goes away it restores the saved mode. The VPN app itself still does
the domain matching, and its own DNS settings should point at the split resolver.

There is no touchscreen requirement here: the DNS page is a normal preference
list, and the custom hostname uses the same keypad-friendly dialog as the other
PonyDroidOS settings.
