#
# Copyright (C) 2019 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#


# Get non-open-source specific aspects

# Overlays
# K9y: in the product image: the rounds flash system + product only
# K10h: public build switch. PONY_PUBLIC=true leaves out the test tools, Kyocera's files and the Handshake clip
PONY_PUBLIC ?= true
ifeq ($(PONY_PUBLIC),true)
PRODUCT_PACKAGE_OVERLAYS += $(LOCAL_PATH)/overlay-public
else
PRODUCT_PACKAGE_OVERLAYS += $(LOCAL_PATH)/overlay-private   # K10o: Kyocera's art, never in public builds
endif
PRODUCT_PACKAGE_OVERLAYS += \
    $(LOCAL_PATH)/overlay \
    $(LOCAL_PATH)/overlay-lineage

PRODUCT_ENFORCE_RRO_TARGETS := *

# Properties
-include $(LOCAL_PATH)/properties.mk

# Screen density
PRODUCT_AAPT_CONFIG := normal
PRODUCT_AAPT_PREF_CONFIG := hdpi

# Additional native libraries
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/public.libraries.txt:$(TARGET_COPY_OUT_VENDOR)/etc/public.libraries.txt

# Audio
PRODUCT_PACKAGES += \
    audio.a2dp.default \
    audio.bluetooth.default \
    audio.primary.msm8937 \
    audio.r_submix.default \
    audio.usb.default \
    libqcompostprocbundle \
    libqcomvisualizer \
    libqcomvoiceprocessing

PRODUCT_PACKAGES += \
    android.hardware.audio.service \
    android.hardware.audio@6.0-impl:32 \
    android.hardware.audio.effect@6.0-impl:32 \
    android.hardware.bluetooth.audio@2.0-impl:32

PRODUCT_COPY_FILES += \
    frameworks/av/services/audiopolicy/config/a2dp_in_audio_policy_configuration.xml:$(TARGET_COPY_OUT_VENDOR)/etc/a2dp_in_audio_policy_configuration.xml \
    frameworks/av/services/audiopolicy/config/audio_policy_volumes.xml:$(TARGET_COPY_OUT_VENDOR)/etc/audio_policy_volumes.xml \
    frameworks/av/services/audiopolicy/config/bluetooth_audio_policy_configuration.xml:$(TARGET_COPY_OUT_VENDOR)/etc/bluetooth_audio_policy_configuration.xml \
    frameworks/av/services/audiopolicy/config/default_volume_tables.xml:$(TARGET_COPY_OUT_VENDOR)/etc/default_volume_tables.xml \
    frameworks/av/services/audiopolicy/config/r_submix_audio_policy_configuration.xml:$(TARGET_COPY_OUT_VENDOR)/etc/r_submix_audio_policy_configuration.xml \
    frameworks/av/services/audiopolicy/config/usb_audio_policy_configuration.xml:$(TARGET_COPY_OUT_VENDOR)/etc/usb_audio_policy_configuration.xml

PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/audio/audio_effects.xml:$(TARGET_COPY_OUT_VENDOR)/etc/audio_effects.xml \
    $(LOCAL_PATH)/audio/audio_ext_spkr.conf:$(TARGET_COPY_OUT_VENDOR)/etc/audio_ext_spkr.conf \
    $(LOCAL_PATH)/audio/audio_output_policy.conf:$(TARGET_COPY_OUT_VENDOR)/etc/audio_output_policy.conf \
    $(LOCAL_PATH)/audio/sound_trigger_mixer_paths.xml:$(TARGET_COPY_OUT_VENDOR)/etc/sound_trigger_mixer_paths.xml \
    $(LOCAL_PATH)/audio/sound_trigger_platform_info.xml:$(TARGET_COPY_OUT_VENDOR)/etc/sound_trigger_platform_info.xml

# Camera (K8v: PonyDroidOS Camera + Gallery instead of Snap)
PRODUCT_PACKAGES += \
    PonyCamera \
    libbson.vendor \
    libstdc++.vendor \
    libwui


# CNE
PRODUCT_PACKAGES += \
    libcnefeatureconfig

# Component overrides
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/component-overrides.xml:$(TARGET_COPY_OUT_VENDOR)/etc/sysconfig/component-overrides.xml

# Display
PRODUCT_PACKAGES += \
    gralloc.msm8937 \
    hwcomposer.msm8937 \
    libdisplayconfig \
    libqdMetaData.system \
    libtinyxml \
    libvulkan \
    memtrack.msm8937

PRODUCT_PACKAGES += \
    android.hardware.graphics.allocator@2.0-impl:64 \
    android.hardware.graphics.allocator@2.0-service \
    android.hardware.graphics.composer@2.1-service \
    android.hardware.graphics.mapper@2.0-impl-2.1 \
    android.hardware.memtrack@1.0-impl \
    android.hardware.memtrack@1.0-service \
    vendor.display.config@1.3 \
    vendor.display.config@1.3.vendor

# DRM
PRODUCT_PACKAGES += \
    android.hardware.drm@1.0-impl:64 \
    android.hardware.drm@1.0-service \
    android.hardware.drm@1.3-service.clearkey

# Filesystem
PRODUCT_PACKAGES += \
    fs_config_files

# GPS: stock Kyocera 32-bit stack, see kyf42-gps.mk
PRODUCT_PACKAGES += \
    libavservices_minijail.vendor \
    libwifi-hal-ctrl

$(call inherit-product, device/kyocera/kyf42/kyf42-gps.mk)

# Healthd
PRODUCT_PACKAGES += \
    android.hardware.health@2.1-impl:64 \
    android.hardware.health@2.1-impl.recovery \
    android.hardware.health@2.1-service

# HIDL
PRODUCT_PACKAGES += \
    libhidltransport \
    libhidltransport.vendor \
    libhwbinder \
    libhwbinder.vendor

# HW crypto
PRODUCT_PACKAGES += \
    vendor.qti.hardware.cryptfshw@1.0-service-qti.qsee

# IMS
PRODUCT_PACKAGES += \
    ims-ext-common \
    ims_ext_common.xml

# IPA Manager
PRODUCT_PACKAGES += \
    ipacm \
    IPACM_cfg.xml

