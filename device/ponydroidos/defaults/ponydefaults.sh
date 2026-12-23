#!/system/bin/sh
# PonyDroidOS: one-time defaults that ship in the system image (the vendor ponydroidos-firstboot.sh needs a vendor
# flash). Each block runs once, so changes you make yourself afterwards stick. K8l and later rounds add blocks.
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

# K8m: F3 hold = Sound profiles. If it was set to the C9 cursor (F1 hold already does that), it moves over;
# anything else you set yourself stays.
if [ "$(settings get global ponydroidos_defaults_k8m)" != "1" ]; then
    case "$(settings get system pony_key_f3_long)" in
        c9:cursor) settings put system pony_key_f3_long sound_profiles ;;
    esac
    settings put global ponydroidos_defaults_k8m 1
    log -t ponydroidos "defaults K8m applied (F3 hold = sound profiles)"
fi

# K8o: Sound profiles lives on the Recents hold (the bottom-row key labelled F3), not on the d-pad's bottom-left key.
# Undo K8m's move on the d-pad key (it only ever changed c9:cursor), and move a Recents hold still on C9 scroll
# mode over. Anything else you set yourself stays.
if [ "$(settings get global ponydroidos_defaults_k8o)" != "1" ]; then
    [ "$(settings get system pony_key_f3_long)" = "sound_profiles" ] && settings put system pony_key_f3_long c9:cursor
    [ "$(settings get system pony_key_recents_long)" = "c9:scroll" ] && settings put system pony_key_recents_long sound_profiles
    settings put global ponydroidos_defaults_k8o 1
    log -t ponydroidos "defaults K8o applied (Recents hold = sound profiles)"
fi

# K9z: log buffers back to a normal size, once (4 MB each kept about 20 MB of RAM busy)
if [ "$(settings get global ponydroidos_defaults_k9z)" != "1" ]; then
    if [ "$(getprop persist.logd.size)" = "4M" ]; then setprop persist.logd.size 512K; logcat -b all -G 512K; fi
    settings put global ponydroidos_defaults_k9z 1
    log -t ponydroidos "defaults K9z applied (log buffers 512 KB)"
fi

# K11a: Outer Lab's own notification listener, so notifications and media-session lyrics work out of the box
if [ "$(settings get global ponydroidos_defaults_k11a)" != "1" ]; then
    cmd notification allow_listener org.ponydroidos.outerlab/org.ponydroidos.outerlab.OuterNotifListener 2>/dev/null
    settings put global ponydroidos_defaults_k11a 1
    log -t ponydroidos "defaults K11a applied (Outer Lab notification listener)"
fi
