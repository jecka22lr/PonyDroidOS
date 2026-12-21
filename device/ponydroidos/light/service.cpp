// PonyDroidOS: non-lazy light HAL service (passthrough to the stock 32-bit impl).
#define LOG_TAG "android.hardware.light@2.0-service.pony"

#include <android/hardware/light/2.0/ILight.h>
#include <hidl/LegacySupport.h>

using android::hardware::defaultPassthroughServiceImplementation;
using android::hardware::light::V2_0::ILight;

int main() {
    return defaultPassthroughServiceImplementation<ILight>();
}
