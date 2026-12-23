/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * K10y: the failsafe's logs as a read-only USB drive called PONYLOGS, so any computer can open them.
 * Two files: README.TXT and PONYLOGS.ZIP, a copy of the logs without personal data. Lives in memory only.
 */
#include <strings.h>
#include <zlib.h>

typedef struct { char *p; size_t n, cap; } Buf;
static void add(Buf *b, const void *s, size_t n) {
    if (b->n + n > b->cap) { size_t c = (b->n + n) * 2 + 4096; char *q = realloc(b->p, c); if (!q) return; b->p = q; b->cap = c; }
    memcpy(b->p + b->n, s, n); b->n += n;
}
static void adds(Buf *b, const char *s) { add(b, s, strlen(s)); }
/* a whole file, or the end of it when it is longer than max */
static Buf slurp(const char *path, size_t max) {
    Buf b = {0, 0, 0}; char t[8192]; ssize_t n; int f = open(path, O_RDONLY | O_CLOEXEC); if (f < 0) return b;
    struct stat s; if (!fstat(f, &s) && (size_t)s.st_size > max) lseek(f, s.st_size - max, SEEK_SET);
    while (b.n < max && (n = read(f, t, sizeof t)) > 0) add(&b, t, n);
    close(f); return b;
}

/* ---- personal data out ---- */
#define GONE "[removed]"
static char gSecret[64][72]; static int gSecrets;   /* exact words: serial number, saved Wi-Fi names, the phone's own name */
static void secret(const char *s, size_t n) {
    if (n < 3 || n >= sizeof gSecret[0] || gSecrets >= 64) return;
    for (int i = 0; i < gSecrets; i++) if (strlen(gSecret[i]) == n && !memcmp(gSecret[i], s, n)) return;
    memcpy(gSecret[gSecrets], s, n); gSecret[gSecrets++][n] = 0;
}
static const char *find(const char *h, const char *n, int nocase) { return nocase ? strcasestr(h, n) : strstr(h, n); }
/* everything between two marks in a file is a secret */
static void secrets(const char *path, const char *from, const char *to) {
    Buf b = slurp(path, 1 << 20); add(&b, "", 1); if (!b.p) return;
    for (char *s = b.p, *e; (s = strstr(s, from)) && (e = strstr(s += strlen(from), to)); s = e) secret(s, e - s);
    free(b.p);
}
static int word(int c) { return isalnum(c) || c == '_'; }
static int stop(int c) { return !c || isspace(c) || strchr("\"'<>,;)]}", c); }
/* lines are cut from here on: networks, places, radio cells, raw dumps */
static const char *const kCut[] = {"ssid", "hexdump", "latitude", "longitude", "Location[", "CellIdentity", "mCid=", "mTac=", "mLac=", "psk=", "password", "passphrase", "clipboard", 0};
/* a word starting like this goes completely */
static const char *const kWord[] = {"tel:", "sip:", "sips:", "sms:", "smsto:", "mms:", "mmsto:", "mailto:", "geo:", "http://", "https://", "content://", "/sdcard/", "/storage/", "/data/media/", 0};
static void clean(const char *l, Buf *o) {
    size_t cut = strlen(l); for (int i = 0; kCut[i]; i++) { const char *c = find(l, kCut[i], 1); if (c && (size_t)(c - l) < cut) cut = c - l; }
    const char *end = l + cut;
    for (const char *s = l; s < end; ) {
        int prev = s > l ? (unsigned char)s[-1] : ' ', c = (unsigned char)*s, hit = 0;
        for (int i = 0; i < gSecrets && !hit; i++) if (c == (unsigned char)gSecret[i][0]) { size_t n = strlen(gSecret[i]); if (!strncmp(s, gSecret[i], n) && (n > 5 || (!word(prev) && !word((unsigned char)s[n])))) {   /* short names only as whole words */ adds(o, GONE); s += n; hit = 1; } }
        if (hit) continue;
        if (!word(prev)) {
            for (int i = 0; kWord[i] && !hit; i++) { size_t n = strlen(kWord[i]);
                if (!strncasecmp(s, kWord[i], n)) { add(o, s, n); adds(o, GONE); s += n; while (s < end && !stop((unsigned char)*s)) s++; hit = 1; } }
            if (hit) continue;
            /* mail addresses. Not Class@1a2b3c, not some.hardware@1.0-service */
            const char *a = s; while (a < end && (word((unsigned char)*a) || strchr(".+-%", *a))) a++;
            if (a > s && a < end && *a == '@' && isalnum((unsigned char)a[1])) {
                const char *d = a + 1, *dot = 0; while (d < end && (isalnum((unsigned char)*d) || *d == '.' || *d == '-')) { if (*d == '.' && isalpha((unsigned char)d[1])) dot = d; d++; }
                if (dot && !(isdigit((unsigned char)a[1]) && a[2] == '.')) { adds(o, GONE); s = d; continue; } }
            /* hardware and IPv6 addresses: many groups with colons (a time of day has two) */
            a = s; int colons = 0, digits = 0; while (a < end && (isxdigit((unsigned char)*a) || *a == ':')) { if (*a++ == ':') colons++; else digits++; }
            if ((colons >= 4 || (colons >= 2 && !strncasecmp(s, "fe80", 4))) && digits >= 4) { adds(o, GONE); s = a; continue; }
            /* IPv4, except this phone itself */
            int q[4], n = 0; if (isdigit(c) && prev != '.' && sscanf(s, "%3d.%3d.%3d.%3d%n", &q[0], &q[1], &q[2], &q[3], &n) == 4 && n && !word((unsigned char)s[n]) && s[n] != '.' && s + n <= end) {
                if (q[0] == 127 || q[0] == 0) add(o, s, n); else adds(o, GONE);
                s += n; continue; }
            /* +351 912 345 678 */
            if (c == '+' && isdigit((unsigned char)s[1])) { int k = 0; a = s + 1; const char *last = a; while (a < end && (isdigit((unsigned char)*a) || (strchr(" -.()", *a) && a - last < 2))) { if (isdigit((unsigned char)*a)) { k++; last = a + 1; } a++; }
                if (k >= 8) { adds(o, GONE); s = last; continue; } }
        }
        /* long numbers: phone, IMEI, SIM. Not 0000000000012345, that is a code address */
        if (isdigit(c) && !isdigit(prev)) {
            const char *a = s; while (a < end && isdigit((unsigned char)*a)) a++;
            size_t n = a - s; int alone = !word(prev) && !word((unsigned char)*a);
            if (n >= 9 && strncmp(s, "0000", 4) && (alone || n >= 14)) adds(o, GONE); else add(o, s, n);
            s = a; continue; }
        add(o, s++, 1);
    }
    if (l[cut]) adds(o, GONE);
    add(o, "\n", 1);
}
/* a log file, line by line, with the extra rules for some of them */
static Buf cleaned(const char *name, Buf in) {
    static const char *const prop[] = {"serial", "imei", "meid", "iccid", "msisdn", "gsm.", "ril.", "dhcp", "hostname", "bluetooth.name", "bdaddr", "wifimac", "account", 0};
    static const char *const ours[] = {"android ", "com.android.", "org.ponydroidos.", "org.lineageos.", "com.crdroid.", "com.qualcomm.", "com.qti.", 0};
    Buf o = {0, 0, 0}; int skip = 0, others = 0; add(&in, "", 1); if (!in.p) return o;
    for (char *l = in.p, *e; l && l < in.p + in.n - 1; l = e ? e + 1 : 0) {
        e = strchr(l, '\n'); if (e) *e = 0;
        if (!strcmp(name, "props.txt")) { char *v = strstr(l, "]: ["); int bad = 0; if (v) { *v = 0; for (int i = 0; prop[i]; i++) bad |= !!strcasestr(l, prop[i]); *v = ']'; }
            if (bad) { add(&o, l, v - l); adds(&o, "]: [" GONE "]\n"); continue; } }
        if (!strcmp(name, "apps.txt")) { int ok = 0; for (int i = 0; ours[i]; i++) ok |= !strncmp(l, ours[i], strlen(ours[i])); if (!ok) { others++; continue; } }
        /* tombstones print raw memory, which can hold anything */
        if (!strncmp(name, "tombstone", 9)) { if (!strncmp(l, "memory near", 11)) { adds(&o, "memory near: " GONE "\n"); skip = 1; continue; } if (skip && !strncmp(l, "    ", 4)) continue; if (*l) skip = 0; }
        clean(l, &o);
    }
    if (others) { char b[64]; snprintf(b, sizeof b, "and %d other apps\n", others); adds(&o, b); }
    free(in.p); return o;
}

