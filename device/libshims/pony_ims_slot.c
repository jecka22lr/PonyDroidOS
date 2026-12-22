// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
// K10q: the modem refuses IMS requests until a connection says which SIM slot it is for. The stock software always
// says so, our radio library only on dual SIM phones. This sits in front of qmi_client_init_instance and sends the
// slot (0, the first SIM) on the IMS settings (0x12) and IMS status (0x21) connections. Everything else passes through.
#include <dlfcn.h>
#include <stdint.h>
#include <log/log.h>

typedef int (*init_fn)(void *service, int instance, void *ind_cb, void *ind_data, void *os, uint32_t timeout, void **client);
typedef int (*raw_fn)(void *client, unsigned msg, void *req, unsigned req_len, void *resp, unsigned resp_len, unsigned *got, unsigned timeout);

__attribute__((visibility("default")))
int qmi_client_init_instance(void *service, int instance, void *ind_cb, void *ind_data, void *os, uint32_t timeout, void **client) {
    static void *lib;
    static init_fn init;
    static raw_fn raw;
    if (!init) {
        lib = dlopen("libqmi_cci.so", RTLD_NOW);
        if (lib) { raw = (raw_fn) dlsym(lib, "qmi_client_send_raw_msg_sync"); init = (init_fn) dlsym(lib, "qmi_client_init_instance"); }
        if (!init) { ALOGE("PonyIms: libqmi_cci not found"); return -1; }
    }
    int r = init(service, instance, ind_cb, ind_data, os, timeout, client);
    if (r || !service || !client || !*client || !raw) return r;
    uint32_t id = ((const uint32_t *) service)[2];   // library version, message set version, service id
    if (id != 0x12 && id != 0x21) return r;
    uint8_t req[7] = { id == 0x12 ? 0x01 : 0x10, 4, 0, 0, 0, 0, 0 }, resp[64] = { 0 };
    unsigned got = 0;
    int e = raw(*client, id == 0x12 ? 0x98 : 0x33, req, sizeof req, resp, sizeof resp, &got, 500);
    // the answer starts with field 2: result and error, two bytes each
    int refused = got >= 7 && resp[0] == 2 ? (resp[3] | resp[4] << 8 ? resp[5] | resp[6] << 8 : 0) : -1;
    ALOGI("PonyIms: slot for service 0x%x: %s (%d, %d)", id, e || refused ? "not set" : "set", e, refused);
    return r;
}
