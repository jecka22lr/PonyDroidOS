#
# SPDX-License-Identifier: Apache-2.0
#

# 64-bit first, 32-bit apps allowed
$(call inherit-product, $(SRC_TARGET_DIR)/product/core_64_bit.mk)
$(call inherit-product, $(SRC_TARGET_DIR)/product/full_base_telephony.mk)

# Device
$(call inherit-product, device/kyocera/kyf42/device.mk)

TARGET_DISABLE_BLUR := true
# Common Lineage/crDroid stuff
$(call inherit-product, vendor/lineage/config/common_full_phone.mk)

# crDroid
TARGET_BOOT_ANIMATION_RES := 480
TARGET_SUPPORTS_QUICK_TAP := false
TARGET_FACE_UNLOCK_SUPPORTED := false
CRDROID_BUILDTYPE ?= UNOFFICIAL

PRODUCT_NAME := lineage_kyf42
PRODUCT_DEVICE := kyf42
PRODUCT_BRAND := KDDI
PRODUCT_MANUFACTURER := KYOCERA
PRODUCT_MODEL := KYF42
PRODUCT_GMS_CLIENTID_BASE := android-kyocera

PRODUCT_BUILD_PROP_OVERRIDES += \
    TARGET_DEVICE=KYF42 \
    PRODUCT_NAME=KYF42_jp_kdi

# Languages: each one more costs about 2 MB. Set last, so it replaces Android's list of ninety
PRODUCT_LOCALES := en_US en_GB ja_JP
