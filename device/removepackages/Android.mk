LOCAL_PATH := $(call my-dir)

include $(CLEAR_VARS)
LOCAL_MODULE := RemovePackages
LOCAL_MODULE_CLASS := APPS
LOCAL_MODULE_TAGS := optional
# K9y: + SecureElement, WAPPushManager
# K10b: + QuickAccessWallet (no NFC)
# K11a: + the CtsShim apps, only for Google's compatibility tests and signed with the public test key
LOCAL_OVERRIDES_PACKAGES := FaceUnlockService SecureElement WAPPushManager QuickAccessWallet CtsShimPrebuilt CtsShimPrivPrebuilt
LOCAL_UNINSTALLABLE_MODULE := true
LOCAL_CERTIFICATE := PRESIGNED
LOCAL_SRC_FILES := /dev/null
include $(BUILD_PREBUILT)
