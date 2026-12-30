#!/bin/bash
set -x
adb root; sleep 2; adb wait-for-device
adb shell mkdir -p /data/local/tmp/j /data/local/tmp/o /data/dalvik-cache
for f in prova/j/*.jpg; do adb push "$f" /data/local/tmp/j/ > /dev/null 2>&1; done
adb push prova/cores.jar /data/local/tmp/cores.jar
adb shell "CLASSPATH=/data/local/tmp/cores.jar app_process /data/local/tmp Cores /data/local/tmp/j /data/local/tmp/o; echo saiu \$?" 2>&1 | tr -d '\r' | tee saida/cores.txt
adb pull /data/local/tmp/o saida/o 2>&1 | tail -1
adb logcat -d | grep -i "skia\|jpeg\|AndroidRuntime\|dalvik" | tail -80 > saida/log.txt
true