/* ---- zip ---- */
static void le(Buf *b, unsigned long v, int n) { while (n--) { char c = v; add(b, &c, 1); v >>= 8; } }
static int zip_add(Buf *z, Buf *dir, const char *name, const Buf *d) {
    z_stream s; memset(&s, 0, sizeof s); if (deflateInit2(&s, 6, Z_DEFLATED, -15, 8, Z_DEFAULT_STRATEGY) != Z_OK) return 0;
    uLong most = deflateBound(&s, d->n); unsigned char *out = malloc(most); if (!out) { deflateEnd(&s); return 0; }
    s.next_in = (unsigned char *)d->p; s.avail_in = d->n; s.next_out = out; s.avail_out = most;
    int ok = deflate(&s, Z_FINISH) == Z_STREAM_END; uLong got = s.total_out, crc = crc32(crc32(0, 0, 0), (unsigned char *)d->p, d->n); deflateEnd(&s);
    if (ok) {
        time_t t = time(0); struct tm m; localtime_r(&t, &m); int y = m.tm_year < 80 ? 0 : m.tm_year - 80;
        unsigned long at = z->n, date = (unsigned long)(y << 9 | (m.tm_mon + 1) << 5 | m.tm_mday) << 16 | (m.tm_hour << 11 | m.tm_min << 5 | m.tm_sec / 2);
        for (int central = 0; central < 2; central++) { Buf *b = central ? dir : z;
            le(b, central ? 0x02014b50 : 0x04034b50, 4); if (central) le(b, 20, 2);
            le(b, 20, 2); le(b, 0, 2); le(b, 8, 2); le(b, date, 4); le(b, crc, 4); le(b, got, 4); le(b, d->n, 4); le(b, strlen(name), 2); le(b, 0, 2);
            if (central) { le(b, 0, 2); le(b, 0, 2); le(b, 0, 2); le(b, 0, 4); le(b, at, 4); }
            adds(b, name); if (!central) add(b, out, got); }
    }
    free(out); return ok;
}

