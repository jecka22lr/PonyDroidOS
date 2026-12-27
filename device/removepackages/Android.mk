LOCAL_PATH := $(call my-dir)

include $(CLEAR_VARS)
LOCAL_MODULE := RemovePackages
LOCAL_MODULE_CLASS := APPS
LOCAL_MODULE_TAGS := optional
# K9y: + SecureElement, WAPPushManager
# K10b: + QuickAccessWallet (no NFC)
# lean: everything of Android's this phone has no use for. Still there: what apps are built against (WebView, all libraries, the 32-bit side),
#   calls, SMS, Bluetooth, Wi-Fi sign-in pages, VPN, file and account services.
#   screens nobody sees: the old home screen, setup wizard, LineageOS's settings, work profiles, printing, backup, "free up space"
#   disaster alerts over the mobile network (earthquake, tsunami): the owner's wish. Delete the CellBroadcast names to have them back
#   tools for developers of Android itself: tracing, profiling, debugging, crash collecting
# K11a: + the CtsShim apps, only for Google's compatibility tests and signed with the public test key
LOCAL_OVERRIDES_PACKAGES := Stk HTMLViewer InputDevices android.hardware.cas@1.2-service FaceUnlockService SecureElement WAPPushManager QuickAccessWallet CtsShimPrebuilt CtsShimPrivPrebuilt \
    Launcher3 Launcher3QuickStep Launcher3QuickStepGo Launcher3Go LineageSetupWizard Provision LineageParts Profiles ManagedProvisioning EmergencyInfo \
    Seedvault LocalTransport SharedStorageBackup BackupRestoreConfirmation CallLogBackup WallpaperBackup LocalContactsBackup com.stevesoltys.seedvault \
    StorageManager MediaProviderLegacy DynamicSystemInstallationService PrintSpooler BookmarkProvider BluetoothMidiService \
    CellBroadcastAppPlatform CellBroadcastServiceModulePlatform CellBroadcastLegacyApp CellBroadcastReceiver com.android.cellbroadcast \
    ONS CarrierDefaultApp SimAppDialog OneTimeInitializer NotoSerifCJK-Regular.ttc NotoColorEmoji.ttf \
    iorapd iorap.cmd.compiler iorap.cmd.maintenance iorap.inode2filename iorap.prefetcherd perfetto traced traced_probes trigger_perfetto \
    heapprofd heapprofd_client traced_perf simpleperf simpleperf_app_runner incidentd incident incident_helper incident-helper-cmd \
    StitchImage OmniJaws LatinIME Updater AudioFX MatLog Traceur EasterEgg frameworks-base-overlays BasicDreams PhotoTable \
    BuiltInPrintService PrintRecommendationService \
    gdbserver gdbserver64 strace tcpdump iperf3 lockagent_crasher idlcli viewcompiler procmem curl unrar zip getcap setcap
LOCAL_UNINSTALLABLE_MODULE := true
LOCAL_CERTIFICATE := PRESIGNED
LOCAL_SRC_FILES := /dev/null
include $(BUILD_PREBUILT)
