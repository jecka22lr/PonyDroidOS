#
# Copyright (C) 2019 The LineageOS Project
# Copyright (C) 2026 KYF42 port
#
# SPDX-License-Identifier: Apache-2.0
#
# Kyocera GRATINA KYF42 (au) - QM215, board FUJI05 rev10
# Derived from moto-msm89xx/android_device_motorola_msm8937-common (lineage-18.1)
#

DEVICE_PATH := device/kyocera/kyf42

# Bootloader
TARGET_BOOTLOADER_BOARD_NAME := QM215
TARGET_NO_BOOTLOADER := true

# Platform: QM215 uses the msm8937 HALs
TARGET_BOARD_PLATFORM := msm8937

# Architecture: 64-bit first, 32-bit apps allowed (zygote64_32)
TARGET_ARCH := arm64
TARGET_ARCH_VARIANT := armv8-a
TARGET_CPU_ABI := arm64-v8a
TARGET_CPU_ABI2 :=
TARGET_CPU_VARIANT := generic
TARGET_CPU_VARIANT_RUNTIME := cortex-a53

TARGET_2ND_ARCH := arm
TARGET_2ND_ARCH_VARIANT := armv8-a
TARGET_2ND_CPU_ABI := armeabi-v7a
TARGET_2ND_CPU_ABI2 := armeabi
TARGET_2ND_CPU_VARIANT := cortex-a53

BUILD_BROKEN_DUP_RULES := true

# Audio
AUDIO_FEATURE_ENABLED_COMPRESS_VOIP := true
AUDIO_FEATURE_ENABLED_EXTN_FORMATS := true
AUDIO_FEATURE_ENABLED_HFP := true
AUDIO_FEATURE_ENABLED_KPI_OPTIMIZE := true
AUDIO_FEATURE_ENABLED_MULTI_VOICE_SESSIONS := true
AUDIO_FEATURE_ENABLED_PCM_OFFLOAD := true
AUDIO_FEATURE_ENABLED_PROXY_DEVICE := true
AUDIO_USE_LL_AS_PRIMARY_OUTPUT := true
BOARD_USES_ALSA_AUDIO := true
USE_CUSTOM_AUDIO_POLICY := 1

# Bluetooth
BOARD_BLUETOOTH_BDROID_BUILDCFG_INCLUDE_DIR := $(DEVICE_PATH)/bluetooth

# Boot animation
TARGET_BOOTANIMATION_HALF_RES := true
TARGET_SCREEN_WIDTH := 480
TARGET_SCREEN_HEIGHT := 854

# Charger
BACKLIGHT_PATH := /sys/class/leds/lcd-backlight/brightness
BOARD_NO_CHARGER_LED := true

# DRM
TARGET_ENABLE_MEDIADRM_64 := true

# Encryption
TARGET_HW_DISK_ENCRYPTION := true

# GPS
LOC_HIDL_VERSION := 4.0

# GPU
TARGET_DISABLE_POSTRENDER_CLEANUP := true
TARGET_USES_GRALLOC1 := true
TARGET_USES_HWC2 := true
TARGET_USES_ION := true
OVERRIDE_RS_DRIVER := libRSDriver_adreno.so

# HIDL
DEVICE_FRAMEWORK_MANIFEST_FILE := $(DEVICE_PATH)/framework_manifest.xml
DEVICE_MANIFEST_FILE := $(DEVICE_PATH)/manifest.xml
DEVICE_MATRIX_FILE   := $(DEVICE_PATH)/compatibility_matrix.xml
TARGET_FS_CONFIG_GEN += $(DEVICE_PATH)/config.fs

# Kernel
# Matches the stock boot.img header (v1, page 2048, base 0x80000000), except the
# kernel offset: arm64 Images must load at a 2 MB aligned base + 0x80000.
BOARD_KERNEL_BASE := 0x80000000
BOARD_KERNEL_OFFSET := 0x00080000
BOARD_KERNEL_PAGESIZE := 2048
BOARD_KERNEL_TAGS_OFFSET := 0x00000100
BOARD_RAMDISK_OFFSET := 0x01000000
BOARD_BOOT_HEADER_VERSION := 1
BOARD_INCLUDE_RECOVERY_DTBO := true
BOARD_KERNEL_IMAGE_NAME := Image.gz-dtb
BOARD_MKBOOTIMG_ARGS := \
    --header_version $(BOARD_BOOT_HEADER_VERSION) \
    --kernel_offset $(BOARD_KERNEL_OFFSET) \
    --ramdisk_offset $(BOARD_RAMDISK_OFFSET) \
    --tags_offset $(BOARD_KERNEL_TAGS_OFFSET)

# Stock cmdline (vmalloc= dropped: meaningless on arm64)
BOARD_KERNEL_CMDLINE := mem=1G console=ttyMSM0,115200,n8 androidboot.console=ttyMSM0 androidboot.hardware=qcom
BOARD_KERNEL_CMDLINE += androidboot.memcg=true user_debug=30 msm_rtb.filter=0x237 ehci-hcd.park=3
BOARD_KERNEL_CMDLINE += androidboot.bootdevice=7824900.sdhci lpm_levels.sleep_disabled=1
BOARD_KERNEL_CMDLINE += earlycon=msm_hsl_uart,0x78B0000 androidboot.usbconfigfs=true
BOARD_KERNEL_CMDLINE += cgroup.memory=nokmem,nosocket loop.max_part=7

