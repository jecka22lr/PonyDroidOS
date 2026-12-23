/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * K10g: failsafe mode. Watches the boot; when it fails, saves the logs and takes the screen.
 * Static and self-contained: draws straight to fb0, needs neither SurfaceFlinger nor Java.
 *   ponyfailsafe           watch this boot (init starts it early), ends when the boot is done
 *   ponyfailsafe --test    behave as if the boot had just failed
 *   ponyfailsafe --drive   only the log drive, Android keeps running
 *   ponyfailsafe --render FILE [sd|internal|cache|none] [language or -] [log]   draw into a raw RGBX file, touch nothing
 */
#include <ctype.h>
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <linux/fb.h>
#include <linux/input.h>
#include <poll.h>
#include <signal.h>
#include <stdarg.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/klog.h>
#include <sys/mman.h>
#include <sys/mount.h>
#include <sys/stat.h>
#include <sys/wait.h>
#include <time.h>
#include <unistd.h>
#include "font.h"
#include "drive.h"   /* K10y */
#ifdef __ANDROID__
#include <sys/system_properties.h>
#else
#define PROP_VALUE_MAX 92
/* laptop: properties are files in ./props, for sim.sh */
static int __system_property_get(const char *n, char *v) { char p[200]; snprintf(p, sizeof p, "props/%s", n); v[0] = 0; int f = open(p, O_RDONLY); if (f < 0) return 0; int k = read(f, v, 91); close(f); v[k > 0 ? k : 0] = 0; return k; }
static int __system_property_set(const char *n, const char *v) { (void)n; (void)v; return 0; }
#endif

#ifndef LIMIT
#define LIMIT 360          /* s: a boot takes 84 to 113 s */
#define LIMIT_FIRST 1500   /* s: the first boot of a new build also compiles apps */
#endif
#define DEATHS 4           /* a core service that started this often is not coming up */
#define RESTARTS 4         /* the phone restarted this often without finishing a boot */
#define STATE "/cache/ponyfailsafe"

enum { SD, INTERNAL, CACHE, NOWHERE };
static char gReason[96] = "Unknown reason", gErr[5][160], gDir[256];
static int gErrs, gWhere = NOWHERE, gDrive;

static long up(void) { struct timespec t; clock_gettime(CLOCK_BOOTTIME, &t); return t.tv_sec; }
static void prop(const char *n, char *v) { if (__system_property_get(n, v) <= 0) v[0] = 0; }
static int propi(const char *n) { char v[PROP_VALUE_MAX]; prop(n, v); return atoi(v); }
static int is(const char *n, const char *want) { char v[PROP_VALUE_MAX]; prop(n, v); return !strcmp(v, want); }
static void say(const char *f, ...) {
    char b[256]; va_list a; va_start(a, f); vsnprintf(b, sizeof b, f, a); va_end(a);
    int k = open("/dev/kmsg", O_WRONLY | O_CLOEXEC); if (k >= 0) { dprintf(k, "ponyfailsafe: %s\n", b); close(k); }
}
static int mounted(const char *dir, char *dev, size_t n) {
#ifndef __ANDROID__
    char q[64]; snprintf(q, sizeof q, "props%s", dir); if (!strcmp(dir, "/data")) return access(q, F_OK) ? 0 : 2; if (!strcmp(dir, "/cache")) return 0;
#endif
    char l[1024], d[256], m[256], t[32], o[512]; int r = 0; FILE *f = fopen("/proc/mounts", "re"); if (!f) return 0;
    while (fgets(l, sizeof l, f)) if (sscanf(l, "%255s %255s %31s %511s", d, m, t, o) == 4 && !strcmp(m, dir) && strcmp(t, "tmpfs")) {
        r = strncmp(o, "ro", 2) ? 2 : 1; if (dev) snprintf(dev, n, "%s", d); }
    fclose(f); return r;   /* 1 read only, 2 writable */
}
static int readn(const char *p) { char b[32] = ""; int f = open(p, O_RDONLY | O_CLOEXEC); if (f < 0) return 0; ssize_t n = read(f, b, 31); (void)n; close(f); return atoi(b); }
static void put(const char *p, const char *s) { int f = open(p, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0644); if (f < 0) return; dprintf(f, "%s", s); fsync(f); close(f); }

