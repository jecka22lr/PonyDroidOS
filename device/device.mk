#
# Copyright (C) 2019 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#


# Get non-open-source specific aspects

# Overlays
# K9y: in the product image: the rounds flash system + product only
# The phone makers' own pictures and sounds (private/, not in the repository) only go in when this is true: never for a build you give away.
PONY_OWN ?= false

# Android's sounds made louder for the small speaker (ponydroidos/sounds/loud.sh). First in the list wins, so they come before Android's own.
PRODUCT_COPY_FILES += $(call find-copy-subdir-files,*.ogg,$(LOCAL_PATH)/ponydroidos/sounds/loud,$(TARGET_COPY_OUT_PRODUCT)/media/audio)

# docomo phones' own sounds and Kyocera's for the lid, only when they are on this computer (not in the repository). First in the list wins.
PONY_PRIVATE_SOUNDS := $(if $(filter true,$(PONY_OWN)),device/kyocera/kyf42/ponydroidos/private/sounds,none)
ifneq ($(wildcard $(PONY_PRIVATE_SOUNDS)/tick.ogg),)
PRODUCT_COPY_FILES += \
    $(PONY_PRIVATE_SOUNDS)/lid_open.kyocera:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_lid_open.mp3 \
    $(PONY_PRIVATE_SOUNDS)/lid_close.kyocera:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_lid_close.mp3 \
    $(PONY_PRIVATE_SOUNDS)/tick.ogg:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_tick.ogg \
    $(PONY_PRIVATE_SOUNDS)/tick.ogg:$(TARGET_COPY_OUT_PRODUCT)/media/audio/ui/Effect_Tick.ogg
# Kyocera's own ringtones, from this phone
PRODUCT_COPY_FILES += $(call find-copy-subdir-files,*.mp3,$(PONY_PRIVATE_SOUNDS),$(TARGET_COPY_OUT_PRODUCT)/media/audio)
endif
# the lid's sounds, ours (sounds/lid.py)
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/sounds/lid_open.mp3:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_lid_open.mp3 \
    $(LOCAL_PATH)/ponydroidos/sounds/lid_close.mp3:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_lid_close.mp3
PRODUCT_PACKAGE_OVERLAYS += \
    $(LOCAL_PATH)/overlay-public \
    $(LOCAL_PATH)/overlay \
    $(LOCAL_PATH)/overlay-lineage

PRODUCT_ENFORCE_RRO_TARGETS := *

# Properties
-include $(LOCAL_PATH)/properties.mk

# statsd is linked against it; it used to come with incidentd, which is not in the ROM
PRODUCT_PACKAGES += libincident

# Of Android's 220 sounds the ones that fit a keitai
PONY_KEEP_SOUNDS := Atria.ogg Ring_Classic_02.ogg Ring_Digital_02.ogg Ring_Synth_02.ogg Ring_Synth_04.ogg InsertCoin.ogg Highscore.ogg CrazyDream.ogg \
    Ariel.ogg Chime.ogg Pong.ogg Doink.ogg F1_New_SMS.ogg pixiedust.ogg Osmium.ogg Timer.ogg Alarm_Beep_01.ogg Alarm_Buzzer.ogg Alarm_Classic.ogg %.mp3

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
    $(LOCAL_PATH)/audio/audio_output_policy.conf:$(TARGET_COPY_OUT_VENDOR)/etc/audio_output_policy.conf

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
    frameworks/native/data/etc/android.hardware.location.gps.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.location.gps.xml \
    frameworks/native/data/etc/android.hardware.opengles.aep.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.opengles.aep.xml \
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
    $(LOCAL_PATH)/keylayout/matrix_keypad.kl:$(TARGET_COPY_OUT_VENDOR)/usr/keylayout/matrix_keypad.kl \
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

