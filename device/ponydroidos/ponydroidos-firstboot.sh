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
    ime enable io.github.sspanak.tt9/.ime.TraditionalT9
    ime set io.github.sspanak.tt9/.ime.TraditionalT9
    settings put global ponydroidos_defaults_v2 1
    log -t ponydroidos "first-boot defaults v2 applied (C9 cursor on, TT9 keyboard)"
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
if [ "$(getprop persist.sys.ponydroidos.keep_tt9)" != "false" ] && pm path io.github.sspanak.tt9 >/dev/null 2>&1; then
    tt9=io.github.sspanak.tt9/.ime.TraditionalT9
    cur="$(settings get secure default_input_method)"
    if [ -z "$cur" ] || [ "$cur" = "null" ] || ! pm path "${cur%%/*}" >/dev/null 2>&1; then
        ime enable $tt9
        ime set $tt9
        log -t ponydroidos "keeper: keyboard was missing, TT9 set"
    fi
fi
