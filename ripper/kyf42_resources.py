#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Takes the stock sounds, wallpapers, stickers, menu icons, pointers and boot animation out of your own dump of a
Kyocera KYF42, for PonyDroidOS R. Kyocera owns these files. PonyDroidOS doesn't ship them, and please don't share them.

  python3 kyf42_resources.py DUMP              makes "kyf42-resources.zip"
  python3 kyf42_resources.py DUMP -o FILE.zip  another name
  python3 kyf42_resources.py DUMP --install    also copies the zip to the phone over USB (needs adb)
  python3 kyf42_resources.py DUMP --folder F   separate files in a folder, instead of a zip

On the phone: Kisekae > Kyocera files > Import, and pick the zip.

DUMP is a whole dump (made with kyf42_firmware.py), a system.img (raw or sparse), or a folder with the unpacked system.
Only the files listed below are read, out of the system partition. The dump is not changed and your personal data is
never opened. Needs Python 3.8 or newer. Works on Windows, macOS and Linux."""
import argparse, io, os, re, shutil, struct, subprocess, sys, zipfile
from pathlib import Path

ICONS = {   # PonyDroidOS app -> the stock main menu's icon
    'com.android.calculator2': 'calculator', 'com.android.contacts': 'profile', 'com.android.deskclock': 'alarm',
    'com.android.dialer': 'phone_2', 'com.android.gallery3d': 'datafolder', 'net.sourceforge.opencamera.PonyGalleryHome': 'datafolder',
    'com.android.messaging': 'mail', 'com.android.stk': 'service', 'org.lineageos.etar': 'calendar', 'org.lineageos.jelly': 'browser',
    'org.lineageos.recorder': 'voicememo', 'org.ponydroidos.tweaks': 'tool', 'org.ponydroidos.setup': 'custom',
    'io.github.sspanak.tt9': 'appservice', 'org.ponydroidos.camera': 'camera', 'com.android.settings': 'settings'}
FRAMEWORK, HOME, BROWSER = 'framework/framework-res.apk', 'priv-app/AfpHome/AfpHome.apk', 'priv-app/Browser/Browser.apk'
POINTERS = [('kyocera.png', FRAMEWORK, 'drawable-hdpi', 'pointer_arrow_large'), ('kyocera_hand.png', FRAMEWORK, 'drawable-hdpi', 'pointer_hand_large'),
            ('kyocera_web.png', BROWSER, 'drawable-ldpi', 'browser_cursor_default'), ('kyocera_web_hand.png', FRAMEWORK, 'drawable-hdpi', 'pointer_hand')]
SKINS = """# id|name|group|made by|x|y|hand x|hand y|flags
kyocera|KYF42|Kyocera|The phone's own large pointer|18|14|37.5|10.5|
kyocera_web|KYF42 browser|Kyocera|From the phone's own browser|1|1|13.5|6|pixel
"""
SOUNDS = {'Ringtones': 'media/audio/ringtones', 'Notifications': 'media/audio/notifications', 'Alarms': 'media/audio/alarms'}
UI = ['open.mp3', 'close.mp3', 'charge_on.mp3', 'charge_off.mp3', 'Effect_Tick.ogg', 'camera_click.ogg', 'camera_focus.ogg', 'VideoRecord.ogg', 'VideoStop.ogg']
README = """KYF42 stock files, from your own dump

On PonyDroidOS R: copy the zip to the phone, then Kisekae > Kyocera files > Import.

By hand, copy the folders to the phone's internal storage. Then:

  Ringtones, Notifications, Alarms   Settings > Sound lists them
  Pictures/KYF42                     the 20 wallpapers, in Gallery and the wallpaper picker
  Pictures/Stickers                  the animated stickers, for the camera's photo editor and any app that sends pictures
  PonyDroidOS/icons/kyf42            Kisekae > Icons and shapes > Load my icons, then pick KYF42
  PonyDroidOS/sounds                 lid, charger and shutter sounds: Tweaks > Sounds > Pick a sound file
  Android/data/org.ponydroidos.c9    Pony Pointer > Standard cursor > Skin
  PonyDroidOS/boot                   the boot and shutdown animations (only through Import)