# Kyocera's own rmt_storage/tftp_server (32-bit) and their vendor libs
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/prebuilt/rmt/bin/rmt_storage:$(TARGET_COPY_OUT_VENDOR)/bin/rmt_storage \
    device/kyocera/kyf42/prebuilt/rmt/bin/tftp_server:$(TARGET_COPY_OUT_VENDOR)/bin/tftp_server \
    device/kyocera/kyf42/prebuilt/rmt/lib/libqmi_csi.so:$(TARGET_COPY_OUT_VENDOR)/lib/libqmi_csi.so \
    device/kyocera/kyf42/prebuilt/rmt/lib/libqmi_common_so.so:$(TARGET_COPY_OUT_VENDOR)/lib/libqmi_common_so.so \
    device/kyocera/kyf42/prebuilt/rmt/lib/libmdmdetect.so:$(TARGET_COPY_OUT_VENDOR)/lib/libmdmdetect.so \
    device/kyocera/kyf42/prebuilt/rmt/lib/libqsocket.so:$(TARGET_COPY_OUT_VENDOR)/lib/libqsocket.so \
    device/kyocera/kyf42/prebuilt/rmt/lib/libqrtr.so:$(TARGET_COPY_OUT_VENDOR)/lib/libqrtr.so \
    device/kyocera/kyf42/prebuilt/rmt/lib/libqmi_encdec.so:$(TARGET_COPY_OUT_VENDOR)/lib/libqmi_encdec.so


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
    device/kyocera/kyf42/prebuilt/km/lib/libkeymasterutils.so:$(TARGET_COPY_OUT_VENDOR)/lib/libkeymasterutils.so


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
    device/kyocera/kyf42/prebuilt/km/lib/vendor.qti.hardware.tui_comm@1.0.so:$(TARGET_COPY_OUT_VENDOR)/lib/vendor.qti.hardware.tui_comm@1.0.so


# base_system.mk forces zygote32; override from vendor/build.prop (loaded later)
PRODUCT_PROPERTY_OVERRIDES += ro.zygote=zygote64_32

# Adreno 308 is GLES 3.0, blur shaders need 3.1
PRODUCT_PROPERTY_OVERRIDES += ro.surface_flinger.supports_background_blur=0 persist.sys.sf.disable_blurs=1

# stock sets this; lets the EGL loader find the Adreno driver directly
PRODUCT_PROPERTY_OVERRIDES += ro.hardware.egl=adreno

# No Rescue Party: it would wipe the phone after a crash loop, ponyfailsafe shows the logs instead
PRODUCT_PROPERTY_OVERRIDES += persist.sys.disable_rescue=true

# kyf42: Android 9+ rild reads vendor.rild.libpath (old rild.libpath is ignored)
PRODUCT_PROPERTY_OVERRIDES += \
    vendor.rild.libpath=/vendor/lib64/libril-qc-qmi-1.so

# kyf42: stock audio policy includes /vendor/etc/a2dp_audio_policy_configuration.xml; back it with the BT audio HAL module
PRODUCT_COPY_FILES += \
    frameworks/av/services/audiopolicy/config/bluetooth_audio_policy_configuration.xml:$(TARGET_COPY_OUT_VENDOR)/etc/a2dp_audio_policy_configuration.xml


# kyf42: modem uses VoiceMMode1 (vsid 0x11C05000) for CS calls
PRODUCT_PROPERTY_OVERRIDES += \
    vendor.audio.feature.multi_voice_session.enable=true

# The highlight of a new phone, before a theme has set its own: the selection colour of SH-06A
PRODUCT_PRODUCT_PROPERTIES += persist.sys.ponydroidos.focus_color=FFCD28

# K8l: Pony Checkup
PRODUCT_PACKAGES += PonyCheckup
PRODUCT_PACKAGES += PonyUpdate   # K9d: System updates
PRODUCT_PACKAGES += PonyCalculator   # K10o: replaces ExactCalculator
PRODUCT_PACKAGES += PonyClock PonyCalendar PonyRecorder   # K10q: replace DeskClock, Etar and Recorder
PRODUCT_PACKAGES += PonyFiles PonyReader   # K10t: Files replaces DocumentsUI, Reader shows documents
PRODUCT_PACKAGES += PonyMenu   # the home screen: twelve cells and Tools
PRODUCT_PACKAGES += PonyContacts   # K10u: replaces Contacts
PRODUCT_PACKAGES += PonyMessages PonyPhone PonyMusic   # K10v: replace Messaging, the Dialer except its call screen, and Music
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
PRODUCT_PRODUCT_PROPERTIES += \
    ro.config.ringtone=$(if $(wildcard $(PONY_PRIVATE_SOUNDS)/ringtones),02_rt.mp3,Atria.ogg) \
    ro.config.notification_sound=$(if $(wildcard $(PONY_PRIVATE_SOUNDS)/notifications),03_nt.mp3,Ariel.ogg) \
    ro.config.alarm_alert=$(if $(wildcard $(PONY_PRIVATE_SOUNDS)/alarms),01_al_alarm01.mp3,Osmium.ogg)
