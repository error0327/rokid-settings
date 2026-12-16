#!/system/bin/sh
# Run as ADB shell on the glasses. Only owner user 0 is supported.
set -eu
pkg=io.github.error0327.rokidsettings
name=rokid-ring
if [ "$(id -u)" != 2000 ] || [ "$(am get-current-user)" != 0 ]; then
    echo "Run from ADB shell with the glasses owner (user 0) active." >&2
    exit 1
fi
case "${1:-start}" in
    stop)
        if pidof "$name" >/dev/null; then kill $(pidof "$name"); fi
        exit 0 ;;
    start) ;;
    *) echo "Usage: sh mouse.sh [start|stop]" >&2; exit 1 ;;
esac
if pidof "$name" >/dev/null; then
    echo "Already running. Stop first to reload an updated app."
    exit 0
fi
apk=$(pm path --user 0 "$pkg" | sed -n '1s/^package://p')
if [ -z "$apk" ]; then echo "Install Advance Settings first." >&2; exit 1; fi
abi=$(getprop ro.product.cpu.abi)
export CLASSPATH="$apk"
log=/data/local/tmp/rokid-ring.log
nohup app_process /system/bin --nice-name="$name" "$pkg.RingHelper" "$apk!/lib/$abi/libring.so" </dev/null >"$log" 2>&1 &
child=$!
sleep 2
cat "$log"
kill -0 "$child"