# IRQ balance
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/msm_irqbalance.conf:$(TARGET_COPY_OUT_VENDOR)/etc/msm_irqbalance.conf

# IRSC
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/sec_config:$(TARGET_COPY_OUT_VENDOR)/etc/sec_config

# Kernel
PRODUCT_OTA_ENFORCE_VINTF_KERNEL_REQUIREMENTS := true

# Lights: Kyocera 32-bit stack from stock vendor (proprietary-files.txt)

# Media
PRODUCT_COPY_FILES += \
    frameworks/av/media/libstagefright/data/media_codecs_google_audio.xml:$(TARGET_COPY_OUT_VENDOR)/etc/media_codecs_google_audio.xml \
    frameworks/av/media/libstagefright/data/media_codecs_google_telephony.xml:$(TARGET_COPY_OUT_VENDOR)/etc/media_codecs_google_telephony.xml \
    frameworks/av/media/libstagefright/data/media_codecs_google_video_le.xml:$(TARGET_COPY_OUT_VENDOR)/etc/media_codecs_google_video_le.xml \
    $(LOCAL_PATH)/configs/media_codecs.xml:$(TARGET_COPY_OUT_VENDOR)/etc/media_codecs.xml \
    $(LOCAL_PATH)/configs/media_codecs_performance.xml:$(TARGET_COPY_OUT_VENDOR)/etc/media_codecs_performance.xml \
    $(LOCAL_PATH)/configs/media_profiles_V1_0.xml:$(TARGET_COPY_OUT_VENDOR)/etc/media_profiles_V1_0.xml

# OMX
PRODUCT_PACKAGES += \
    libc2dcolorconvert \
    libmm-omxcore \
    libOmxAacEnc \
    libOmxAmrEnc \
    libOmxCore \
    libOmxEvrcEnc \
    libOmxQcelp13Enc \
    libOmxVdec \
    libOmxVenc \
    libstagefrighthw

# Permissions
PRODUCT_COPY_FILES += \
    frameworks/native/data/etc/android.hardware.camera.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.camera.xml \
    frameworks/native/data/etc/android.hardware.bluetooth.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.bluetooth.xml \
    frameworks/native/data/etc/android.hardware.bluetooth_le.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.bluetooth_le.xml \
    frameworks/native/data/etc/android.hardware.camera.front.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.camera.front.xml \
    frameworks/native/data/etc/android.hardware.location.gps.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.location.gps.xml \
    frameworks/native/data/etc/android.hardware.opengles.aep.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.opengles.aep.xml \
    frameworks/native/data/etc/android.hardware.sensor.accelerometer.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.sensor.accelerometer.xml \
    frameworks/native/data/etc/android.hardware.sensor.light.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.sensor.light.xml \
    frameworks/native/data/etc/android.hardware.sensor.proximity.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.sensor.proximity.xml \
    frameworks/native/data/etc/android.hardware.telephony.gsm.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.telephony.gsm.xml \
    frameworks/native/data/etc/android.hardware.telephony.ims.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.telephony.ims.xml \
    frameworks/native/data/etc/android.hardware.usb.accessory.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.usb.accessory.xml \
    frameworks/native/data/etc/android.hardware.usb.host.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.usb.host.xml \
    frameworks/native/data/etc/android.hardware.wifi.direct.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.wifi.direct.xml \
    frameworks/native/data/etc/android.hardware.wifi.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.wifi.xml \
    frameworks/native/data/etc/android.hardware.wifi.passpoint.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.wifi.passpoint.xml \
    frameworks/native/data/etc/android.software.ipsec_tunnels.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.software.ipsec_tunnels.xml \
    frameworks/native/data/etc/android.software.midi.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.software.midi.xml \
    frameworks/native/data/etc/android.software.sip.voip.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.software.sip.voip.xml

PRODUCT_COPY_FILES += \
    frameworks/native/data/etc/android.hardware.vulkan.compute-0.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.vulkan.compute.xml \
    frameworks/native/data/etc/android.hardware.vulkan.level-0.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.vulkan.level.xml \
    frameworks/native/data/etc/android.hardware.vulkan.version-1_1.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.vulkan.version.xml \
    frameworks/native/data/etc/android.software.vulkan.deqp.level-2019-03-01.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.software.vulkan.deqp.level.xml

# Power
PRODUCT_PACKAGES += \
    android.hardware.power-service-qti \
    vendor.qti.hardware.perf@2.0 \
    vendor.qti.hardware.perf@2.0.vendor

# Protobuf
PRODUCT_PACKAGES += \
    libprotobuf-cpp-full-vendorcompat \
    libprotobuf-cpp-lite-vendorcompat

# Public Libraries
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/powerhint.xml:$(TARGET_COPY_OUT_VENDOR)/etc/powerhint.xml

# QMI
PRODUCT_PACKAGES += \
    libjson

# QTI
PRODUCT_PACKAGES += \
    libqti_vndfwk_detect \
    libvndfwk_detect_jni.qti \
    libvndfwk_detect_jni.qti.vendor

PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/telephony_system-ext_privapp-permissions-qti.xml:$(TARGET_COPY_OUT_SYSTEM_EXT)/etc/permissions/telephony_system-ext_privapp-permissions-qti.xml \
    $(LOCAL_PATH)/configs/qti_whitelist.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/sysconfig/qti_whitelist.xml

# RIL
PRODUCT_PACKAGES += \
    CarrierConfigOverlay \
    librmnetctl \
    libsensorndkbridge \
    qti-telephony-hidl-wrapper \
    qti_telephony_hidl_wrapper.xml \
    qti-telephony-utils \
    qti_telephony_utils.xml

# Ramdisk
PRODUCT_PACKAGES += \
    fstab.qcom \
    init.msm.usb.configfs.rc \
    init.oem.rc \
    init.qcom.rc \
    init.recovery.qcom.rc \
    init.target.rc \
    ueventd.qcom.rc

PRODUCT_PACKAGES += \
    init.qcom.early_boot.sh \
    init.qcom.post_boot.sh \
    init.qcom.sh

# Recovery

TARGET_RECOVERY_DENSITY := hdpi

# RenderScript
PRODUCT_PACKAGES += \
    android.hardware.renderscript@1.0-impl