/* ---- saving ---- */
static void copy(const char *from, const char *name, long max) {
    char p[512], b[16384]; snprintf(p, sizeof p, "%s/%s", gDir, name);
    int i = open(from, O_RDONLY | O_CLOEXEC | O_NONBLOCK), o; ssize_t n; if (i < 0) return;
    if ((o = open(p, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0664)) >= 0) {
        while (max > 0 && (n = read(i, b, sizeof b)) > 0) { if (write(o, b, n) != n) break; max -= n; }
        fsync(o); close(o); }
    close(i);
}
/* the newest files of a folder */
static void newest(const char *dir, const char *prefix, int want, long max) {
    char seen[8][256]; int k = 0;
    while (k < want && k < 8) {
        DIR *d = opendir(dir); struct dirent *e; time_t best = -1; char name[256] = ""; if (!d) return;
        while ((e = readdir(d))) {
            char p[600]; struct stat s; int used = 0; if (e->d_name[0] == '.') continue;
            for (int i = 0; i < k; i++) if (!strcmp(seen[i], e->d_name)) used = 1;
            snprintf(p, sizeof p, "%s/%s", dir, e->d_name);
            if (!used && !stat(p, &s) && S_ISREG(s.st_mode) && s.st_mtime > best) { best = s.st_mtime; snprintf(name, sizeof name, "%s", e->d_name); }
        }
        closedir(d); if (!name[0]) return;
        char p[600], t[300]; snprintf(p, sizeof p, "%s/%s", dir, name); snprintf(t, sizeof t, "%s%s", prefix, name);
        for (char *c = t; *c; c++) if (strchr(":*?\"<>|\\", *c)) *c = '_';   /* FAT */
        copy(p, t, max); strcpy(seen[k++], name);
    }
}
/* a command's output, never longer than sec: anything may hang by now */
static void run(const char *name, int sec, const char *cmd) {
    char p[512]; snprintf(p, sizeof p, "%s/%s", gDir, name);
    pid_t c = fork();
    if (!c) {
        setsid(); int o = open(p, O_WRONLY | O_CREAT | O_TRUNC, 0664); if (o < 0) _exit(1);
        dup2(o, 1); dup2(o, 2); execl("/system/bin/sh", "sh", "-c", cmd, (char *)0); _exit(127);
    }
    for (int i = 0; c > 0 && i < sec * 10; i++) { if (waitpid(c, 0, WNOHANG) == c) return; usleep(100000); }
    if (c > 0) { kill(-c, SIGKILL); for (int i = 0; i < 20 && waitpid(c, 0, WNOHANG) != c; i++) usleep(100000); }
}
static void dmesg(void) {
    int n = klogctl(10, 0, 0); if (n <= 0) n = 1 << 20;
    char *b = malloc(n + 1), p[512]; if (!b) return; n = klogctl(3, b, n);
    snprintf(p, sizeof p, "%s/dmesg.txt", gDir); int o = open(p, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0664);
    if (o >= 0) { if (n > 0 && write(o, b, n) < 0) say("dmesg not written"); fsync(o); close(o); } free(b);
}
static int stamp(const char *base, const char *tail) {
    char p[256], d[32]; struct stat s; time_t t = time(0); struct tm tm; localtime_r(&t, &tm);
    strftime(d, sizeof d, "%Y%m%d-%H%M%S", &tm); mkdir(base, 0775);
    snprintf(gDir, sizeof gDir, "%s/%s%s", base, d, tail); if (mkdir(gDir, 0775) && errno != EEXIST) return 0;
    snprintf(p, sizeof p, "%s/t", gDir); int f = open(p, O_WRONLY | O_CREAT, 0664); if (f < 0) return 0;
    int ok = write(f, "x", 1) == 1 && !fsync(f); close(f); unlink(p); return ok && !stat(gDir, &s);
}
static int sdcard(void) {
    static const char *fs[] = {"vfat", "exfat", "ext4", "f2fs"}, *dev[] = {"/dev/block/mmcblk1p1", "/dev/block/mmcblk1"};
    mkdir("/mnt/ponyfailsafe", 0700);
    for (int d = 0; d < 2; d++) for (int i = 0; i < 4; i++)
        if (!access(dev[d], F_OK) && !mount(dev[d], "/mnt/ponyfailsafe", fs[i], MS_NOATIME | MS_NOSUID | MS_NODEV | MS_NOEXEC, "")) {
            if (stamp("/mnt/ponyfailsafe/FATALlogs", "")) return 1;
            umount("/mnt/ponyfailsafe"); }
    return 0;
}
static int internal(const char *tail) {
    struct stat s; return mounted("/data", 0, 0) == 2 && !stat("/data/media/0", &s) && stamp("/data/media/0/FATALlogs", tail);
}
static void own(void) {   /* internal storage: visible to file managers */
    char c[400]; snprintf(c, sizeof c, "/data/media/0/FATALlogs"); chown(c, 1023, 1023);
    chown(gDir, 1023, 1023); DIR *d = opendir(gDir); struct dirent *e;
    while (d && (e = readdir(d))) if (e->d_name[0] != '.') { snprintf(c, sizeof c, "%s/%s", gDir, e->d_name); chown(c, 1023, 1023); }
    if (d) closedir(d);
}

