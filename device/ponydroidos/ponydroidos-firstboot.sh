#!/system/bin/sh
# PonyDroidOS: one-time defaults. Each block runs once (again only after a data wipe),
# so later changes you make yourself stick.

if [ "$(settings get global ponydroidos_defaults)" != "1" ]; then
    settings put global window_animation_scale 0
    settings put global transition_animation_scale 0
    settings put global animator_duration_scale 0
    settings put global ponydroidos_defaults 1
    log -t ponydroidos "first-boot defaults v1 applied (animations off)"
fi

if [ "$(settings get global ponydroidos_defaults_v2)" != "1" ]; then
    svc=org.ponydroidos.c9/com.austinauyeung.nyuma.c9.accessibility.AppAccessibilityService
    cur="$(settings get secure enabled_accessibility_services)"
    case "$cur" in
        *org.ponydroidos.c9*) ;;
        ""|null) settings put secure enabled_accessibility_services "$svc" ;;
        *) settings put secure enabled_accessibility_services "$cur:$svc" ;;
    esac
    settings put secure accessibility_enabled 1
    appops set org.ponydroidos.c9 SYSTEM_ALERT_WINDOW allow
    ime enable org.ponydroidos.equestrian/.EquestrianT9
    ime set org.ponydroidos.equestrian/.EquestrianT9
    settings put global ponydroidos_defaults_v2 1
    log -t ponydroidos "first-boot defaults v2 applied (C9 cursor on, EquestrianT9 keyboard)"
fi

# ponydroidos keeper: every boot. The built-in cursor and keyboard come back if something
# switched them off. Opt out for good with
#   setprop persist.sys.ponydroidos.keep_c9 false / setprop persist.sys.ponydroidos.keep_tt9 false
if [ "$(getprop persist.sys.ponydroidos.keep_c9)" != "false" ] && pm path org.ponydroidos.c9 >/dev/null 2>&1; then
    svc=org.ponydroidos.c9/com.austinauyeung.nyuma.c9.accessibility.AppAccessibilityService
    cur="$(settings get secure enabled_accessibility_services)"
    case "$cur" in
        *org.ponydroidos.c9*) ;;
        ""|null) settings put secure enabled_accessibility_services "$svc"; log -t ponydroidos "keeper: C9 cursor back on" ;;
        *) settings put secure enabled_accessibility_services "$cur:$svc"; log -t ponydroidos "keeper: C9 cursor back on" ;;
    esac
    [ "$(settings get secure accessibility_enabled)" = "1" ] || settings put secure accessibility_enabled 1
    appops set org.ponydroidos.c9 SYSTEM_ALERT_WINDOW allow
fi
if [ "$(getprop persist.sys.ponydroidos.keep_tt9)" != "false" ] && pm path org.ponydroidos.equestrian >/dev/null 2>&1; then
    tt9=org.ponydroidos.equestrian/.EquestrianT9
    # K10x: Android lists the keyboard only after the unlock and drops it as the default before that
    for i in $(seq 60); do ime list -a -s | grep -q "^$tt9" && break; sleep 2; done
    sleep 2
    cur="$(settings get secure default_input_method)"
    # K10r: once, for phones that had Traditional T9: Android falls back to its touch keyboard when the old one is gone
    if [ "$(settings get global ponydroidos_defaults_k10r)" != "1" ]; then
        case "$cur" in io.github.sspanak.tt9/*|com.android.inputmethod.latin/*) cur="" ;; esac
        settings put global ponydroidos_defaults_k10r 1
    fi
    if [ -z "$cur" ] || [ "$cur" = "null" ] || ! pm path "${cur%%/*}" >/dev/null 2>&1; then
        for i in 1 2 3 4 5; do
            ime enable $tt9
            ime set $tt9
            [ "$(settings get secure default_input_method)" = "$tt9" ] && break
            sleep 3
        done
        log -t ponydroidos "keeper: keyboard was missing, now $(settings get secure default_input_method)"
    fi
fi
