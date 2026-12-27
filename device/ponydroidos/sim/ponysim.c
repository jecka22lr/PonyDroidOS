// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
// Kyocera's two modem messages for the SIM lock, which our radio library doesn't know (docs/SIM-LOCK.md).
//   ponysim get        carrier, state and operator name of the lock, into vendor.ponydroidos.sim.result
//   ponysim set        hands /data/vendor/ponysim/policy, signed by KDDI, to the modem
#include <cutils/properties.h>
#include <dlfcn.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>

#define SET_SIMLOCK_DATA 0x83
#define GET_KC_ICCINFO 0x84
#define DATA_MAX 2048
#define TIMEOUT_MS 10000

static int done(const char *result) { property_set("vendor.ponydroidos.sim.result", result); return 0; }

static int fail(const char *what, int code) {
    char s[PROPERTY_VALUE_MAX]; snprintf(s, sizeof s, "error %s %d", what, code); return done(s);
}

/* The value of one field of an answer; its length goes to n. */
static const uint8_t *field(const uint8_t *m, unsigned len, uint8_t id, unsigned *n) {
    for (unsigned p = 0; p + 3 <= len; p += 3 + *n) {
        *n = m[p + 1] | m[p + 2] << 8;
        if (p + 3 + *n > len) return NULL;
        if (m[p] == id) return m + p + 3;
    }
    return NULL;
}

int main(int argc, char **argv) {
    int set = argc > 1 && !strcmp(argv[1], "set");
    static uint8_t req[3 + 2 + DATA_MAX], resp[4096], os[1024] __attribute__((aligned(16)));
    unsigned len = 4;
    if (set) {
        FILE *f = fopen("/data/vendor/ponysim/policy", "re");
        if (!f) return fail("file", 0);
        size_t n = fread(req + 5, 1, DATA_MAX, f); int more = fgetc(f) != EOF; fclose(f);
        if (!n || more) return fail("size", n);
        req[0] = 1; req[1] = (n + 2) & 255; req[2] = (n + 2) >> 8; req[3] = n & 255; req[4] = n >> 8; len = 5 + n;
    } else {
        req[0] = 1; req[1] = 1; req[2] = 0; req[3] = 1;   // slot 1
    }
    void *cci = dlopen("libqmi_cci.so", RTLD_NOW), *svc = dlopen("libqmiservices.so", RTLD_NOW);
    if (!cci || !svc) return fail("library", 0);
    void *(*uim)(int, int, int) = dlsym(svc, "uim_get_service_object_internal_v01");
    int (*init)(void *, unsigned, void *, void *, void *, uint32_t, void **) = dlsym(cci, "qmi_client_init_instance");
    int (*send)(void *, unsigned, void *, unsigned, void *, unsigned, unsigned *, unsigned) = dlsym(cci, "qmi_client_send_raw_msg_sync");
    int (*release)(void *) = dlsym(cci, "qmi_client_release");
    if (!uim || !init || !send || !release) return fail("symbol", 0);
    void *service = uim(1, 90, 6), *client = NULL;   // the version of this library
    if (!service) return fail("version", 0);
    int e = init(service, 0xffff, NULL, NULL, os, TIMEOUT_MS, &client);
    if (e) return fail("modem", e);
    unsigned got = 0, n = 0;
    e = send(client, set ? SET_SIMLOCK_DATA : GET_KC_ICCINFO, req, len, resp, sizeof resp, &got, TIMEOUT_MS);
    release(client);
    if (e) return fail("send", e);
    const uint8_t *v = field(resp, got, 2, &n);
    if (!v || n < 4) return fail("answer", got);
    if (v[0] | v[1]) return fail("refused", v[2] | v[3] << 8);
    if (set) return done("ok");
    v = field(resp, got, 0x10, &n);
    if (!v || n < 3 || 3u + v[2] > n) return fail("info", n);
    char s[PROPERTY_VALUE_MAX]; snprintf(s, sizeof s, "ok %d %d %.*s", v[0], v[1], v[2] > 60 ? 60 : v[2], v + 3);
    return done(s);
}