# Seccomp policy
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/seccomp/mediacodec-seccomp.policy:$(TARGET_COPY_OUT_VENDOR)/etc/seccomp_policy/mediacodec.policy

# Sensors: Kyocera's complete 32-bit stack (service + impl + HAL) comes from
# the stock vendor as a bridge, see proprietary-files.txt

# Shims
PRODUCT_PACKAGES += \
    libcutils_shim \
    libmemset_shim \
    libqsapshim

# Soong namespaces
PRODUCT_SOONG_NAMESPACES += \
    $(LOCAL_PATH)

# Telephony
PRODUCT_PACKAGES += \
    telephony-ext

PRODUCT_BOOT_JARS += \
    telephony-ext

# Tethering
PRODUCT_PACKAGES += \
    TetheringConfigOverlay

# Thermal
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/thermal-engine.conf:$(TARGET_COPY_OUT_VENDOR)/etc/thermal-engine.conf

# Trust HAL
PRODUCT_PACKAGES += \
    vendor.lineage.trust@1.0-service

# USB
PRODUCT_PACKAGES += \
    android.hardware.usb@1.0-service.basic

# K10w: vibration with strength
PRODUCT_PACKAGES += android.hardware.vibrator@1.0-service.pony PonyVibration

# Wifi
PRODUCT_PACKAGES += \
    libwpa_client \
    libqsap_sdk \
    wcnss_service \
    WifiOverlay

PRODUCT_PACKAGES += \
    hostapd \
    wpa_supplicant \
    wpa_supplicant.conf

PRODUCT_PACKAGES += \
    android.hardware.wifi@1.0-service

PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/wifi/WCNSS_cfg.dat:$(TARGET_COPY_OUT_VENDOR)/firmware/wlan/prima/WCNSS_cfg.dat \
    $(LOCAL_PATH)/wifi/p2p_supplicant_overlay.conf:$(TARGET_COPY_OUT_VENDOR)/etc/wifi/p2p_supplicant_overlay.conf \
    $(LOCAL_PATH)/wifi/wpa_supplicant_overlay.conf:$(TARGET_COPY_OUT_VENDOR)/etc/wifi/wpa_supplicant_overlay.conf \
    $(LOCAL_PATH)/wifi/WCNSS_wlan_dictionary.dat:$(TARGET_COPY_OUT_VENDOR)/etc/wifi/WCNSS_wlan_dictionary.dat
# WCNSS_qcom_cfg.ini / WCNSS_qcom_wlan_nv.bin: KYF42 calibration, from proprietary-files.txt

#
# ===================== KYF42-specific =====================
#

# Android Go / low RAM (1 GB). 64-bit first, 32-bit apps still allowed.
$(call inherit-product, $(SRC_TARGET_DIR)/product/go_defaults.mk)
PRODUCT_PROPERTY_OVERRIDES += \
    ro.config.low_ram=true \
    ro.sf.lcd_density=240 \
    ro.lmk.critical_upgrade=true \
    ro.lmk.upgrade_pressure=40 \
    ro.lmk.downgrade_pressure=60 \
    ro.lmk.kill_heaviest_task=false \
    ro.lmk.medium=800 \
    ro.lmk.critical=0 \
    ro.lmk.use_minfree_levels=false

# zram for swap (kernel has CONFIG_ZRAM)
PRODUCT_PROPERTY_OVERRIDES += \
    ro.zram.mark_idle_delay_mins=60 \
    ro.zram.first_wb_delay_mins=1440

# Kyocera sensor hub HAL module name
PRODUCT_PROPERTY_OVERRIDES += \
    ro.hardware.sensors=msm8937_32go

# Camera: 32-bit provider for Kyocera's 32-bit camera HAL
PRODUCT_PACKAGES += \
    android.hardware.camera.provider@2.4-impl:32 \
    android.hardware.camera.provider@2.4-service \
    camera.device@1.0-impl:32 \
    camera.device@3.2-impl:32

# Flip phone: hardware keys, no touchscreen
PRODUCT_CHARACTERISTICS := nosdcard
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/keylayout/gpio-keys.kl:$(TARGET_COPY_OUT_VENDOR)/usr/keylayout/gpio-keys.kl \
    $(LOCAL_PATH)/keylayout/matrix-keypad.kl:$(TARGET_COPY_OUT_VENDOR)/usr/keylayout/matrix-keypad.kl \
    $(LOCAL_PATH)/keylayout/qpnp_pon.kl:$(TARGET_COPY_OUT_VENDOR)/usr/keylayout/qpnp_pon.kl

# KYF42 init (Wi-Fi, keypad pointer, outer display, Kyocera nodes)
PRODUCT_PACKAGES += \
    init.kyf42.rc

# Proprietary files: generic Qualcomm msm8937 64-bit set (TheMuppets, Motorola builds)
# plus the Kyocera-only pieces extracted from the KYF42 itself
$(call inherit-product, vendor/motorola/msm8937-common/msm8937-common-vendor.mk)
$(call inherit-product, vendor/kyocera/kyf42/kyf42-vendor.mk)

# Prima (built into the kernel) loads its config from wlan/prima/
PRODUCT_COPY_FILES += \
    vendor/kyocera/kyf42/proprietary/vendor/etc/wifi/WCNSS_qcom_cfg.ini:$(TARGET_COPY_OUT_VENDOR)/firmware/wlan/prima/WCNSS_qcom_cfg.ini
# K11a: WCNSS_qcom_wlan_nv.bin is only a link there, made in Android.mk
PRODUCT_SHIPPING_API_LEVEL := 29

# Fit the 1000 MB system partition
PRODUCT_PACKAGES += RemovePackages
DONT_UNCOMPRESS_PRIV_APPS_DEXS := true
TARGET_FACE_UNLOCK_SUPPORTED := false
PRODUCT_MINIMIZE_JAVA_DEBUG_INFO := true

# Bring-up: pre-authorize the build host's adb key (userdebug only)
# K10h: never in a public build, it would let that computer into every phone
ifneq ($(if $(filter true,$(PONY_PUBLIC)),,$(wildcard device/kyocera/kyf42/adb_keys)),)
PRODUCT_ADB_KEYS := device/kyocera/kyf42/adb_keys
endif


