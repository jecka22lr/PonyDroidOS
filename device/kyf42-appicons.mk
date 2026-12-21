# K8k: PonyDroidOS app icon packs (AOSP era icons, Apache 2.0), read by android.content.pm.PonyIcons
# K8l: labels.txt (era app names) ships next to the icons
PONY_APPICONS_DIR := device/kyocera/kyf42/ponydroidos/appicons
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/ponydroidos/icons-user/ponyicons.sh:$(TARGET_COPY_OUT_SYSTEM)/bin/ponyicons.sh \
    device/kyocera/kyf42/ponydroidos/icons-user/ponyicons.rc:$(TARGET_COPY_OUT_SYSTEM)/etc/init/ponyicons.rc \
    $(foreach f,$(filter-out $(if $(filter true,$(PONY_PUBLIC)),$(PONY_APPICONS_DIR)/kyf42/%),$(wildcard $(PONY_APPICONS_DIR)/*/*.png $(PONY_APPICONS_DIR)/*/labels.txt)),$(f):$(TARGET_COPY_OUT_PRODUCT)/media/ponyicons/$(patsubst $(PONY_APPICONS_DIR)/%,%,$(f)))
