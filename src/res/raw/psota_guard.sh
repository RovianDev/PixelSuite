#!/system/bin/sh
# Pixel Suite first-boot guard after a system update. Runs at every boot (/data/adb/service.d) while Keep root is
# on; it only acts on the first boot after psota.sh installed root to the new slot.
#  - Booted the old slot instead: the bootloader fell back (the new system didn't start). Recorded for the Health check.
#  - Android finishes starting within 10 minutes: recorded as done, the new original init_boot is kept for next time.
#  - It doesn't: the hooking frameworks are paused (the usual cause of a loop after an update) and the phone
#    restarts once. If it still doesn't finish, nothing more is done automatically (no restart loop).
# Nothing here touches partitions, slots or the bootloader. The phone's own A/B fallback stays in charge.
D=/data/adb/pixelsuite/ota
G=$D/guard
LOG=$D/ota.log
[ -f $G ] || exit 0
slot=$(sed -n 's/^slot=//p' $G); tries=$(sed -n 's/^tries=//p' $G); from=$(sed -n 's/^from=//p' $G)
cur=$(getprop ro.boot.slot_suffix)
say() { echo "$(date '+%m-%d %H:%M:%S') [guard] $*" >> $LOG; }
result() { printf 'result=%s\ncode=%s\ntime=%s\nbuild=%s\npaused=%s\n' "$1" "$2" "$(date +%s)" "$(getprop ro.build.id)" "$3" > $D/last-update; }

if [ "$cur" != "$slot" ]; then
  say "booted $cur instead of $slot: the new system didn't start, the phone went back to the old one"
  result fail fellback ""
  mv -f $G $D/guard.done; exit 0
fi
tries=$((${tries:-0}+1)); sed -i "s/^tries=.*/tries=$tries/" $G
say "first boot of $slot (try $tries), build $(getprop ro.build.version.incremental)"
(
  n=0
  while [ $n -lt 600 ]; do [ "$(getprop sys.boot_completed)" = 1 ] && break; sleep 5; n=$((n+5)); done
  if [ "$(getprop sys.boot_completed)" = 1 ]; then
    sleep 30
    inc=$(getprop ro.build.version.incremental)
    [ -f $D/new/stock.img ] && $D/psavb /dev/block/by-name/vbmeta$cur init_boot $D/new/stock.img >/dev/null 2>&1 && cp -f $D/new/stock.img $D/stock/$inc.img
    paused=$(cat $D/guard-paused 2>/dev/null | tr '\n' ' ')
    if [ -n "$paused" ]; then result fail paused "$paused"
    else result ok kept ""; fi
    say "boot completed on $inc"; mv -f $G $D/guard.done
  elif [ $tries -le 1 ]; then
    : > $D/guard-paused
    for m in zygisk_lsposed zygisk_vector zygisksu rezygisk hma_oss_zygisk; do
      [ -d /data/adb/modules/$m ] && [ ! -f /data/adb/modules/$m/disable ] && touch /data/adb/modules/$m/disable && echo $m >> $D/guard-paused
    done
    say "Android didn't finish starting in 10 min; paused: $(cat $D/guard-paused | tr '\n' ' '); restarting once"
    sync; reboot
  else
    say "still not started on try $tries; leaving it alone"
    result fail stuck ""
  fi
) &
