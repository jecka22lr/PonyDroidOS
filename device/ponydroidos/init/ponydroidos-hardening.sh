#!/system/bin/sh
# PonyDroidOS: reduce the attack surface of the 4.9 kernel. Only writes nodes this kernel has.
setv() { [ -e "$1" ] && echo "$2" > "$1" 2>/dev/null; }
setv /proc/sys/kernel/kptr_restrict 1
setv /proc/sys/kernel/dmesg_restrict 1
setv /proc/sys/kernel/perf_event_paranoid 3
setv /proc/sys/kernel/unprivileged_bpf_disabled 1
setv /proc/sys/net/core/bpf_jit_harden 2
setv /proc/sys/kernel/yama/ptrace_scope 2
setv /proc/sys/kernel/randomize_va_space 2
setv /proc/sys/fs/protected_hardlinks 1
setv /proc/sys/fs/protected_symlinks 1
setv /proc/sys/fs/suid_dumpable 0
setv /proc/sys/kernel/kexec_load_disabled 1
log -t ponydroidos "kernel hardening applied"