PRODUCT_COPY_FILES += \
    frameworks/base/data/sounds/effects/ogg/Effect_Tick.ogg:$(TARGET_COPY_OUT_SYSTEM)/media/audio/ui/kc_tick.ogg
# Pony Camera gets its permissions from this file
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/ponydroidos/permissions/ponydroid-default-permissions.xml:$(TARGET_COPY_OUT_PRODUCT)/etc/default-permissions/ponydroid-default-permissions.xml

# PonyDroidOS boot animations
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/bootanimations/ponydroid.zip:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimations/ponydroid.zip \
    $(LOCAL_PATH)/bootanimations/ponydroid-shutdown.zip:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimations/ponydroid-shutdown.zip

# PonyDroidOS outer screen / side LED / side key
PRODUCT_PACKAGES += PonyOuterLab
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/outer/kyf42-outer-perms.sh:$(TARGET_COPY_OUT_SYSTEM)/bin/kyf42-outer-perms.sh \
    device/kyocera/kyf42/outer/kyf42-outer-perms.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/kyf42-outer-perms.rc

# PonyDroidOS round 4a: removals

PRODUCT_PACKAGES += EquestrianT9   # K10r: our keyboard. The pointer is part of the system (PonyKeys)

# PonyDroidOS round 7: GPS daemon folders
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/ponydroidos/ponydroidos-gps.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/ponydroidos-gps.rc

# PonyDroidOS round 9: always-on light HAL (replaces the lazy one by name)
PRODUCT_PACKAGES += android.hardware.light@2.0-service.pony

# The two modem messages for the SIM lock (docs/SIM-LOCK.md)
PRODUCT_PACKAGES += ponysim

# PonyDroidOS round 9: memory tuning
PRODUCT_COPY_FILES += $(LOCAL_PATH)/ponydroidos/ram/ponydroidos-ram.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-ram.rc

# PonyDroidOS: fully compile what is opened all day, so it starts at once
PRODUCT_DEXPREOPT_SPEED_APPS += SystemUI TeleService Settings Jelly PonyOuterLab PonyPhone PonyMessages PonyMenu PonyContacts PonyMusic PonyCalendar PonyClock PonyFiles PonySetup PonyTweaks EquestrianT9
PRODUCT_PROPERTY_OVERRIDES += dalvik.vm.madvise-random=true

# PonyDroidOS round 11
PRODUCT_PACKAGES += ponyfailsafe   # K10g: failsafe mode
# lmkd runs on PSI now; per-app memory cgroups only cost slab and per-CPU counters
PRODUCT_PROPERTY_OVERRIDES += ro.config.per_app_memcg=false
# 1500 mAh: Android goes into deep standby after half the usual time
PRODUCT_PROPERTY_OVERRIDES += ro.config.small_battery=true

# PonyDroidOS round 12: thermals
PRODUCT_COPY_FILES += $(LOCAL_PATH)/ponydroidos/thermal/ponydroidos-thermal.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/ponydroidos-thermal.rc

# K10b: hardware this phone lacks
PRODUCT_COPY_FILES += device/kyocera/kyf42/ponydroidos/permissions/ponydroidos-nohw.xml:$(TARGET_COPY_OUT_PRODUCT)/etc/sysconfig/ponydroidos-nohw.xml
# PonyDroidOS K1: Tweaks app + boot-time apply
PRODUCT_PACKAGES += PonyTweaks
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/tweaks/ponydroidos-tweaks.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-tweaks.rc \
    $(LOCAL_PATH)/ponydroidos/tweaks/ponyzram.sh:$(TARGET_COPY_OUT_SYSTEM)/etc/ponyzram.sh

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

# PonyDroidOS K7a: outer screen fonts (SIL Open Font License)
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/fonts/DSEG7-Classic.ttf:$(TARGET_COPY_OUT_PRODUCT)/fonts/DSEG7-Classic.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/Silkscreen.ttf:$(TARGET_COPY_OUT_PRODUCT)/fonts/Silkscreen.ttf

# PonyDroidOS K7h: full clocks while booting
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/init/ponydroidos-bootboost.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponydroidos-bootboost.rc

# Themes and wallpapers in Settings
PRODUCT_PACKAGES += PonySetup PonyParts
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/permissions/privapp-permissions-ponysetup.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/privapp-permissions-ponysetup.xml