# Kyocera's own rmt_storage/tftp_server (32-bit) and their vendor libs
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/prebuilt/rmt/bin/rmt_storage:$(TARGET_COPY_OUT_VENDOR)/bin/rmt_storage \
    device/kyocera/kyf42/prebuilt/rmt/bin/tftp_server:$(TARGET_COPY_OUT_VENDOR)/bin/tftp_server \
    device/kyocera/kyf42/prebuilt/rmt/lib/libqmi_csi.so:$(TARGET_COPY_OUT_VENDOR)/lib/libqmi_csi.so \
    device/kyocera/kyf42/prebuilt/rmt/lib/libqmi_common_so.so:$(TARGET_COPY_OUT_VENDOR)/lib/libqmi_common_so.so \
    device/kyocera/kyf42/prebuilt/rmt/lib/libmdmdetect.so:$(TARGET_COPY_OUT_VENDOR)/lib/libmdmdetect.so \
    device/kyocera/kyf42/prebuilt/rmt/lib/libqsocket.so:$(TARGET_COPY_OUT_VENDOR)/lib/libqsocket.so \
    device/kyocera/kyf42/prebuilt/rmt/lib/libqrtr.so:$(TARGET_COPY_OUT_VENDOR)/lib/libqrtr.so \
    device/kyocera/kyf42/prebuilt/rmt/lib/libqmi_encdec.so:$(TARGET_COPY_OUT_VENDOR)/lib/libqmi_encdec.so \


# Kyocera's stock keymaster 4 / gatekeeper / qseecomd (32-bit) and their libs
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/prebuilt/km/bin/qseecomd:$(TARGET_COPY_OUT_VENDOR)/bin/qseecomd \
    device/kyocera/kyf42/prebuilt/km/bin/hw/android.hardware.keymaster@4.0-service-qti:$(TARGET_COPY_OUT_VENDOR)/bin/hw/android.hardware.keymaster@4.0-service-qti \
    device/kyocera/kyf42/prebuilt/km/bin/hw/android.hardware.gatekeeper@1.0-service-qti:$(TARGET_COPY_OUT_VENDOR)/bin/hw/android.hardware.gatekeeper@1.0-service-qti \
    device/kyocera/kyf42/prebuilt/km/lib/hw/android.hardware.gatekeeper@1.0-impl-qti.so:$(TARGET_COPY_OUT_VENDOR)/lib/hw/android.hardware.gatekeeper@1.0-impl-qti.so \
    device/kyocera/kyf42/prebuilt/km/lib/hw/gatekeeper.msm8937.so:$(TARGET_COPY_OUT_VENDOR)/lib/hw/gatekeeper.msm8937.so \
    device/kyocera/kyf42/prebuilt/km/etc/init/android.hardware.keymaster@4.0-service-qti.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/android.hardware.keymaster@4.0-service-qti.rc \
    device/kyocera/kyf42/prebuilt/km/etc/init/android.hardware.gatekeeper@1.0-service-qti.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/android.hardware.gatekeeper@1.0-service-qti.rc \
    device/kyocera/kyf42/prebuilt/km/lib/libQSEEComAPI.so:$(TARGET_COPY_OUT_VENDOR)/lib/libQSEEComAPI.so \
    device/kyocera/kyf42/prebuilt/km/lib/libdrmfs.so:$(TARGET_COPY_OUT_VENDOR)/lib/libdrmfs.so \
    device/kyocera/kyf42/prebuilt/km/lib/libqtikeymaster4.so:$(TARGET_COPY_OUT_VENDOR)/lib/libqtikeymaster4.so \
    device/kyocera/kyf42/prebuilt/km/lib/libkeymasterdeviceutils.so:$(TARGET_COPY_OUT_VENDOR)/lib/libkeymasterdeviceutils.so \
    device/kyocera/kyf42/prebuilt/km/lib/libdiag.so:$(TARGET_COPY_OUT_VENDOR)/lib/libdiag.so \
    device/kyocera/kyf42/prebuilt/km/lib/libkeymasterutils.so:$(TARGET_COPY_OUT_VENDOR)/lib/libkeymasterutils.so \


# qseecomd's dlopen'd listener libs
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/prebuilt/km/lib/libdrmtime.so:$(TARGET_COPY_OUT_VENDOR)/lib/libdrmtime.so \
    device/kyocera/kyf42/prebuilt/km/lib/libGPreqcancel.so:$(TARGET_COPY_OUT_VENDOR)/lib/libGPreqcancel.so \
    device/kyocera/kyf42/prebuilt/km/lib/libqisl.so:$(TARGET_COPY_OUT_VENDOR)/lib/libqisl.so \
    device/kyocera/kyf42/prebuilt/km/lib/librpmb.so:$(TARGET_COPY_OUT_VENDOR)/lib/librpmb.so \
    device/kyocera/kyf42/prebuilt/km/lib/libsecureui.so:$(TARGET_COPY_OUT_VENDOR)/lib/libsecureui.so \
    device/kyocera/kyf42/prebuilt/km/lib/libssd.so:$(TARGET_COPY_OUT_VENDOR)/lib/libssd.so \
    device/kyocera/kyf42/prebuilt/km/lib/libtime_genoff.so:$(TARGET_COPY_OUT_VENDOR)/lib/libtime_genoff.so \
    device/kyocera/kyf42/prebuilt/km/lib/libGPreqcancel_svc.so:$(TARGET_COPY_OUT_VENDOR)/lib/libGPreqcancel_svc.so \
    device/kyocera/kyf42/prebuilt/km/lib/libStDrvInt.so:$(TARGET_COPY_OUT_VENDOR)/lib/libStDrvInt.so \
    device/kyocera/kyf42/prebuilt/km/lib/libsecureui_svcsock.so:$(TARGET_COPY_OUT_VENDOR)/lib/libsecureui_svcsock.so \
    device/kyocera/kyf42/prebuilt/km/lib/vendor.display.config@1.0.so:$(TARGET_COPY_OUT_VENDOR)/lib/vendor.display.config@1.0.so \
    device/kyocera/kyf42/prebuilt/km/lib/vendor.qti.hardware.tui_comm@1.0.so:$(TARGET_COPY_OUT_VENDOR)/lib/vendor.qti.hardware.tui_comm@1.0.so \