/* ---- the couple of lines that matter ---- */
static void err(const char *s) {
    char o[160]; int n = 0; while (isspace((unsigned char)*s)) s++;
    for (; *s && *s != '\n' && n < 159; s++) o[n++] = (*s >= 32 && *s < 127) ? *s : ' ';
    while (n && o[n - 1] == ' ') n--;
    o[n] = 0; if (!n || gErrs >= 5) return;
    for (int i = 0; i < gErrs; i++) if (!strcmp(gErr[i], o)) return;
    strcpy(gErr[gErrs++], o);
}
/* the last crash in a log: every start marker throws away what came before it */
static void scan(const char *path) {
    static const char *start[] = {"FATAL EXCEPTION", "Abort message:", "Fatal signal", "Kernel panic - not syncing", "Unable to handle kernel", 0};
    char l[1024], keep[3][160] = {"", "", ""}; int k = 0, java = 0; FILE *f = fopen(path, "re"); if (!f) return;
    while (fgets(l, sizeof l, f)) {
        char *h = 0; for (int i = 0; start[i] && !h; i++) h = strstr(l, start[i]);
        if (h) { memset(keep, 0, sizeof keep); snprintf(keep[0], 160, "%s", h); k = 1; java = !strncmp(h, "FATAL EXC", 9); continue; }
        if (!java || k == 0) continue;
        char *m = strstr(l, "AndroidRuntime: "); if (!m) continue;
        m += 16; char *cause = strstr(m, "Caused by: ");
        if (cause) { snprintf(keep[1], 160, "%s", cause); keep[2][0] = 0; k = 2; }
        else if (k == 1 && strncmp(m, "PID:", 4) && strncmp(m, "Process:", 8)) { snprintf(keep[1], 160, "%s", m); k = 2; }
        else if (k == 2 && !keep[2][0] && (h = strstr(m, "at ")) && (strstr(m, "ponydroidos") || strstr(m, "com.android") || strstr(m, "lineage"))) snprintf(keep[2], 160, "%s", h);
    }
    fclose(f); for (int i = 0; i < 3; i++) if (keep[i][0]) err(keep[i]);
}
/* nothing crashed loudly: what init said about services last */
static void scan_init(const char *path) {
    char l[1024], a[160] = "", b[160] = ""; FILE *f = fopen(path, "re"); if (!f) return;
    while (fgets(l, sizeof l, f)) {
        char *h = strstr(l, "init: "); if (!h || strstr(h, "status 0") || strstr(h, "ponyfailsafe")) continue;
        if (strstr(h, "received signal") || strstr(h, "exited with status") || strstr(h, "critical process") || strstr(h, "Failed to mount") || strstr(h, "fs_mgr_mount_all")) {
            strcpy(a, b); snprintf(b, 160, "%s", h + 6); }
    }
    fclose(f); if (a[0]) err(a); if (b[0]) err(b);
}
static void collect(void) {
    char p[400], v[PROP_VALUE_MAX];
    dmesg();
    run("logcat.txt", 20, "/system/bin/logcat -b all -d -v threadtime -t 30000");
    run("props.txt", 5, "/system/bin/getprop");
    run("processes.txt", 6, "/system/bin/ps -A -o USER,PID,PPID,RSS,STAT,NAME");
    run("services.txt", 10, "echo '# services init knows'; /system/bin/getprop | grep init.svc | grep -v debug_pid; echo; echo '# services Android had registered'; /system/bin/service list");
    copy("/data/system/packages.list", "apps.txt", 4 << 20); copy("/data/system/packages.xml", "apps-full.xml", 16 << 20);
    copy("/proc/mounts", "mounts.txt", 1 << 20); copy("/proc/meminfo", "memory.txt", 1 << 16);
    run("space.txt", 5, "/system/bin/df -h");
    newest("/sys/fs/pstore", "previous-boot-", 6, 1 << 20);
    newest("/data/tombstones", "tombstone-", 4, 4 << 20); newest("/data/anr", "anr-", 2, 8 << 20); newest("/data/system/dropbox", "dropbox-", 8, 1 << 20);
    snprintf(p, sizeof p, "%s/logcat.txt", gDir); scan(p);
    if (!gErrs) { DIR *d = opendir("/sys/fs/pstore"); struct dirent *e;
        while (d && (e = readdir(d))) if (strstr(e->d_name, "ramoops")) { snprintf(p, sizeof p, "/sys/fs/pstore/%s", e->d_name); scan(p); }
        if (d) closedir(d); }
    if (gErrs < 3) { snprintf(p, sizeof p, "%s/dmesg.txt", gDir); scan_init(p); }
    prop("ro.build.display.id", v); snprintf(p, sizeof p, "%s/README.txt", gDir); FILE *f = fopen(p, "we");
    if (f) { fprintf(f, "PonyDroidOS failsafe mode\nWhy: %s\nBuild: %s\nUp: %ld s\n\n", gReason, v, up()); for (int i = 0; i < gErrs; i++) fprintf(f, "%s\n", gErr[i]); fclose(f); }
}