/* ---- FAT16 image: 512 byte sectors, 4 per cluster, 32 MB ---- */
#define SECS 65536u
#define FATS 65u        /* sectors per FAT: 16 384 clusters of 2 bytes, rounded up */
#define DATA (1 + 2 * FATS + 32)
static int image(const char *path, const Buf *f, const char *const *names, int files) {
    unsigned char *m = calloc(DATA, 512); if (!m) return 0;
    static const unsigned char boot[] = {0xeb, 0x3c, 0x90, 'P','O','N','Y','L','O','G','S', 0, 2, 4, 1, 0, 2, 0, 2, 0, 0, 0xf8, FATS, 0, 32, 0, 64, 0, 0, 0, 0, 0,
        SECS & 255, SECS >> 8 & 255, SECS >> 16 & 255, 0, 0x80, 0, 0x29, 0x42, 0x59, 0x4b, 0x50, 'P','O','N','Y','L','O','G','S',' ',' ',' ','F','A','T','1','6',' ',' ',' '};
    memcpy(m, boot, sizeof boot); m[510] = 0x55; m[511] = 0xaa;
    unsigned char *fat = m + 512, *root = m + 512 * (1 + 2 * FATS); fat[0] = 0xf8; fat[1] = fat[2] = fat[3] = 0xff;
    time_t t = time(0); struct tm tm; localtime_r(&t, &tm); int y = tm.tm_year < 80 ? 0 : tm.tm_year - 80;
    unsigned hm = tm.tm_hour << 11 | tm.tm_min << 5 | tm.tm_sec / 2, d = y << 9 | (tm.tm_mon + 1) << 5 | tm.tm_mday, c = 2;
    memcpy(root, "PONYLOGS   \x08", 12); root[22] = hm; root[23] = hm >> 8; root[24] = d; root[25] = d >> 8;
    int o = open(path, O_RDWR | O_CREAT | O_TRUNC | O_CLOEXEC, 0600), ok = o >= 0 && !ftruncate(o, SECS * 512l);
    for (int i = 0; ok && i < files; i++) {
        unsigned n = (f[i].n + 2047) / 2048, first = n ? c : 0; unsigned char *e = root + 32 * (i + 1);
        if (c + n > 16300) { ok = 0; break; }
        memcpy(e, names[i], 11); e[11] = 1; e[14] = e[22] = hm; e[15] = e[23] = hm >> 8; e[16] = e[18] = e[24] = d; e[17] = e[19] = e[25] = d >> 8;
        e[26] = first; e[27] = first >> 8; for (int k = 0; k < 4; k++) e[28 + k] = f[i].n >> 8 * k;
        ok = pwrite(o, f[i].p, f[i].n, (DATA + (c - 2) * 4l) * 512) == (ssize_t)f[i].n;
        for (; n--; c++) { unsigned v = n ? c + 1 : 0xffff; fat[2 * c] = v; fat[2 * c + 1] = v >> 8; } }
    memcpy(m + 512 * (1 + FATS), fat, 512 * FATS); ok = ok && pwrite(o, m, DATA * 512l, 0) == (ssize_t)(DATA * 512l);
    if (o >= 0) close(o);
    free(m); if (!ok) unlink(path);
    return ok;
}

