#!/system/bin/sh
# PonyDroidOS: one-time defaults. Each block runs once (again only after a data wipe), so changes you make yourself stick.
lput() { content insert --uri "content://lineagesettings/$1" --bind name:s:"$2" --bind value:s:"$3"; }

# K8l: keypad light like stock garakei: on with a key press, dark 5 s after the last one (not kept on by
# background user-activity pokes)
if [ "$(settings get global ponydroidos_defaults_k8l)" != "1" ]; then
    lput system button_backlight_only_when_pressed 1
    lput secure button_backlight_timeout 5000
    settings put global ponydroidos_defaults_k8l 1
    log -t ponydroidos "defaults K8l applied (keypad light on key press, 5 s)"
fi

# K11h: phones set up with the first public test build saved "End = sleep". Without a value End closes the app again
if [ "$(settings get global ponydroidos_defaults_k11h)" != "1" ]; then
    [ "$(settings get system end_button_behavior)" = "2" ] && settings delete system end_button_behavior
    settings put global development_settings_enabled 1   # K11h-dev: visible from the start; USB debugging stays off
    settings put global ponydroidos_defaults_k11h 1
    log -t ponydroidos "defaults K11h applied (End closes the app, developer options visible, setup finished: $(settings get global device_provisioned))"
fi

# Every sound as loud as it goes, once. AudioService reads these when the phone starts, so a phone that is updated is loud from its second start on.
if [ "$(settings get global ponydroidos_defaults_loud)" != "1" ]; then
    for v in volume_ring:7 volume_notification:7 volume_alarm:7 volume_system:7 volume_music:13; do settings put system "${v%:*}" "${v#*:}"; settings put system "${v%:*}_speaker" "${v#*:}"; done
    settings put system pony_fx_volume 100
    settings put global ponydroidos_defaults_loud 1
fi

# The holds of the bottom row are Kyocera's now (recent apps, notifications, pointer): what earlier versions put there goes.
if [ "$(settings get global ponydroidos_defaults_holds)" != "1" ]; then
    case "$(settings get system pony_key_f3_long)" in c9:*) settings delete system pony_key_f3_long ;; esac
    case "$(settings get system pony_key_recents_long)" in c9:*|sound_profiles) settings delete system pony_key_recents_long ;; esac
    settings put global ponydroidos_defaults_holds 1
fi

# K11a: Outer Lab's own notification listener, so notifications and media-session lyrics work out of the box
if [ "$(settings get global ponydroidos_defaults_k11a)" != "1" ]; then
    cmd notification allow_listener org.ponydroidos.outerlab/org.ponydroidos.outerlab.OuterNotifListener 2>/dev/null
    settings put global ponydroidos_defaults_k11a 1
    log -t ponydroidos "defaults K11a applied (Outer Lab notification listener)"
fi

if [ "$(settings get global ponydroidos_defaults)" != "1" ]; then
    settings put global window_animation_scale 0
    settings put global transition_animation_scale 0
    settings put global animator_duration_scale 0
    settings put system lockscreen_charging_animation_style 0
    settings put system charging_animation 0
    lput system double_tap_sleep_gesture 0
    settings put global ponydroidos_defaults 1
    log -t ponydroidos "first-boot defaults v1 applied (animations off)"
fi

if [ "$(settings get global ponydroidos_defaults_v2)" != "1" ]; then
    ime enable org.ponydroidos.equestrian/.EquestrianT9
    ime set org.ponydroidos.equestrian/.EquestrianT9
    settings put global ponydroidos_defaults_v2 1
    log -t ponydroidos "first-boot defaults v2 applied (EquestrianT9 keyboard)"
fi

# The pointer is part of the system now: its old app leaves the list of accessibility services, or Android keeps every app reporting to nobody
cur="$(settings get secure enabled_accessibility_services)"
case "$cur" in *org.ponydroidos.c9*)
    new="$(echo "$cur" | tr ':' '\n' | grep -v '^org.ponydroidos.c9/' | tr '\n' ':' | sed 's/:$//')"
    if [ -n "$new" ]; then settings put secure enabled_accessibility_services "$new"; else settings delete secure enabled_accessibility_services; settings put secure accessibility_enabled 0; fi ;;
esac

# ponydroidos keeper: every boot. The built-in keyboard comes back if something switched it off. Opt out for good with
#   setprop persist.sys.ponydroidos.keep_tt9 false
if [ "$(getprop persist.sys.ponydroidos.keep_tt9)" != "false" ] && pm path org.ponydroidos.equestrian >/dev/null 2>&1; then
    tt9=org.ponydroidos.equestrian/.EquestrianT9
    # K10x: Android lists the keyboard only after the unlock and drops it as the default before that
    for i in $(seq 60); do ime list -a -s | grep -q "^$tt9" && break; sleep 2; done
    sleep 2
    cur="$(settings get secure default_input_method)"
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
