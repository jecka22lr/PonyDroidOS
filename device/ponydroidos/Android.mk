LOCAL_PATH := $(call my-dir)

# PonyDroidOS: packages we never want on the KYF42
include $(CLEAR_VARS)
LOCAL_MODULE := PonyDroidOSRemove
LOCAL_MODULE_CLASS := APPS
LOCAL_MODULE_TAGS := optional
LOCAL_OVERRIDES_PACKAGES := StitchImage OmniJaws LatinIME Updater AudioFX MatLog Traceur EasterEgg
LOCAL_UNINSTALLABLE_MODULE := true
LOCAL_CERTIFICATE := PRESIGNED
LOCAL_SRC_FILES := /dev/null
include $(BUILD_PREBUILT)
