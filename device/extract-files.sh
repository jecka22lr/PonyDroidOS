#!/bin/bash
#
# Copyright (C) 2016 The CyanogenMod Project
# Copyright (C) 2017-2020 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#
# Pulls the Kyocera-only blobs (proprietary-files.txt) from a KYF42 stock dump.
# The generic Qualcomm msm8937 set comes from vendor/motorola/msm8937-common.
#
# Usage: ./extract-files.sh /path/to/mounted/stock
#   where the path contains system/, vendor/ and product/ (see README-dump.md)

set -e

DEVICE=kyf42
VENDOR=kyocera

MY_DIR="${BASH_SOURCE%/*}"
if [[ ! -d "${MY_DIR}" ]]; then MY_DIR="${PWD}"; fi
ANDROID_ROOT="${MY_DIR}/../../.."

HELPER="${ANDROID_ROOT}/tools/extract-utils/extract_utils.sh"
if [ ! -f "${HELPER}" ]; then
    echo "Unable to find helper script at ${HELPER}"
    exit 1
fi
source "${HELPER}"

CLEAN_VENDOR=true
KANG=
SECTION=

while [ "${#}" -gt 0 ]; do
    case "${1}" in
        -n | --no-cleanup ) CLEAN_VENDOR=false ;;
        -k | --kang ) KANG="--kang" ;;
        -s | --section ) SECTION="${2}"; shift; CLEAN_VENDOR=false ;;
        * ) SRC="${1}" ;;
    esac
    shift
done

if [ -z "${SRC}" ]; then
    echo "Usage: $0 /path/to/stock (with system/, vendor/, product/ inside)"
    exit 1
fi

function blob_fixup() {
    case "${1}" in
        # Kyocera's 32-bit HALs stay 32-bit for now; nothing to patch yet.
        *) ;;
    esac
}

setup_vendor "${DEVICE}" "${VENDOR}" "${ANDROID_ROOT}" false "${CLEAN_VENDOR}"
extract "${MY_DIR}/proprietary-files.txt" "${SRC}" "${KANG}" --section "${SECTION}"
"${MY_DIR}/setup-makefiles.sh"
