# PonyDroidOS boot/shutdown animations (crDroid's stays at /product/media/bootanimation.zip)
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/bootanimations/ponydroid.zip:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimations/ponydroid.zip \
    device/kyocera/kyf42/bootanimations/ponydroid-shutdown.zip:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimations/ponydroid-shutdown.zip
ifneq ($(PONY_PUBLIC),true)   # K10h: Kyocera's and the Handshake clip stay out of public builds
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/bootanimations/kyocera.zip:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimations/kyocera.zip \
    device/kyocera/kyf42/bootanimations/kyocera-shutdown.zip:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimations/kyocera-shutdown.zip
# K9g: Handshake (inner zips, outer screen frames)
PRODUCT_COPY_FILES += \
    device/kyocera/kyf42/bootanimations/handshake.zip:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimations/handshake.zip \
    device/kyocera/kyf42/bootanimations/handshake-shutdown.zip:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimations/handshake-shutdown.zip \
    device/kyocera/kyf42/bootanimations/handshake-outer.raw:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimations/handshake-outer.raw \
    device/kyocera/kyf42/bootanimations/handshake-outer-flip.raw:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimations/handshake-outer-flip.raw \
    device/kyocera/kyf42/bootanimations/handshake-outer-bye.png:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimations/handshake-outer-bye.png
endif