# base_system.mk forces zygote32; override from vendor/build.prop (loaded later)
PRODUCT_PROPERTY_OVERRIDES += ro.zygote=zygote64_32

# Adreno 308 is GLES 3.0, blur shaders need 3.1
PRODUCT_PROPERTY_OVERRIDES += ro.surface_flinger.supports_background_blur=0 persist.sys.sf.disable_blurs=1

# stock sets this; lets the EGL loader find the Adreno driver directly
PRODUCT_PROPERTY_OVERRIDES += ro.hardware.egl=adreno

# Bring-up: no Rescue Party resets during crash loops
PRODUCT_PROPERTY_OVERRIDES += persist.sys.disable_rescue=true

# kyf42 keypad: center key as DPAD_CENTER
PRODUCT_COPY_FILES += device/kyocera/kyf42/keylayout/matrix_keypad.kl:$(TARGET_COPY_OUT_VENDOR)/usr/keylayout/matrix_keypad.kl

# kyf42: Android 9+ rild reads vendor.rild.libpath (old rild.libpath is ignored)
PRODUCT_PROPERTY_OVERRIDES += \
    vendor.rild.libpath=/vendor/lib64/libril-qc-qmi-1.so

# kyf42: stock audio policy includes /vendor/etc/a2dp_audio_policy_configuration.xml; back it with the BT audio HAL module
PRODUCT_COPY_FILES += \
    frameworks/av/services/audiopolicy/config/bluetooth_audio_policy_configuration.xml:$(TARGET_COPY_OUT_VENDOR)/etc/a2dp_audio_policy_configuration.xml


# kyf42: modem uses VoiceMMode1 (vsid 0x11C05000) for CS calls
PRODUCT_PROPERTY_OVERRIDES += \
    vendor.audio.feature.multi_voice_session.enable=true

# K11g: a new phone starts in the Flipped theme: its font and highlight. The accent is on by default in
# OverlayManagerServiceImpl, pony_theme in SettingsProvider, the rest is Kisekae's Looks.firstLook()
PRODUCT_PRODUCT_PROPERTIES += \
    persist.sys.pony.font=droid \
    persist.sys.ponydroidos.focus_color=FFD21F

# Stock Kyocera assets: sounds, wallpapers, stickers
ifneq ($(PONY_PUBLIC),true)
$(call inherit-product, device/kyocera/kyf42/kyf42-sounds.mk)
$(call inherit-product, device/kyocera/kyf42/kyf42-stickers.mk)
endif
$(call inherit-product, device/kyocera/kyf42/kyf42-appicons.mk)   # K8k: app icon packs
# K8l: Pony Checkup
PRODUCT_PACKAGES += PonyCheckup
PRODUCT_PACKAGES += PonyUpdate   # K9d: System updates
PRODUCT_PACKAGES += PonyCalculator   # K10o: replaces ExactCalculator
PRODUCT_PACKAGES += PonyClock PonyCalendar PonyRecorder   # K10q: replace DeskClock, Etar and Recorder
PRODUCT_PACKAGES += PonyFiles PonyReader   # K10t: Files replaces DocumentsUI, Reader shows documents
PRODUCT_PACKAGES += PonyContacts   # K10u: replaces Contacts
PRODUCT_PACKAGES += PonyMessages PonyPhone PonyMusic   # K10v: replace Messaging, the Dialer except its call screen, and Music
PRODUCT_PACKAGES += PonyLauncherKitKat PonyLauncherDonut   # K9f: era launchers
PRODUCT_PACKAGES += PonyLauncherGingerbread PonyLauncherICS PonyLauncherLollipop PonyLauncherNougat   # K9h: the other era homes
PRODUCT_PACKAGES += PonyWidgets   # K9j: our widgets
# K9k: init plays the shutdown animation
# K9o: the boot animation may set the media volume for its sound
PRODUCT_COPY_FILES += device/kyocera/kyf42/ponydroidos/permissions/ponydroid-bootanim-perms.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/ponydroid-bootanim-perms.xml
PRODUCT_PRODUCT_PROPERTIES += ro.init.shutdown_animation=true
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/ponydroidos/permissions/privapp-permissions-ponycheckup.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/privapp-permissions-ponycheckup.xml
# K8l: system-side one-time defaults
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/ponydroidos/defaults/ponydefaults.sh:$(TARGET_COPY_OUT_SYSTEM)/bin/ponydefaults.sh \
    device/kyocera/kyf42/ponydroidos/defaults/ponydefaults.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydefaults.rc
ifeq ($(PONY_PUBLIC),true)
PRODUCT_PACKAGES += PonyWallpapersPublic
PRODUCT_PRODUCT_PROPERTIES += \
    ro.config.ringtone=Atria.ogg \
    ro.config.notification_sound=Ariel.ogg \
    ro.config.alarm_alert=Osmium.ogg
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/pointers-public/skins.txt:$(TARGET_COPY_OUT_SYSTEM)/media/ponydroidos/pointers/skins.txt \
    frameworks/base/data/sounds/effects/ogg/Effect_Tick.ogg:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_tick.ogg \
    frameworks/base/data/sounds/effects/ogg/Unlock.ogg:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_unlock.ogg
else
PRODUCT_PACKAGES += KYF42Wallpapers PonyGpsTest
PRODUCT_PRODUCT_PROPERTIES += \
    ro.config.ringtone=02_rt.mp3 \
    ro.config.notification_sound=03_nt.mp3 \
    ro.config.alarm_alert=01_al_alarm01.mp3
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/sounds/kyocera_shutter.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/kyocera_shutter.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/kyocera_shutter_loud.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/kyocera_shutter_loud.ogg
endif
# in public builds too: Pony Camera and the widgets get their permissions from this file
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/PonyGpsTest/ponydroid-default-permissions.xml:$(TARGET_COPY_OUT_PRODUCT)/etc/default-permissions/ponydroid-default-permissions.xml

# PonyDroidOS boot animations
$(call inherit-product, device/kyocera/kyf42/kyf42-bootanims.mk)   # K10h: honours PONY_PUBLIC

# PonyDroidOS outer screen / side LED / side key
PRODUCT_PACKAGES += PonyOuterLab
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/outer/kyf42-outer-perms.sh:$(TARGET_COPY_OUT_SYSTEM)/bin/kyf42-outer-perms.sh \
    device/kyocera/kyf42/outer/kyf42-outer-perms.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/kyf42-outer-perms.rc