# Kernel: our arm64 port of Kyocera's 4.9.227 source (patches 0001-0004).
# Prebuilt for first bring-up; switch to the inline build once the tree boots.
ifeq ($(KYF42_INLINE_KERNEL),true)
TARGET_KERNEL_ARCH := arm64
TARGET_KERNEL_SOURCE := kernel/kyocera/kyf42
TARGET_KERNEL_CONFIG := kyf42_defconfig
TARGET_KERNEL_VERSION := 4.9
else
TARGET_PREBUILT_KERNEL := $(DEVICE_PATH)/prebuilt/Image.gz-dtb
endif
# PonyDroidOS: stock dtbo in both kernel modes (recovery needs one; the kernel tree builds none)
BOARD_PREBUILT_DTBOIMAGE := $(DEVICE_PATH)/prebuilt/dtbo.img

# Partitions (exact sizes from the eMMC GPT: sectors x 512)
BOARD_FLASH_BLOCK_SIZE := 131072
BOARD_BOOTIMAGE_PARTITION_SIZE := 33554432
BOARD_RECOVERYIMAGE_PARTITION_SIZE := 50331648
BOARD_DTBOIMG_PARTITION_SIZE := 8388608
BOARD_SYSTEMIMAGE_PARTITION_SIZE := 1048576000
BOARD_VENDORIMAGE_PARTITION_SIZE := 471859200
BOARD_PRODUCTIMAGE_PARTITION_SIZE := 608174080
BOARD_CACHEIMAGE_PARTITION_SIZE := 367001600
# userdata minus 16 KiB for the crypto footer
BOARD_USERDATAIMAGE_PARTITION_SIZE := 4503617536

BOARD_CACHEIMAGE_FILE_SYSTEM_TYPE := ext4
BOARD_VENDORIMAGE_FILE_SYSTEM_TYPE := ext4
BOARD_PRODUCTIMAGE_FILE_SYSTEM_TYPE := ext4
TARGET_COPY_OUT_VENDOR := vendor
TARGET_COPY_OUT_PRODUCT := product
TARGET_USERIMAGES_USE_EXT4 := true
TARGET_USERIMAGES_USE_F2FS := true

# Legacy system-as-root, same as stock: boot.img has no ramdisk and the
# bootloader appends skip_initramfs on normal boot. Recovery keeps its ramdisk.
BOARD_BUILD_SYSTEM_ROOT_IMAGE := true

# AVB: Kyocera's bootloader builds dm-verity from vbmeta. Ship vbmeta with
# verification disabled (flags 3 = verity + verification off).
BOARD_AVB_ENABLE := true
BOARD_AVB_MAKE_VBMETA_IMAGE_ARGS += --flags 3

# Power
TARGET_USES_INTERACTION_BOOST := true

# Qualcomm support
BOARD_USES_QCOM_HARDWARE := true

# Recovery
BOARD_USES_FULL_RECOVERY_IMAGE := true
TARGET_RECOVERY_FSTAB := $(DEVICE_PATH)/rootdir/etc/fstab.qcom
TARGET_RECOVERY_PIXEL_FORMAT := RGBX_8888

# SELinux
include device/qcom/sepolicy-legacy-um/SEPolicy.mk
BOARD_VENDOR_SEPOLICY_DIRS += $(DEVICE_PATH)/sepolicy/vendor
BOARD_PLAT_PRIVATE_SEPOLICY_DIR += $(DEVICE_PATH)/sepolicy/private
# Bring-up only: permissive until the denials are worked through
BOARD_KERNEL_CMDLINE += androidboot.selinux=permissive

# Treble
BOARD_VNDK_VERSION := current

# Wi-Fi: prima/pronto is BUILT INTO our kernel, so there is no module to load.
# The HAL starts it by writing "sta" to the fwpath parameter.
BOARD_HAS_QCOM_WLAN := true
BOARD_WLAN_DEVICE := qcwcn
BOARD_HOSTAPD_DRIVER := NL80211
BOARD_HOSTAPD_PRIVATE_LIB := lib_driver_cmd_qcwcn
BOARD_WPA_SUPPLICANT_DRIVER := NL80211
BOARD_WPA_SUPPLICANT_PRIVATE_LIB := lib_driver_cmd_qcwcn
PRODUCT_VENDOR_MOVE_ENABLED := true
TARGET_DISABLE_WCNSS_CONFIG_COPY := true
WIFI_DRIVER_FW_PATH_PARAM := "/sys/module/wlan/parameters/fwpath"
WIFI_DRIVER_FW_PATH_AP := "ap"
WIFI_DRIVER_FW_PATH_STA := "sta"
WIFI_DRIVER_FW_PATH_P2P := "p2p"
WIFI_HIDL_UNIFIED_SUPPLICANT_SERVICE_RC_ENTRY := true
WPA_SUPPLICANT_VERSION := VER_0_8_X