/* ---- K10y: the logs as a USB drive, readable on any computer ---- */
#define IMG "/dev/ponylogs.img"
#define GAD "/config/usb_gadget/g1/"
#define LUN GAD "functions/mass_storage.0/lun.0/"
static void make_drive(void) {
    static const char *const own[] = {"ro.product.model", "ro.product.device", "ro.product.brand", "ro.product.name", 0};
    char v[PROP_VALUE_MAX], p[400];
    prop("ro.serialno", v); secret(v, strlen(v)); prop("ro.boot.serialno", v); secret(v, strlen(v));
    static const char *const wifi[] = {"/data/misc/apexdata/com.android.wifi/WifiConfigStore.xml", "/data/misc/wifi/WifiConfigStore.xml", "/data/misc/apexdata/com.android.wifi/WifiConfigStoreSoftAp.xml", 0};
    for (int i = 0; wifi[i]; i++) { secrets(wifi[i], "SSID\">&quot;", "&quot;"); secrets(wifi[i], "PreSharedKey\">&quot;", "&quot;"); secrets(wifi[i], "SSID\">", "<"); secrets(wifi[i], "Passphrase\">", "<"); }
    secrets("/data/misc/bluedroid/bt_config.conf", "Name = ", "\n");
    secrets("/data/system/users/0/settings_global.xml", "name=\"device_name\" value=\"", "\"");
    /* the model's name isn't private, and it is all over the logs */
    for (int i = 0; own[i]; i++) { prop(own[i], v); for (int k = 0; k < gSecrets; k++) if (!strcmp(gSecret[k], v)) memmove(gSecret[k], gSecret[--gSecrets], sizeof gSecret[0]); }
    /* the radio's log is full of numbers and places: not on the drive */
    run(".short.txt", 20, "/system/bin/logcat -b main,system,events,crash -d -v threadtime -t 30000");
    snprintf(p, sizeof p, "%s/.short.txt", gDir); gDrive = drive(gDir, p, IMG); unlink(p); say("log drive: %d files", gDrive);
}
static void get(const char *p, char *b, int n) { int f = open(p, O_RDONLY | O_CLOEXEC); ssize_t k = f < 0 ? 0 : read(f, b, n - 1); b[k > 0 ? k : 0] = 0; b[strcspn(b, "\n")] = 0; if (f >= 0) close(f); }
/* offers the drive, next to adb where that was on, and puts it back when something took it away */
static void usb(void) {
    char udc[64], v[PROP_VALUE_MAX], p[320], t[320]; int waited = 0;
    for (;; sleep(3)) {
        get(GAD "UDC", udc, sizeof udc); int there = !access(GAD "configs/b.1/f9", F_OK), adb = 0;
        if (there && udc[0] && strcmp(udc, "none")) { waited = 0; continue; }
        int ready = is("sys.usb.ffs.ready", "1"); DIR *d = opendir(GAD "configs/b.1"); struct dirent *e;
        for (int pass = 0; d && pass < 2; pass++, rewinddir(d)) while ((e = readdir(d))) {
            snprintf(p, sizeof p, GAD "configs/b.1/%s", e->d_name); ssize_t n = readlink(p, t, sizeof t - 1); if (n <= 0) continue;
            t[n] = 0; if (strstr(t, "ffs.adb")) { adb = 1; if (ready || waited < 5) continue; adb = 0; }
            if (pass) unlink(p); else { put(GAD "UDC", "none"); usleep(200000); } }
        if (d) closedir(d);
        if (adb && !ready) { waited++; continue; }   /* adb is just restarting */
        put(GAD "UDC", "none"); put(LUN "file", "\n"); put(LUN "cdrom", "0"); put(LUN "ro", "1"); put(LUN "removable", "1"); put(LUN "file", IMG);
        symlink(GAD "functions/mass_storage.0", GAD "configs/b.1/f9"); put(GAD "configs/b.1/strings/0x409/configuration", adb ? "adb_logs" : "logs");
        put(GAD "idVendor", "0x22b8"); put(GAD "idProduct", adb ? "0x2eb8" : "0x2eb7");   /* a number of its own, Windows remembers what it saw under the others */
        prop("sys.usb.controller", v); put(GAD "UDC", v[0] ? v : "msm_hsusb"); get(LUN "file", t, sizeof t); say("log drive offered%s: %s", adb ? " next to adb" : "", t);
    }
}

