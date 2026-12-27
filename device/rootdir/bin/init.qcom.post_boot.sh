#! /vendor/bin/sh

# Copyright (c) 2012-2013, 2016-2019, The Linux Foundation. All rights reserved.
#
# Redistribution and use in source and binary forms, with or without
# modification, are permitted provided that the following conditions are met:
#     * Redistributions of source code must retain the above copyright
#       notice, this list of conditions and the following disclaimer.
#     * Redistributions in binary form must reproduce the above copyright
#       notice, this list of conditions and the following disclaimer in the
#       documentation and/or other materials provided with the distribution.
#     * Neither the name of The Linux Foundation nor
#       the names of its contributors may be used to endorse or promote
#       products derived from this software without specific prior written
#       permission.
#
# THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
# AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
# IMPLIED WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
# NON-INFRINGEMENT ARE DISCLAIMED.  IN NO EVENT SHALL THE COPYRIGHT OWNER OR
# CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
# EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
# PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS;
# OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY,
# WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR
# OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF
# ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
#
# PonyDroidOS: only what the KYF42 runs (msm8937, soc 386 = QM215, kernel 4.9); every other chip is gone.

# scheduler and governor
echo 20000000 > /proc/sys/kernel/sched_ravg_window
echo 0 > /proc/sys/kernel/sched_boost
if [ -f /sys/devices/system/cpu/cpu0/core_ctl/enable ]; then
    echo 0 > /sys/devices/system/cpu/cpu0/core_ctl/enable
else
    echo 1 > /sys/devices/system/cpu/cpu0/core_ctl/disable
fi

# memory bus
for gov in /sys/class/devfreq/qcom,mincpubw*/governor; do
    echo "cpufreq" > $gov
done
echo "bw_hwmon" > /sys/class/devfreq/soc:qcom,cpubw/governor
echo 20 > /sys/class/devfreq/soc:qcom,cpubw/bw_hwmon/io_percent
echo 30 > /sys/class/devfreq/soc:qcom,cpubw/bw_hwmon/guard_band_mbps
echo 40 > /sys/class/devfreq/soc:qcom,gpubw/bw_hwmon/io_percent

# the thermal driver lets go of the cores while the governor changes
echo 0 > /sys/module/msm_thermal/core_control/enabled
echo 1 > /sys/devices/system/cpu/cpu0/online
echo "schedutil" > /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor
echo 0 > /sys/devices/system/cpu/cpufreq/schedutil/up_rate_limit_us
echo 0 > /sys/devices/system/cpu/cpufreq/schedutil/down_rate_limit_us
echo 1094400 > /sys/devices/system/cpu/cpufreq/schedutil/hispeed_freq
echo 85 > /sys/devices/system/cpu/cpufreq/schedutil/hispeed_load
echo 960000 > /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq
echo 1 > /sys/module/msm_thermal/core_control/enabled

# sleep states
echo N > /sys/module/lpm_levels/perf/perf-l2-gdhs/idle_enabled
echo N > /sys/module/lpm_levels/perf/perf-l2-gdhs/suspend_enabled
echo 1 > /sys/devices/system/cpu/cpu1/online
echo 1 > /sys/devices/system/cpu/cpu2/online
echo 1 > /sys/devices/system/cpu/cpu3/online
echo 0 > /sys/module/lpm_levels/parameters/sleep_disabled
echo 1 > /sys/module/lpm_levels/lpm_workarounds/dynamic_clock_gating
echo 1 > /proc/sys/kernel/power_aware_timer_migration

# mobile data on the second core
echo 2 > /sys/class/net/rmnet0/queues/rx-0/rps_cpus

setprop vendor.post_boot.parsed 1
