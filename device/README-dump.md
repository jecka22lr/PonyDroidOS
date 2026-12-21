# Getting the stock images out of the ky-edl dump

Run in the folder that has kyf42_full.img (sector offsets from the GPT):

    dd if=kyf42_full.img of=parts/vendor.img  bs=512 skip=1589248 count=921600
    dd if=kyf42_full.img of=parts/system.img  bs=512 skip=2510848 count=2048000
    dd if=kyf42_full.img of=parts/product.img bs=512 skip=4558848 count=1187840

Mount read-only (system is system-as-root, so its content sits under /system inside):

    mkdir -p ~/kyf42-stock/{system,vendor,product}
    sudo mount -o ro,loop parts/system.img  ~/kyf42-stock/system
    sudo mount -o ro,loop parts/vendor.img  ~/kyf42-stock/vendor
    sudo mount -o ro,loop parts/product.img ~/kyf42-stock/product

Only vendor/ is needed for the current blob list (system/product are optional).

Then from the ROM source root:

    ./device/kyocera/kyf42/extract-files.sh ~/kyf42-stock