# Inherit from the proprietary versions
include vendor/motorola/msm8937-common/BoardConfigVendor.mk
include vendor/kyocera/kyf42/BoardConfigVendor.mk

# AVB: recovery is chained with its own key (non-A/B requirement)
BOARD_AVB_RECOVERY_KEY_PATH := external/avb/test/data/testkey_rsa4096.pem
BOARD_AVB_RECOVERY_ALGORITHM := SHA256_RSA4096
BOARD_AVB_RECOVERY_ROLLBACK_INDEX := 1
BOARD_AVB_RECOVERY_ROLLBACK_INDEX_LOCATION := 1

# Kernel source + config are always declared: LineageOS generates the kernel
# headers for the HALs from them, even while the kernel image itself is prebuilt.
TARGET_KERNEL_ARCH := arm64
TARGET_KERNEL_SOURCE := kernel/kyocera/kyf42
TARGET_KERNEL_CONFIG := kyf42_defconfig

# Audio: match moto msm8937-common (minus sound trigger)
AUDIO_FEATURE_ENABLED_AAC_ADTS_OFFLOAD := true
AUDIO_FEATURE_ENABLED_ANC_HEADSET := true
AUDIO_FEATURE_ENABLED_ALAC_OFFLOAD := true
AUDIO_FEATURE_ENABLED_APE_OFFLOAD := true
AUDIO_FEATURE_ENABLED_CUSTOMSTEREO := true
AUDIO_FEATURE_ENABLED_DEV_ARBI := true
AUDIO_FEATURE_ENABLED_EXTENDED_COMPRESS_FORMAT := true
AUDIO_FEATURE_ENABLED_FM_POWER_OPT := true
AUDIO_FEATURE_ENABLED_FLAC_OFFLOAD := true
AUDIO_FEATURE_ENABLED_FLUENCE := true
AUDIO_FEATURE_ENABLED_PCM_OFFLOAD_24 := true
AUDIO_FEATURE_ENABLED_VORBIS_OFFLOAD := true
AUDIO_FEATURE_ENABLED_WMA_OFFLOAD := true

# System partition is 1000 MB; full dexpreopt of every app overflows it.
# PonyDroidOS round 9: preopt system apps too
# WITH_DEXPREOPT_BOOT_IMG_AND_SYSTEM_SERVER_ONLY := true
DONT_DEXPREOPT_PREBUILTS := true


# System as compressed read-only SquashFS (kernel has CONFIG_SQUASHFS + LZ4 + XATTR built in)
BOARD_SYSTEMIMAGE_FILE_SYSTEM_TYPE := squashfs
BOARD_SYSTEMIMAGE_SQUASHFS_COMPRESSOR := lz4
BOARD_SYSTEMIMAGE_SQUASHFS_COMPRESSOR_OPT := -Xhc

# Bring-up: if init dies, warm-reboot into recovery so pstore keeps the log
BOARD_KERNEL_CMDLINE += androidboot.init_fatal_reboot_target=recovery
BOARD_KERNEL_CMDLINE += rootfstype=squashfs
ifeq ($(PONY_PUBLIC),true)   # K10o: no boot log on the cache partition in public builds
BOARD_KERNEL_CMDLINE += log_buf_len=1M
else
BOARD_KERNEL_CMDLINE += kyf42_bootlog=1 printk.devkmsg=on log_buf_len=1M
endif
# K10g: kernel log kept across a crash, in the part of Kyocera's reserved memory its own logger leaves alone
BOARD_KERNEL_CMDLINE += ramoops.mem_address=0xbff00000 ramoops.mem_size=0x80000 ramoops.record_size=0x20000
BOARD_KERNEL_CMDLINE += ramoops.console_size=0x40000 ramoops.pmsg_size=0x10000 ramoops.ecc=1

# kyf42: LA.UM.8.x-era display/gralloc to match V@415 Adreno
USE_DEVICE_SPECIFIC_DISPLAY := true
DEVICE_SPECIFIC_DISPLAY_PATH := hardware/qcom-caf/msm8998/display
QCOM_SOONG_NAMESPACE := hardware/qcom-caf/msm8998

# kyf42: pin the qcom audio HAL path explicitly
USE_DEVICE_SPECIFIC_AUDIO := true
DEVICE_SPECIFIC_AUDIO_PATH := hardware/qcom-caf/msm8996/audio

# Stock Kyocera GPS HAL manifests
DEVICE_MANIFEST_FILE += \
    vendor/kyocera/kyf42/proprietary/vendor/etc/vintf/manifest/android.hardware.gnss@2.0-service-qti.xml \
    vendor/kyocera/kyf42/proprietary/vendor/etc/vintf/manifest/vendor.qti.gnss@3.0-service.xml

# PonyDroidOS round 9: lean malloc config for low RAM
MALLOC_SVELTE := true
