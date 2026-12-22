// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
#define LOG_TAG "PonyVibrator"

#include <algorithm>
#include <string>

#include <android-base/file.h>
#include <android-base/logging.h>
#include <android-base/parseint.h>
#include <android-base/properties.h>
#include <android-base/strings.h>
#include <android/hardware/vibrator/1.0/IVibrator.h>
#include <hidl/HidlTransportSupport.h>

using namespace android::hardware::vibrator::V1_0;
using android::sp;
using android::hardware::configureRpcThreadpool;
using android::hardware::joinRpcThreadpool;
using android::hardware::Return;

static const std::string MOTOR = "/sys/class/leds/vibrator/";

static bool put(const char* file, int value) {
    if (android::base::WriteStringToFile(std::to_string(value), MOTOR + file)) return true;
    PLOG(ERROR) << "cannot write " << file;
    return false;
}
static int get(const char* file) {
    std::string s; int v = 0;
    return android::base::ReadFileToString(MOTOR + file, &s) && android::base::ParseInt(android::base::Trim(s), &v) ? v : 0;
}

/** The motor's voltage is its strength. The kernel never goes above what Kyocera set. */
struct Vibrator : public IVibrator {
    const int most = get("vtg_max_mv");   // 0 with a kernel that can't change it
    // The motor needs some voltage to start turning at all
    const int least = std::min(most, android::base::GetIntProperty("persist.vendor.pony.vib_min_mv", 1800, 1200, 3000));

    Return<Status> on(uint32_t ms) override {
        return put("duration", static_cast<int>(std::min(ms, 15000u))) && put("activate", 1) ? Status::OK : Status::UNKNOWN_ERROR;
    }
    Return<Status> off() override { return put("activate", 0) ? Status::OK : Status::UNKNOWN_ERROR; }
    Return<bool> supportsAmplitudeControl() override { return most > 0; }
    Return<Status> setAmplitude(uint8_t a) override {
        if (most <= 0) return Status::UNSUPPORTED_OPERATION;
        if (a == 0) return Status::BAD_VALUE;
        return put("vtg_mv", least + (most - least) * a / 255) ? Status::OK : Status::UNKNOWN_ERROR;
    }
    // Android plays its own short pulses then
    Return<void> perform(Effect effect, EffectStrength strength, perform_cb cb) override { cb(Status::UNSUPPORTED_OPERATION, 0); return android::hardware::Void(); }
};

int main() {
    configureRpcThreadpool(1, true);
    sp<IVibrator> v = new Vibrator();
    if (v->registerAsService() != android::OK) { LOG(ERROR) << "cannot register"; return 1; }
    joinRpcThreadpool();
    return 1;
}