/* ---- the screen ---- */
#define COLS 36
#define ROWS 31
#define IN (COLS - 4)
static char gT[ROWS][COLS + 1]; static short gPic[ROWS]; static unsigned char gDim[ROWS]; static int gN;
static const Lang *gL = &kLangs[0];   /* English unless we know better */
static void speak(const char *v) {
    if (!strncmp(v, "iw", 2)) v = "he";   /* Java's old name for Hebrew */
    for (unsigned i = 0; i < sizeof kLangs / sizeof *kLangs; i++) if (!strncmp(v, kLangs[i].id, 2)) gL = &kLangs[i];
}
/* the phone's language; /cache remembers it for when /data is what broke */
static void language(void) {
    char v[PROP_VALUE_MAX] = ""; int f; prop("persist.sys.locale", v);
    if (!v[0] && mounted("/data", 0, 0)) prop("ro.product.locale", v);   /* never changed */
    if (!v[0] && (f = open(STATE "/lang", O_RDONLY | O_CLOEXEC)) >= 0) { ssize_t n = read(f, v, 10); v[n > 0 ? n : 0] = 0; close(f); }
    if (v[0]) speak(v);
}
static void row(const char *s, int dim) { if (gN < ROWS - 2) { snprintf(gT[gN], IN + 1, "%s", s); gPic[gN] = -1; gDim[gN++] = dim; } }
static void pics(int at, int n, int dim) { for (; n-- > 0 && gN < ROWS - 2; at++) { gT[gN][0] = 0; gPic[gN] = at; gDim[gN++] = dim; } }
static void say_it(int what, int dim) { pics(gL->t[what][0], gL->t[what][1], dim); }
static void text(const char *s, int dim, int most) {   /* wrapped */
    while (*s && most-- > 0) {
        while (*s == ' ') s++;
        int n = strlen(s); if (n > IN) { n = IN; while (n > 0 && s[n] != ' ') n--; if (n < IN / 2) n = IN; }
        char b[COLS]; snprintf(b, sizeof b, "%.*s", n, s); row(b, dim); s += n; }
}
static void rule(void) { char b[COLS]; memset(b, '-', IN); b[IN] = 0; row(b, 1); }
static void compose(void) {
    char b[200], v[PROP_VALUE_MAX]; gN = 0; memset(gT, 0, sizeof gT);
    pics(HEAD, 2, 0); row("", 0); say_it(0, 0); row("", 0); say_it(gWhere == CACHE ? 2 : gWhere == NOWHERE ? 3 : 1, 0); row("", 0);
    rule(); text(gReason, 0, 2);   /* the technical lines stay English: they are for the developer */
    int room = ROWS - 2 - gN - 5 - !!gDrive; for (int i = 0; i < gErrs && room > 0; i++) { int was = gN; text(gErr[i], 0, room < 2 ? room : 2); room -= gN - was; }
    rule(); prop("ro.build.date.utc", v); time_t t = atoll(v); struct tm tm; localtime_r(&t, &tm); char d[24]; strftime(d, sizeof d, "%b %d %H:%M", &tm);
    snprintf(b, sizeof b, "Build %s  up %02ld:%02ld", d, up() / 60, up() % 60); row(b, 1);
    say_it(4 + gWhere, gWhere < CACHE); if (gDrive) row("USB cable: drive PONYLOGS", 1); row("", 0); say_it(8, 0);
}
typedef struct { unsigned char *p; int w, h, stride, r, g, b; } Surf;
static void dot(Surf *s, int X, int Y, int a, int R, int G, int B) {
    if (!a || X < 0 || Y < 0 || X >= s->w || Y >= s->h) return;
    *(uint32_t *)(s->p + Y * s->stride + X * 4) = 0xFFu << (48 - s->r - s->g - s->b) | (uint32_t)(R * a / 255) << s->r | (uint32_t)(G * a / 255) << s->g | (uint32_t)(B * a / 255) << s->b;
}
static void glyph(Surf *s, int x, int y, int c, int R, int G, int B) {
    if (c < 32 || c > 126) c = '?';
    for (int i = 0; i < FW * FH; i++) dot(s, x + i % FW, y + i / FW, kFont[c - 32][i], R, G, B);
}
static void picture(Surf *s, int x, int y, int k, int R, int G, int B) {
    const unsigned char *p = kPic + kPicAt[k];
    for (int i = 0; i < IN * FW * FH; p++) { if (*p) { dot(s, x + i % (IN * FW), y + i / (IN * FW), *p, R, G, B); i++; } else i += *++p; }
}
static void draw(Surf *s) {
    int x0 = (s->w - COLS * FW) / 2, y0 = (s->h - ROWS * FH) / 2, top = 1 + (ROWS - 2 - gN) / 2;
    for (int y = 0; y < s->h; y++) memset(s->p + y * s->stride, 0, s->w * 4);
    for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
        int e = r == 0 || r == ROWS - 1, k = c == 0 || c == COLS - 1;
        if (e || k) glyph(s, x0 + c * FW, y0 + r * FH, e && k ? '+' : e ? '=' : '|', 255, 40, 20); }
    for (int i = 0; i < gN; i++) {
        int R = gDim[i] ? 190 : 255, G = gDim[i] ? 30 : 40, B = gDim[i] ? 16 : 20, y = y0 + (top + i) * FH;
        if (gPic[i] >= 0) picture(s, x0 + 2 * FW, y, gPic[i], R, G, B);
        else for (int c = 0; gT[i][c]; c++) glyph(s, x0 + (c + 2) * FW, y, gT[i][c], R, G, B); }
}
static void light(int v) { char b[8]; snprintf(b, sizeof b, "%d", v); int f = open("/sys/class/leds/lcd-backlight/brightness", O_WRONLY | O_CLOEXEC); if (f >= 0) { if (write(f, b, strlen(b)) < 0) say("backlight failed"); close(f); } }
static int screen(void) {
    struct fb_var_screeninfo v; struct fb_fix_screeninfo x; int f = open("/dev/graphics/fb0", O_RDWR | O_CLOEXEC);
    if (f < 0) { say("no fb0: %s", strerror(errno)); return -1; }
    if (ioctl(f, FBIOBLANK, FB_BLANK_UNBLANK) < 0) say("unblank: %s", strerror(errno));
    if (ioctl(f, FBIOGET_VSCREENINFO, &v) < 0 || ioctl(f, FBIOGET_FSCREENINFO, &x) < 0 || v.bits_per_pixel != 32) { say("fb0 format"); close(f); return -1; }
    unsigned char *m = mmap(0, x.smem_len, PROT_READ | PROT_WRITE, MAP_SHARED, f, 0);
    if (m == MAP_FAILED) { say("mmap fb0: %s", strerror(errno)); close(f); return -1; }
    Surf s = {m, v.xres, v.yres, x.line_length, v.red.offset, v.green.offset, v.blue.offset}; draw(&s);
    v.xoffset = v.yoffset = 0; v.activate = FB_ACTIVATE_NOW | FB_ACTIVATE_FORCE;
    if (ioctl(f, FBIOPUT_VSCREENINFO, &v) < 0) say("put: %s", strerror(errno));
    if (ioctl(f, FBIOPAN_DISPLAY, &v) < 0) say("pan: %s", strerror(errno));
    light(160); return f;   /* stays open: closing it blanks the panel */
}
static void keys(void) {
    struct pollfd p[16]; int n = 0; long t0 = up(); int dark = 0;
    for (int i = 0; i < 16; i++) { char d[32]; snprintf(d, sizeof d, "/dev/input/event%d", i); int f = open(d, O_RDONLY | O_NONBLOCK | O_CLOEXEC);
        if (f >= 0) { struct input_event e; while (read(f, &e, sizeof e) == sizeof e) { }
              p[n].fd = f; p[n++].events = POLLIN; } }
    for (;;) {
        int r = poll(p, n, 5000); if (!dark && up() - t0 > 300) { light(0); dark = 1; }   /* 5 minutes: spare the battery */
        if (n == 0) { sleep(5); continue; } if (r <= 0) continue;
        for (int i = 0; i < n; i++) { struct input_event e;
            while (read(p[i].fd, &e, sizeof e) == sizeof e) if (e.type == EV_KEY && e.value == 1) {
                if (dark) { light(160); dark = 0; t0 = up(); continue; }
                int ok = e.code == KEY_ENTER || e.code == KEY_SELECT || e.code == KEY_OK, off = e.code == KEY_POWER; if (!ok && !off) continue;
                unlink(STATE "/restarts"); sync(); say("%s", ok ? "try again" : "power off");
                __system_property_set("sys.powerctl", ok ? "reboot" : "shutdown"); sleep(25);
                sync(); put("/proc/sysrq-trigger", ok ? "b" : "o"); sleep(10); } } }
}
static void failed(const char *f, ...) {
    va_list a; va_start(a, f); vsnprintf(gReason, sizeof gReason, f, a); va_end(a); say("boot failed: %s", gReason);
#ifndef __ANDROID__
    printf("FAILED: %s\n", gReason); exit(3);   /* simulation: touch nothing */
#endif
    unlink(STATE "/restarts");   /* the next boot gets a fresh chance, however this screen is left */
    if (sdcard()) gWhere = SD; else if (internal("")) gWhere = INTERNAL; else if (mounted("/cache", 0, 0) == 2 && stamp("/cache/FATALlogs", "")) gWhere = CACHE;
    if (gWhere == NOWHERE) { snprintf(gDir, sizeof gDir, "/dev/ponylogs"); mkdir(gDir, 0700); }   /* in memory, just for the drive */
    collect(); make_drive();
    if (gWhere == INTERNAL) own();
    sync(); if (gWhere == SD) umount("/mnt/ponyfailsafe");
    static const char *stop[] = {"zygote", "zygote_secondary", "bootanim", "surfaceflinger", "vendor.hwcomposer-2-1", "audioserver", "cameraserver", "media", 0};
    for (int i = 0; stop[i]; i++) { __system_property_set("ctl.stop", stop[i]); usleep(200000); }
    for (int i = 0; i < 30 && !(is("init.svc.surfaceflinger", "stopped") && is("init.svc.vendor.hwcomposer-2-1", "stopped")); i++) usleep(200000);
    if (gDrive && !fork()) usb();
    language(); compose(); say("logs in %s", gWhere == NOWHERE ? "nowhere" : gDir); int fb = -1; for (int i = 0; i < 5 && (fb = screen()) < 0; i++) sleep(1);
    keys();
}
static void good(void) {   /* the boot worked: tidy up, and keep the log of a kernel crash before it */
    unlink(STATE "/restarts"); char v[PROP_VALUE_MAX]; prop("ro.build.date.utc", v); put(STATE "/done", v); prop("persist.sys.locale", v); if (!v[0]) prop("ro.product.locale", v); put(STATE "/lang", v);
    DIR *d = opendir("/sys/fs/pstore"); struct dirent *e; int crash = 0; while (d && (e = readdir(d))) if (!strncmp(e->d_name, "dmesg-ramoops", 13)) crash = 1; if (d) closedir(d);
    if (crash && internal("-kernel")) {
        newest("/sys/fs/pstore", "", 6, 1 << 20); own(); sync(); say("kernel crash log kept in %s", gDir);
        d = opendir("/sys/fs/pstore"); while (d && (e = readdir(d))) if (!strncmp(e->d_name, "dmesg-ramoops", 13)) { char p[400]; snprintf(p, sizeof p, "/sys/fs/pstore/%s", e->d_name); unlink(p); } if (d) closedir(d); }
    if (!access("/cache/FATALlogs", F_OK) && mounted("/data", 0, 0) == 2)   /* saved there while internal storage was broken */
        { pid_t c = fork(); if (!c) { execl("/system/bin/sh", "sh", "-c", "mkdir -p /data/media/0/FATALlogs && cp -r /cache/FATALlogs/. /data/media/0/FATALlogs/ && rm -r /cache/FATALlogs; chown -R 1023:1023 /data/media/0/FATALlogs", (char *)0); _exit(127); } if (c > 0) waitpid(c, 0, 0); }
}
static void watch(void) {
    static const char *svc[] = {"zygote", "surfaceflinger", "servicemanager", "hwservicemanager", "vold", 0};
    int pid[5] = {0}, deaths[5] = {0}, counted = 0, first = 1; long t0 = up(), late = 0; char n[96], v[PROP_VALUE_MAX];
    if (is("ro.bootmode", "charger") || is("ro.boot.mode", "charger")) return;
    for (;; usleep(500000)) {
        if (propi("sys.boot_completed") == 1) {
#ifndef __ANDROID__
            printf("boot done\n"); exit(0);
#endif
            good(); return; }
        if (!is("sys.powerctl", "")) return;   /* being switched off */
        if (!counted && mounted("/cache", 0, 0) == 2) {
            counted = 1; mkdir(STATE, 0700); prop("ro.build.date.utc", v); if (readn(STATE "/build") != atoi(v)) { unlink(STATE "/restarts"); put(STATE "/build", v); }
            int c = readn(STATE "/restarts") + 1; first = readn(STATE "/done") != atoi(v) || !atoi(v);
            char b[16]; snprintf(b, sizeof b, "%d", c); put(STATE "/restarts", b); if (c > RESTARTS) failed("The phone restarted %d times without finishing a boot", RESTARTS); }
        for (int i = 0; svc[i]; i++) { snprintf(n, sizeof n, "init.svc_debug_pid.%s", svc[i]); int p = propi(n);
            /* init reboots by itself after a few deaths of the managers, so be quicker there */
            if (p && p != pid[i]) { if (pid[i] && ++deaths[i] >= (i == 0 ? DEATHS : DEATHS - 1)) failed("%s died %d times", svc[i], deaths[i]); pid[i] = p; } }
        int s = propi("sys.system_server.start_count"); if (s > DEATHS) failed("system_server died %d times", s - 1);
        prop("ro.boottime.init.mount_all.late", v);
        if (v[0]) { if (!late) late = up(); if (up() - late > 10 && !mounted("/data", 0, 0)) failed("Internal storage (/data) could not be opened"); }
        if (up() - t0 > (first ? LIMIT_FIRST : LIMIT)) failed("The boot did not finish in %d minutes", (first ? LIMIT_FIRST : LIMIT) / 60);
    }
}
int main(int c, char **a) {
    if (c > 2 && !strcmp(a[1], "--render")) {
        const char *w = c > 3 ? a[3] : "sd"; gWhere = !strcmp(w, "internal") ? INTERNAL : !strcmp(w, "cache") ? CACHE : !strcmp(w, "none") ? NOWHERE : SD;
        speak(c > 4 ? a[4] : "en");
        if (c > 5) scan(a[5]);
        snprintf(gReason, sizeof gReason, "system_server died 4 times"); compose(); Surf s = {calloc(480 * 854, 4), 480, 854, 1920, 0, 8, 16}; draw(&s);
        FILE *f = fopen(a[2], "wb"); if (!f) return 1; fwrite(s.p, 4, 480 * 854, f); fclose(f); return 0; }
#ifdef __ANDROID__
    if (geteuid()) { fprintf(stderr, "needs root\n"); return 1; }
#endif
    if (c > 1 && !strcmp(a[1], "--drive")) { snprintf(gDir, sizeof gDir, "/dev/ponylogs"); mkdir(gDir, 0700); snprintf(gReason, sizeof gReason, "Just a test, nothing is broken"); collect(); make_drive(); if (gDrive) usb(); return 1; }
    if (c > 1 && !strcmp(a[1], "--test")) failed("Just a test, nothing is broken");
    watch(); return 0;
}