# PonyDroidOS round 4a: removals + first-boot defaults
PRODUCT_PACKAGES += PonyDroidOSRemove
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/ponydroidos/ponydroidos-firstboot.sh:$(TARGET_COPY_OUT_SYSTEM)/bin/ponydroidos-firstboot.sh \
    device/kyocera/kyf42/ponydroidos/ponydroidos-firstboot.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-firstboot.rc

# PonyDroidOS round 4e: preloaded C9 (fork) and TT9
PRODUCT_PACKAGES += PonyC9 EquestrianT9   # K10r: our keyboard

# PonyDroidOS round 7: GPS daemon folders
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/ponydroidos/ponydroidos-gps.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/ponydroidos-gps.rc

# PonyDroidOS round 9: always-on light HAL (replaces the lazy one by name)
PRODUCT_PACKAGES += android.hardware.light@2.0-service.pony

# PonyDroidOS round 9: memory tuning
PRODUCT_COPY_FILES += $(LOCAL_PATH)/ponydroidos/ram/ponydroidos-ram.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-ram.rc

# PonyDroidOS round 9: fully compile the apps that never stop running
PRODUCT_DEXPREOPT_SPEED_APPS += SystemUI Launcher3QuickStep TeleService Settings PonyOuterLab PonyC9 PonyPhone PonyMessages
PRODUCT_PROPERTY_OVERRIDES += dalvik.vm.madvise-random=true