These files belong to Kyocera. Keep them to yourself: don't upload or share them.
"""

class Fail(Exception): pass

class Window:
    """A part of a file, read by position."""
    def __init__(self, f, off): self.f, self.off = f, off
    def read(self, pos, n):
        self.f.seek(self.off + pos); b = self.f.read(n)
        if len(b) != n: raise Fail('The dump ends too early. It is probably incomplete: dump the phone again.')
        return b

class Sparse:
    """Android sparse image (what fastboot flashes)."""
    def __init__(self, f):
        self.f = f; f.seek(0); h = struct.unpack('<IHHHHIIII', f.read(28)); self.bs = h[5]; self.map = []; pos = h[3]; out = 0
        for _ in range(h[7]):
            f.seek(pos); kind, _, blocks, total = struct.unpack('<HHII', f.read(12)); data = pos + h[4]
            if kind == 0xCAC1: self.map.append((out, blocks * self.bs, data, None))
            elif kind == 0xCAC2: self.map.append((out, blocks * self.bs, 0, f.read(4)))
            elif kind == 0xCAC3: self.map.append((out, blocks * self.bs, 0, b'\0\0\0\0'))
            out += blocks * self.bs if kind != 0xCAC4 else 0; pos += total
    def read(self, pos, n):
        out = b''
        while n:
            a, size, data, fill = next((c for c in self.map if c[0] <= pos < c[0] + c[1]), (0, 0, 0, None))
            if not size: raise Fail('The sparse image is incomplete.')
            k = min(n, a + size - pos)
            if fill is None: self.f.seek(data + pos - a); out += self.f.read(k)
            else: out += (fill * (k // 4 + 2))[(pos - a) % 4:][:k]
            pos += k; n -= k
        return out

class Ext4:
    """Just enough ext4 to read files (read only)."""
    def __init__(self, dev):
        self.dev = dev; s = dev.read(1024, 1024)
        if s[56:58] != b'\x53\xef': raise Fail('No system partition found in there.')
        self.bs = 1024 << struct.unpack('<I', s[24:28])[0]; self.first = struct.unpack('<I', s[20:24])[0]
        self.per = struct.unpack('<I', s[40:44])[0]; self.isize = struct.unpack('<H', s[88:90])[0]
        self.wide = bool(struct.unpack('<I', s[96:100])[0] & 0x80); self.dsize = (struct.unpack('<H', s[254:256])[0] if self.wide else 32) or 32
    def inode(self, n):
        g, i = divmod(n - 1, self.per); d = self.dev.read((self.first + 1) * self.bs + g * self.dsize, self.dsize)
        t = struct.unpack('<I', d[8:12])[0] | (struct.unpack('<I', d[40:44])[0] << 32 if self.dsize >= 64 else 0)
        return self.dev.read(t * self.bs + i * self.isize, max(128, min(self.isize, 256)))
    def extents(self, node):
        magic, count, _, depth = struct.unpack('<HHHH', node[:8])
        if magic != 0xF30A: raise Fail('A file is stored in a way this tool can\'t read.')
        for i in range(count):
            e = node[12 + 12 * i:24 + 12 * i]
            if depth: lo, hi = struct.unpack('<IH', e[4:10]); yield from self.extents(self.dev.read((lo | hi << 32) * self.bs, self.bs))
            else: b, ln, hi, lo = struct.unpack('<IHHI', e); yield b, ln, lo | hi << 32
    def content(self, n):
        i = self.inode(n); size = struct.unpack('<I', i[4:8])[0] | struct.unpack('<I', i[108:112])[0] << 32; out = bytearray(size)
        for b, ln, at in self.extents(i[40:100]):
            if ln > 32768: continue                       # reserved but never written: zeros
            a = b * self.bs; k = min(ln * self.bs, size - a)
            if k > 0: out[a:a + k] = self.dev.read(at * self.bs, k)
        return bytes(out)
    def folder(self, n):
        d = self.content(n); p = 0; out = {}
        while p + 8 <= len(d):
            i, ln, nl = struct.unpack('<IHB', d[p:p + 7])
            if ln < 8: break
            if i: out[d[p + 8:p + 8 + nl].decode('utf-8', 'replace')] = i
            p += ln
        return out
    def find(self, path):
        n = 2
        for part in path.split('/'):
            if struct.unpack('<H', self.inode(n)[:2])[0] >> 12 != 4: return None
            n = self.folder(n).get(part)
            if n is None: return None
        return n

class Image:
    def __init__(self, fs):
        self.fs = fs; self.root = next((r for r in ('system/', '') if fs.find(r + 'media/audio')), None)
        if self.root is None: raise Fail('That system has no media/audio folder, so it is not a stock phone\'s system.')
    def names(self, d): n = self.fs.find(self.root + d); return sorted(x for x in self.fs.folder(n) if x not in ('.', '..')) if n else []
    def read(self, p): n = self.fs.find(self.root + p); return self.fs.content(n) if n else None

class Folder:
    def __init__(self, d):
        self.root = next((r for r in (d / 'system/system', d / 'system', d) if (r / 'media/audio').is_dir()), None)
        if not self.root: raise Fail('No media/audio folder in there. Point me at the unpacked system partition.')
    def names(self, d): p = self.root / d; return sorted(x.name for x in p.iterdir()) if p.is_dir() else []
    def read(self, p): p = self.root / p; return p.read_bytes() if p.is_file() else None

def openit(path):
    if path.is_dir(): return Folder(path)
    if not path.is_file(): raise Fail(f'{path} is not there.')
    f = open(path, 'rb'); head = f.read(4096)
    if head[:2] == b'PK': raise Fail('That\'s a zip. Unpack it first and point me at the big .img inside.')
    if struct.unpack('<I', head[:4])[0] == 0xED26FF3A: return Image(Ext4(Sparse(f)))
    for sector in (512, 4096):
        f.seek(sector); h = f.read(92)
        if h[:8] != b'EFI PART': continue
        lba, count, size = struct.unpack('<QII', h[72:88])
        for i in range(min(count, 256)):
            f.seek(lba * sector + i * size); e = f.read(size); name = e[56:128].decode('utf-16-le', 'ignore').rstrip('\0')
            if name in ('system', 'system_a'): return Image(Ext4(Window(f, struct.unpack('<Q', e[32:40])[0] * sector)))
        raise Fail('The dump has no system partition.')
    return Image(Ext4(Window(f, 0)))

def rip(sysm, out):
    got, missing, apks = {}, [], {}
    def put(group, rel, data):
        if data is None: missing.append(rel); return
        out(rel, data); got[group] = got.get(group, 0) + 1
    def picture(apk, folder, name):
        if apk not in apks: b = sysm.read(apk); apks[apk] = zipfile.ZipFile(io.BytesIO(b)) if b else None
        z = apks[apk]
        if not z: return None
        return next((z.read(n) for n in z.namelist() if re.fullmatch(rf'res/{folder}(-v\d+)?/{name}\.(png|jpg|webp)', n)), None)
    if 'kyocera' not in ((sysm.read('build.prop') or b'').lower().decode('utf-8', 'replace')): print('Note: this system does not say it is a Kyocera. Trying anyway.')
    for to, frm in SOUNDS.items():
        for n in sysm.names(frm):
            if re.fullmatch(r'\d\d_(rt|nt|al_alarm\d+)\.mp3', n): put(to.lower(), f'{to}/{n}', sysm.read(f'{frm}/{n}'))
    for n in UI: put('lid, charger and camera sounds', f'PonyDroidOS/sounds/{n}', sysm.read(f'media/audio/ui/{n}'))
    for to, n in (('kyocera.zip', 'bootanimation.zip'), ('kyocera-shutdown.zip', 'shutdownanimation.zip')): put('boot animations', f'PonyDroidOS/boot/{to}', sysm.read(f'media/{n}'))
    for d in sysm.names('media/demoji'):
        for n in sysm.names(f'media/demoji/{d}'):
            if n.endswith('.gif'): put('stickers', f'Pictures/Stickers/{d}/{n}', sysm.read(f'media/demoji/{d}/{n}'))
    for i in range(1, 21): put('wallpapers', f'Pictures/KYF42/kyf42_{i:02}.png', picture(FRAMEWORK, 'drawable-nodpi', f'k_la_wallpaper_{i:02}'))
    for app, n in ICONS.items(): put('menu icons', f'PonyDroidOS/icons/kyf42/{app}.png', picture(HOME, 'drawable-hdpi', f'k_c_co_mainmenu_{n}'))
    ptr = 'Android/data/org.ponydroidos.c9/files/pointers/'
    for to, apk, folder, n in POINTERS: put('pointer pictures', ptr + to, picture(apk, folder, n))
    out(ptr + 'skins.txt', SKINS.encode()); out('READ ME.txt', README.encode())
    return got, missing

def install(z):
    adb = shutil.which('adb')
    if not adb: raise Fail('adb is not installed. Copy the zip to the phone by hand.')
    who = subprocess.run([adb, 'shell', 'getprop', 'ro.product.device'], capture_output=True, text=True)
    if who.returncode: raise Fail('No phone. Plug it in, turn on USB debugging and try again: ' + who.stderr.strip())
    if who.stdout.strip().lower() != 'kyf42': raise Fail(f'That phone says it is "{who.stdout.strip() or "unknown"}", not a KYF42. Nothing was copied.')
    if subprocess.run([adb, 'push', str(z), '/sdcard/Download/kyf42-resources.zip']).returncode: raise Fail('Could not copy it. Plug the phone in and turn on USB debugging.')
    print('On the phone, in Download. Now: Kisekae > Kyocera files > Import.')

def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument('dump', type=Path); a.add_argument('-o', '--out', type=Path, default=Path('kyf42-resources.zip')); a.add_argument('--folder', type=Path); a.add_argument('--install', action='store_true'); o = a.parse_args()
    try:
        src = openit(o.dump)
        if o.folder:
            def out(rel, data): p = o.folder / rel; p.parent.mkdir(parents=True, exist_ok=True); p.write_bytes(data)
            got, missing = rip(src, out)
        else:
            tmp = o.out.with_name(o.out.name + '.part')
            with zipfile.ZipFile(tmp, 'w') as z: got, missing = rip(src, lambda rel, data: z.writestr(zipfile.ZipInfo(rel), data))   # stored: it is all PNG, MP3 and GIF already
            os.replace(tmp, o.out) if got else tmp.unlink()
        for k, n in got.items(): print(f'{n:5} {k}')
        if missing: print(f'Not in this dump ({len(missing)}): ' + ', '.join(missing))
        if not got: raise Fail('Nothing found.')
        print(f'Done: {(o.folder or o.out).resolve()}\nThese files belong to Kyocera. Please don\'t share them.')
        if o.install and not o.folder: install(o.out)
    except (Fail, OSError, struct.error, zipfile.BadZipFile) as e: sys.exit(f'Sorry: {e}')
if __name__ == '__main__': main()
