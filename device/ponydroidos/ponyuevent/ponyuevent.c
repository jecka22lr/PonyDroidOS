/* ponyuevent: count kernel uevents by subsystem + device for N seconds (default 10).
 * PonyDroidOS round 11. Run as root: ponyuevent [seconds] [-v]   (-v also prints each event) */
#include <linux/netlink.h>
#include <poll.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/socket.h>
#include <time.h>
#include <unistd.h>

#define MAXK 256
static char keys[MAXK][200];
static int counts[MAXK], nk;

static void add(const char *k) {
    for (int i = 0; i < nk; i++) if (!strcmp(keys[i], k)) { counts[i]++; return; }
    if (nk < MAXK) { snprintf(keys[nk], sizeof keys[nk], "%s", k); counts[nk++] = 1; }
}

static long now_ms(void) {
    struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t);
    return t.tv_sec * 1000L + t.tv_nsec / 1000000;
}

int main(int argc, char **argv) {
    int secs = argc > 1 ? atoi(argv[1]) : 10, verbose = argc > 2 && !strcmp(argv[2], "-v");
    if (secs <= 0) secs = 10;
    struct sockaddr_nl a = { .nl_family = AF_NETLINK, .nl_pid = 0, .nl_groups = 1 };
    int s = socket(AF_NETLINK, SOCK_DGRAM, NETLINK_KOBJECT_UEVENT);
    if (s < 0 || bind(s, (struct sockaddr *)&a, sizeof a) < 0) { perror("netlink (run as root)"); return 1; }
    char buf[8192];
    long end = now_ms() + secs * 1000L;
    int total = 0;
    for (;;) {
        long left = end - now_ms();
        if (left <= 0) break;
        struct pollfd p = { .fd = s, .events = POLLIN };
        if (poll(&p, 1, (int)left) <= 0) continue;
        ssize_t n = recv(s, buf, sizeof buf - 1, 0);
        if (n <= 0) continue;
        buf[n] = 0;
        const char *action = "", *devpath = "", *sub = "", *name = "";
        for (char *q = buf; q < buf + n; q += strlen(q) + 1) {
            if (!strncmp(q, "ACTION=", 7)) action = q + 7;
            else if (!strncmp(q, "DEVPATH=", 8)) devpath = q + 8;
            else if (!strncmp(q, "SUBSYSTEM=", 10)) sub = q + 10;
            else if (!strncmp(q, "POWER_SUPPLY_NAME=", 18) || !strncmp(q, "DEVNAME=", 8)) name = strchr(q, '=') + 1;
        }
        if (!*action) continue;   /* libudev-style messages */
        char k[220];
        snprintf(k, sizeof k, "%-7s %-14s %s %s", action, sub, devpath, name);
        add(k);
        total++;
        if (verbose) {
            printf("%ld %s\n", now_ms() % 100000, k);
            for (char *q = buf; q < buf + n; q += strlen(q) + 1) if (strchr(q, '=')) printf("    %s\n", q);
        }
    }
    printf("%d uevents in %d s\n", total, secs);
    for (int done = 0; done < nk; done++) {      /* print sorted by count */
        int best = -1;
        for (int i = 0; i < nk; i++) if (counts[i] >= 0 && (best < 0 || counts[i] > counts[best])) best = i;
        printf("%6d  %s\n", counts[best], keys[best]);
        counts[best] = -1;
    }
    return 0;
}