/* the logs in dir, cleaned and packed into a drive image. logcat: a shorter one without the radio's log, or 0 */
static int drive(const char *dir, const char *logcat, const char *img) {
    Buf z = {0, 0, 0}, cd = {0, 0, 0}, f[2] = {{0, 0, 0}, {0, 0, 0}}; int n = 0; char p[512], line[128]; size_t total = 0;
    DIR *d = opendir(dir); struct dirent *e;
    while (d && (e = readdir(d))) { const char *x = strrchr(e->d_name, '.');
        if (e->d_name[0] == '.' || !strcmp(e->d_name, "apps-full.xml") || !strcmp(e->d_name, "README.txt") || (x && !strcmp(x, ".gz"))) continue;
        int lc = !strcmp(e->d_name, "logcat.txt"); if (lc && !logcat) continue;
        snprintf(p, sizeof p, "%s/%s", dir, e->d_name); Buf b = cleaned(e->d_name, slurp(lc ? logcat : p, 6 << 20));
        if (b.p && (total += b.n) < 48u << 20 && zip_add(&z, &cd, e->d_name, &b)) n++;
        free(b.p); }
    if (d) closedir(d);
    snprintf(p, sizeof p, "%s/README.txt", dir); Buf r = cleaned("README.txt", slurp(p, 1 << 16)); if (r.p) { add(&f[0], r.p, r.n); if (zip_add(&z, &cd, "README.txt", &r)) n++; free(r.p); }
    unsigned long at = z.n; if (cd.p) add(&z, cd.p, cd.n); le(&z, 0x06054b50, 4); le(&z, 0, 4); le(&z, n, 2); le(&z, n, 2); le(&z, cd.n, 4); le(&z, at, 4); le(&z, 0, 2); free(cd.p);
    adds(&f[0], "\nThe phone could not start. PONYLOGS.ZIP holds its logs: copy it to your computer and attach it when you ask for help.\n"
        "Phone numbers, addresses, Wi-Fi names and serial numbers were removed automatically. The filter can miss something, and names of apps you installed\n"
        "can still be in there, so have a look before you post it in public.\nThis drive is read-only and exists only while the failsafe screen is on. Your own files are not on it.\n");
    snprintf(line, sizeof line, "%d files in the zip.\n", n); adds(&f[0], line);
    Buf w = {0, 0, 0}; for (size_t i = 0; i < f[0].n; i++) { if (f[0].p[i] == '\n') add(&w, "\r", 1); add(&w, f[0].p + i, 1); }   /* old Notepad wants \r\n */
    free(f[0].p); f[0] = w; f[1] = z; static const char *const names[] = {"README  TXT", "PONYLOGSZIP"};
    int ok = image(img, f, names, 2); free(f[0].p); free(f[1].p); return ok ? n : 0;
}