# PonyDroidOS round 11
ifneq ($(PONY_PUBLIC),true)
PRODUCT_PACKAGES += ponyuevent
endif
PRODUCT_PACKAGES += ponyfailsafe   # K10g: failsafe mode
# K10g: pointer skins for Pony Pointer
PRODUCT_COPY_FILES += $(foreach f,$(filter-out $(if $(filter true,$(PONY_PUBLIC)),%/kyocera.png %/kyocera_hand.png %/kyocera_web.png %/kyocera_web_hand.png %/skins.txt),$(wildcard device/kyocera/kyf42/ponydroidos/pointers/*)),$(f):$(TARGET_COPY_OUT_SYSTEM)/media/ponydroidos/pointers/$(notdir $(f)))
# lmkd runs on PSI now; per-app memory cgroups only cost slab and per-CPU counters
PRODUCT_PROPERTY_OVERRIDES += ro.config.per_app_memcg=false

# PonyDroidOS round 12: thermals
PRODUCT_COPY_FILES += $(LOCAL_PATH)/ponydroidos/thermal/ponydroidos-thermal.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/ponydroidos-thermal.rc

# K9y: the boot log on the outer screen
PRODUCT_PACKAGES += ponyouterlog
# K10b: vendor daemons for missing hardware, stopped
PRODUCT_COPY_FILES += device/kyocera/kyf42/ponydroidos/init/ponydroidos-prune.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-prune.rc
# K10b: hardware this phone lacks
PRODUCT_COPY_FILES += device/kyocera/kyf42/ponydroidos/permissions/ponydroidos-nohw.xml:$(TARGET_COPY_OUT_PRODUCT)/etc/sysconfig/ponydroidos-nohw.xml
# PonyDroidOS K1: Tweaks app + boot-time apply
PRODUCT_PACKAGES += PonyTweaks
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/tweaks/ponydroidos-tweaks.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-tweaks.rc \
    $(LOCAL_PATH)/ponydroidos/tweaks/ponyzram.sh:$(TARGET_COPY_OUT_SYSTEM)/etc/ponyzram.sh
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/tweaks/ponyouterboot.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponyouterboot.rc \
    $(LOCAL_PATH)/ponydroidos/tweaks/ponyouterboot.sh:$(TARGET_COPY_OUT_SYSTEM)/etc/ponyouterboot.sh   # K9g: outer handshake

# PonyDroidOS K2: Kyocera sounds (lid, charger, unlock, tick)
ifneq ($(PONY_PUBLIC),true)
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/sounds/kc_lid_open.mp3:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_lid_open.mp3 \
    $(LOCAL_PATH)/ponydroidos/sounds/kc_lid_close.mp3:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_lid_close.mp3 \
    $(LOCAL_PATH)/ponydroidos/sounds/kc_charge_on.mp3:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_charge_on.mp3 \
    $(LOCAL_PATH)/ponydroidos/sounds/kc_charge_off.mp3:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_charge_off.mp3 \
    $(LOCAL_PATH)/ponydroidos/sounds/kc_unlock.ogg:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_unlock.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/kc_tick.ogg:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_tick.ogg
endif
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/sounds/screenshot.ogg:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_screenshot.ogg

# PonyDroidOS K4b: retro key tones
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_1.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_1.wav \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_2.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_2.wav \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_3.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_3.wav \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_4.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_4.wav \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_5.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_5.wav \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_6.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_6.wav \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_7.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_7.wav \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_8.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_8.wav \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_9.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_9.wav \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_star.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_star.wav \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_0.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_0.wav \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_pound.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_pound.wav \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_retro_nav.wav:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_retro_nav.wav

# PonyDroidOS K5a: exFAT tools for vold
PRODUCT_PACKAGES += \
    fsck.exfat \
    mkfs.exfat

# PonyDroidOS K4g: louder Android key tones, bug report
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/bugreport/ponybugreport:$(TARGET_COPY_OUT_SYSTEM)/bin/ponybugreport \
    $(LOCAL_PATH)/ponydroidos/bugreport/ponydroidos-bugreport.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-bugreport.rc

# PonyDroidOS K5b: louder Android key tones
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_android_standard.ogg:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_android_standard.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/pony_android_spacebar.ogg:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/pony_android_spacebar.ogg

# PonyDroidOS K6a: lmkd gives a heavy foreground app more room; performance mode
PRODUCT_PROPERTY_OVERRIDES += \
    ro.lmk.swap_free_low_percentage=5 \
    ro.lmk.thrashing_limit=60 \
    ro.lmk.thrashing_limit_decay=30
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/perf/ponyperf.sh:$(TARGET_COPY_OUT_SYSTEM)/etc/ponyperf.sh \
    $(LOCAL_PATH)/ponydroidos/perf/ponydroidos-perf.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-perf.rc

# PonyDroidOS K6b: app first-launch defaults
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/appdefaults/InfinityLoop1309.NewPipeEnhanced.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/ponydroidos/appdefaults/InfinityLoop1309.NewPipeEnhanced.xml \
    $(LOCAL_PATH)/ponydroidos/appdefaults/org.polymorphicshade.tubular.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/ponydroidos/appdefaults/org.polymorphicshade.tubular.xml \
    $(LOCAL_PATH)/ponydroidos/appdefaults/org.schabi.newpipe.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/ponydroidos/appdefaults/org.schabi.newpipe.xml

# PonyDroidOS K6g: USB DAC hardware volume
PRODUCT_PACKAGES += tinymix
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/dac/ponydac.sh:$(TARGET_COPY_OUT_SYSTEM)/etc/ponydac.sh \
    $(LOCAL_PATH)/ponydroidos/dac/ponydroidos-dac.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-dac.rc

# PonyDroidOS K6g: fuel gauge daemon
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/vmbms/vm_bms:$(TARGET_COPY_OUT_VENDOR)/bin/vm_bms \
    $(LOCAL_PATH)/ponydroidos/vmbms/ponydroidos-vmbms.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/ponydroidos-vmbms.rc

# PonyDroidOS K6h: battery care switch
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/battcare/ponydroidos-battcare.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-battcare.rc
# K11h-care: off until it is switched on in Tweaks. Without a value the driver takes -1 for on and stops at 85 %
PRODUCT_PROPERTY_OVERRIDES += persist.vendor.batt_care.mode=0

# PonyDroidOS K6h: sensors daemon
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/sensors/sensors.qti:$(TARGET_COPY_OUT_VENDOR)/bin/sensors.qti \
    $(LOCAL_PATH)/ponydroidos/sensors/ponydroidos-sensors.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/ponydroidos-sensors.rc

# PonyDroidOS K6i: sensors switch file
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/sensors/ponydroidos-sensors-enable.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-sensors-enable.rc

# PonyDroidOS K6k: sensor HAL starts after the sensors daemon
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/sensors/android.hardware.sensors@1.0-service-pony.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/android.hardware.sensors@1.0-service-pony.rc

# PonyDroidOS K7a: outer screen fonts (SIL Open Font License)
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/fonts/DSEG14-Classic.ttf:$(TARGET_COPY_OUT_PRODUCT)/fonts/DSEG14-Classic.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/DSEG7-Classic.ttf:$(TARGET_COPY_OUT_PRODUCT)/fonts/DSEG7-Classic.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/PonyGothic16.ttf:$(TARGET_COPY_OUT_PRODUCT)/fonts/PonyGothic16.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/Doto.ttf:$(TARGET_COPY_OUT_PRODUCT)/fonts/Doto.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/Silkscreen.ttf:$(TARGET_COPY_OUT_PRODUCT)/fonts/Silkscreen.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/VT323.ttf:$(TARGET_COPY_OUT_PRODUCT)/fonts/VT323.ttf

# PonyDroidOS K7h: full clocks while booting
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/init/ponydroidos-bootboost.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-bootboost.rc

# PonyDroidOS K7i: optional PonyMincho system font, Kisekae
PRODUCT_PACKAGES += PonySetup
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/fonts/PonyMincho-Regular.ttf:$(TARGET_COPY_OUT_SYSTEM)/fonts/PonyMincho-Regular.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/PonyMincho-Bold.ttf:$(TARGET_COPY_OUT_SYSTEM)/fonts/PonyMincho-Bold.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/ipam.ttf:$(TARGET_COPY_OUT_SYSTEM)/fonts/ipam.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/IPA_Font_License.txt:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-licenses/IPA_Font_License.txt \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-pony.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-pony.xml \
    $(LOCAL_PATH)/ponydroidos/permissions/privapp-permissions-ponysetup.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/privapp-permissions-ponysetup.xml \
    $(LOCAL_PATH)/ponydroidos/init/ponydroidos-fonts.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-fonts.rc

# PonyDroidOS K8a: PonyPixel for the outer screen (SIL Open Font License, our own design)
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/fonts/PonyPixel.ttf:$(TARGET_COPY_OUT_PRODUCT)/fonts/PonyPixel.ttf

# PonyDroidOS K8b: status bar icon packs (Kisekae), PonyPixel in /system/fonts
PRODUCT_PACKAGES += \
    PonyIconsGarakei2005Android \
    PonyIconsGarakei2005SystemUI \
    PonyIconsGarakei2010Android \
    PonyIconsGarakei2010SystemUI
ifneq ($(PONY_PUBLIC),true)
PRODUCT_PACKAGES += PonyIconsKyf42Android PonyIconsKyf42SystemUI
endif
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/fonts/PonyPixel.ttf:$(TARGET_COPY_OUT_SYSTEM)/fonts/PonyPixel.ttf

# PonyDroidOS K8c: Pony accent palette
PRODUCT_PACKAGES += \
    PonyAccentCherry \
    PonyAccentCoral \
    PonyAccentCrimson \
    PonyAccentGraphite \
    PonyAccentInk \
    PonyAccentPonyred \
    PonyAccentRose \
    PonyAccentWine

# PonyDroidOS K8f: classic Android (AOSP, Apache 2.0): status bar packs, accents, fonts, wallpapers
PRODUCT_PACKAGES += \
    PonyAccentFlipyellow \
    PonyAccentGborange \
    PonyAccentGoogleblue \
    PonyAccentHoloblue \
    PonyAccentLpteal \
    PonyAccentYoupurple \
    PonyIconsAndroid10Android \
    PonyIconsAndroid10SystemUI \
    PonyIconsAndroid13Android \
    PonyIconsAndroid13SystemUI \
    PonyIconsAndroid16Android \
    PonyIconsAndroid16SystemUI \
    PonyIconsAndroid16bAndroid \
    PonyIconsAndroid16bSystemUI \
    PonyIconsAndroid22Android \
    PonyIconsAndroid22SystemUI \
    PonyIconsAndroid23Android \
    PonyIconsAndroid23SystemUI \
    PonyIconsAndroid32Android \
    PonyIconsAndroid32SystemUI \
    PonyIconsAndroid40Android \
    PonyIconsAndroid40SystemUI \
    PonyIconsAndroid44Android \
    PonyIconsAndroid44SystemUI \
    PonyIconsAndroid51Android \
    PonyIconsAndroid51SystemUI \
    PonyIconsAndroid71Android \
    PonyIconsAndroid71SystemUI \
    PonyIconsAndroid90Android \
    PonyIconsAndroid90SystemUI
# K9z: buttons, switches and dialogs of each Android version
PRODUCT_PACKAGES += \
    PonyControlsA22 \
    PonyControlsA22c \
    PonyControlsA23 \
    PonyControlsA23c \
    PonyControlsA40 \
    PonyControlsA44 \
    PonyControlsA51
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/fonts/DroidSans.ttf:$(TARGET_COPY_OUT_SYSTEM)/fonts/DroidSans.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/DroidSans-Bold.ttf:$(TARGET_COPY_OUT_SYSTEM)/fonts/DroidSans-Bold.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/Roboto2011-Regular.ttf:$(TARGET_COPY_OUT_SYSTEM)/fonts/Roboto2011-Regular.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/Roboto2011-Bold.ttf:$(TARGET_COPY_OUT_SYSTEM)/fonts/Roboto2011-Bold.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-droid.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-droid.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-roboto2011.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-roboto2011.xml \
    $(LOCAL_PATH)/ponydroidos/wallpapers/NOTICE.txt:$(TARGET_COPY_OUT_PRODUCT)/media/wallpapers/pony/NOTICE.txt \
    $(LOCAL_PATH)/ponydroidos/wallpapers/android-12.png:$(TARGET_COPY_OUT_PRODUCT)/media/wallpapers/pony/android-12.png \
    $(LOCAL_PATH)/ponydroidos/wallpapers/android-1x.jpg:$(TARGET_COPY_OUT_PRODUCT)/media/wallpapers/pony/android-1x.jpg \
    $(LOCAL_PATH)/ponydroidos/wallpapers/android-3x.jpg:$(TARGET_COPY_OUT_PRODUCT)/media/wallpapers/pony/android-3x.jpg \
    $(LOCAL_PATH)/ponydroidos/wallpapers/android-40.jpg:$(TARGET_COPY_OUT_PRODUCT)/media/wallpapers/pony/android-40.jpg \
    $(LOCAL_PATH)/ponydroidos/wallpapers/android-44.jpg:$(TARGET_COPY_OUT_PRODUCT)/media/wallpapers/pony/android-44.jpg \
    $(LOCAL_PATH)/ponydroidos/wallpapers/android-7.png:$(TARGET_COPY_OUT_PRODUCT)/media/wallpapers/pony/android-7.png

# PonyDroidOS K8g: crDroid fonts as system fonts, AOSP sounds for the sound sets
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/fonts/pony-fonts.list:$(TARGET_COPY_OUT_SYSTEM)/etc/pony-fonts.list \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-accuratist.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-accuratist.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-aclonica.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-aclonica.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-amarante.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-amarante.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-bariol.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-bariol.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-cagliostro.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-cagliostro.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-cocon.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-cocon.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-comfortaa.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-comfortaa.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-comicsans.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-comicsans.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-coolstory.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-coolstory.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-exotwo.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-exotwo.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-fifa2018.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-fifa2018.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-googlesans.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-googlesans.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-grandhotel.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-grandhotel.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-lgsmartgothic.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-lgsmartgothic.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-linotte.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-linotte.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-nokiapure.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-nokiapure.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-nunito.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-nunito.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-oneplusslate.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-oneplusslate.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-oswald.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-oswald.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-quando.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-quando.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-redressed.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-redressed.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-reemkufi.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-reemkufi.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-robotocondensed.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-robotocondensed.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-rosemary.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-rosemary.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-samsungone.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-samsungone.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-sonysketch.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-sonysketch.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-storopia.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-storopia.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-surfer.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-surfer.xml \
    $(LOCAL_PATH)/ponydroidos/fonts/fonts-cr-ubuntu.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/fonts-cr-ubuntu.xml \
    $(LOCAL_PATH)/ponydroidos/sounds/aosp/Alarm_Classic.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/alarms/Alarm_Classic.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/aosp/Cesium.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/alarms/Cesium.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/aosp/Tejat.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/notifications/Tejat.ogg

# PonyDroidOS K8h: status bar sizes, system sound sets
PRODUCT_PACKAGES += \
    PonySbSizeStandardModernAndroid \
    PonySbSizeStandardModernSystemUI \
    PonySbSizeStandardClassicAndroid \
    PonySbSizeStandardClassicSystemUI \
    PonySbSizeLargeModernAndroid \
    PonySbSizeLargeModernSystemUI \
    PonySbSizeLargeClassicAndroid \
    PonySbSizeLargeClassicSystemUI \
    PonySbSizeLargerModernAndroid \
    PonySbSizeLargerModernSystemUI \
    PonySbSizeLargerClassicAndroid \
    PonySbSizeLargerClassicSystemUI \
    PonySbSizeHugeModernAndroid \
    PonySbSizeHugeModernSystemUI \
    PonySbSizeHugeClassicAndroid \
    PonySbSizeHugeClassicSystemUI
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/sounds/ui/classic/Dock.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/classic/Dock.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/ui/classic/Lock.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/classic/Lock.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/ui/classic/LowBattery.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/classic/LowBattery.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/ui/classic/Undock.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/classic/Undock.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/ui/classic/Unlock.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/classic/Unlock.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/ui/lollipop/Dock.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/lollipop/Dock.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/ui/lollipop/Lock.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/lollipop/Lock.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/ui/lollipop/LowBattery.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/lollipop/LowBattery.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/ui/lollipop/Undock.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/lollipop/Undock.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/ui/lollipop/Unlock.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/lollipop/Unlock.ogg \
    $(LOCAL_PATH)/ponydroidos/sounds/ui/lollipop/WirelessChargingStarted.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/pony/lollipop/WirelessChargingStarted.ogg

# K10a: Wi-Fi scans less while not connected
PRODUCT_PACKAGES += PonyWifiOverlay
PRODUCT_PACKAGES += PonyGetApps   # K10v: a page of the first setup, and an app