# The themes: colours (themes/<id>/theme.txt) and accents (themes/make.py) are ours. Their pictures, battery and signal marks among them, are the
# phone makers' own, only for a build on a computer that has them (private/, not in the repository); without them the apps show their own icons.
PONY_THEMES := off:Off sh06a:Sh06a drape:Drape nightmap:Nightmap realmaterial:Realmaterial gold:Gold f04b:F04b earth:Earth red:Red white:White tree:Tree lightlines:Lightlines monyolith:Monyolith miyabi:Miyabi jewels:Jewels autumnbus:Autumnbus dandelion:Dandelion cherry:Cherry savanna:Savanna drip:Drip blocks:Blocks squares:Squares docomodake:Docomodake nightsky:Nightsky fish:Fish explorer:Explorer choco:Choco pumpkin:Pumpkin macaron:Macaron parade:Parade robots:Robots moon:Moon stars:Stars butterfly:Butterfly lotus:Lotus hibiscus:Hibiscus steel:Steel forest:Forest paris:Paris berry:Berry breakfast:Breakfast honey:Honey peony:Peony hannya:Hannya crown:Crown blueflower:Blueflower
PONY_PRIVATE := $(if $(filter true,$(PONY_OWN)),device/kyocera/kyf42/ponydroidos/private,none)
PRODUCT_PACKAGES += $(foreach t,$(PONY_THEMES),PonyAccent$(lastword $(subst :, ,$(t))))
PRODUCT_COPY_FILES += $(foreach t,$(PONY_THEMES),$(LOCAL_PATH)/ponydroidos/themes/$(firstword $(subst :, ,$(t)))/theme.txt:$(TARGET_COPY_OUT_PRODUCT)/media/ponythemes/$(firstword $(subst :, ,$(t)))/theme.txt)
ifneq ($(wildcard $(PONY_PRIVATE)/themes/sh06a/back.jpg),)
PRODUCT_COPY_FILES += $(foreach f,$(wildcard $(PONY_PRIVATE)/themes/*/*),$(f):$(TARGET_COPY_OUT_PRODUCT)/media/ponythemes/$(patsubst $(PONY_PRIVATE)/themes/%,%,$(f)))
# the makers' own wallpapers, named after their theme
PRODUCT_COPY_FILES += $(foreach f,$(wildcard $(PONY_PRIVATE)/wallpapers/*.jpg),$(f):$(TARGET_COPY_OUT_PRODUCT)/media/wallpapers/pony/$(notdir $(f)))
endif

# Photos of Japan in the 2000s, free to share (wallpapers/CREDITS.md)
PRODUCT_COPY_FILES += $(foreach f,$(wildcard $(LOCAL_PATH)/ponydroidos/wallpapers/*.jpg) $(LOCAL_PATH)/ponydroidos/wallpapers/names.txt $(LOCAL_PATH)/ponydroidos/wallpapers/CREDITS.md,$(f):$(TARGET_COPY_OUT_PRODUCT)/media/wallpapers/pony/$(notdir $(f)))

# Fonts: M PLUS Rounded 1c (SIL Open Font License) for all text, the rest for the clocks
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/ponydroidos/fonts/MPLUSRounded1c-Medium.ttf:$(TARGET_COPY_OUT_SYSTEM)/fonts/MPLUSRounded1c-Medium.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/MPLUSRounded1c-Bold.ttf:$(TARGET_COPY_OUT_SYSTEM)/fonts/MPLUSRounded1c-Bold.ttf \
    $(LOCAL_PATH)/ponydroidos/fonts/OFL-MPLUS.txt:$(TARGET_COPY_OUT_SYSTEM)/fonts/OFL-MPLUS.txt

# Emoji: our own smileys, the rest Noto's (SIL Open Font License) as pixel art; made by fonts/emoji.py
PRODUCT_COPY_FILES += $(LOCAL_PATH)/ponydroidos/fonts/PonyEmoji.ttf:$(TARGET_COPY_OUT_SYSTEM)/fonts/PonyEmoji.ttf

# The status bar height our screens are made for
PRODUCT_PACKAGES += PonySbSizeStandardModernAndroid PonySbSizeStandardModernSystemUI

# K10a: Wi-Fi scans less while not connected
PRODUCT_PACKAGES += PonyWifiOverlay
PRODUCT_PACKAGES += PonyGetApps   # K10v: a page of the first setup, and an app
