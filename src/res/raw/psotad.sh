#!/system/bin/sh
# Pixel Suite update helper daemon, started at boot from /data/adb/service.d while Keep root is on.
# Watches update_engine: when an update starts it runs "psota.sh pre", when the update is written it runs
# "psota.sh post". Costs nothing while idle: it sleeps in inotify until update_engine writes something.
D=/data/adb/pixelsuite/ota
AD=/data/system/pixelsuite_ota
PREFS=/data/misc/update_engine/prefs
BB=/data/adb/ksu/bin/busybox
for b in /data/adb/ksu/bin/busybox /data/adb/magisk/busybox /data/adb/ap/bin/busybox; do [ -x $b ] && { BB=$b; break; }; done
LOG=$D/ota.log

# Only one daemon (the pid file survives restarts, so check the process really is this daemon, not a reused pid).
p=$(cat $D/daemon.pid 2>/dev/null)
if [ -n "$p" ] && [ "$p" != "$$" ] && grep -q psotad /proc/$p/cmdline 2>/dev/null; then exit 0; fi
echo $$ > $D/daemon.pid
rmdir $D/lock 2>/dev/null   # a lock left by a run the last restart cut off

until [ -d /data/system ]; do sleep 5; done
mkdir -p $AD; chown 1000:1000 $AD; chmod 0750 $AD; chcon u:object_r:system_data_file:s0 $AD 2>/dev/null
echo "$(date '+%m-%d %H:%M:%S') [daemon] started (pid $$, slot $(getprop ro.boot.slot_suffix))" >> $LOG
[ $(stat -c %s $LOG) -gt 262144 ] && tail -c 131072 $LOG > $LOG.tmp && mv -f $LOG.tmp $LOG

enabled() { [ "$(cat $D/enabled 2>/dev/null)" = 1 ]; }
boot_id() { cat /proc/sys/kernel/random/boot_id; }
finished_now() { [ -s $PREFS/update-completed-on-boot-id ] && [ "$(cat $PREFS/update-completed-on-boot-id)" = "$(boot_id)" ]; }
done_for_update() { [ "$(cat $D/post-done 2>/dev/null)" = "$(cat $PREFS/update-completed-on-boot-id 2>/dev/null)" ]; }
# psota.sh answers 3 when another job holds the lock: wait for it and ask again (up to 30 s).
run() {
  n=0
  while :; do
    sh $D/psota.sh "$@" >/dev/null 2>&1; r=$?
    [ $r = 3 ] && [ $n -lt 30 ] || return $r
    n=$((n+1)); sleep 1
  done
}

# Watchdog after "pre": if the update never finishes (failed, cancelled, abandoned), put root back on this slot.
watch_pre() {
  ( sleep 120
    while [ -f $D/pre-restored ]; do
      finished_now && break
      newest=$(ls -t $PREFS 2>/dev/null | head -1)
      age=$(( $(date +%s) - $(stat -c %Y "$PREFS/$newest" 2>/dev/null || echo 0) ))
      if [ -z "$newest" ] || [ $age -gt 1800 ]; then
        echo "$(date '+%m-%d %H:%M:%S') [daemon] no update activity for 30 min after pre; putting root back" >> $LOG
        run abort watchdog; break
      fi
      sleep 60
    done ) &
}

# Is update_engine really applying an update right now? Asked before anything is written, so a stray file change
# in its folder can never start "pre".
applying() {
  if [ -x /system/bin/update_engine_client ]; then
    case "$(timeout 5 /system/bin/update_engine_client --status 2>&1)" in
      *UPDATE_AVAILABLE*|*DOWNLOADING*|*VERIFYING*|*FINALIZING*) return 0;;
    esac
    return 1
  fi
  [ -e $PREFS/update-check-response-hash ] && [ $(( $(date +%s) - $(stat -c %Y $PREFS/update-check-response-hash 2>/dev/null || echo 0) )) -lt 120 ]
}

# update_engine started applying an update: put the original init_boot on this slot, at once.
auto_pre() {
  enabled || return
  [ -f $D/pre-restored ] && return
  finished_now && return
  now=$(date +%s); last=$(cat $D/pre-tried 2>/dev/null || echo 0)
  [ $((now - last)) -lt 600 ] && return
  applying || return
  echo $now > $D/pre-tried
  echo "$(date '+%m-%d %H:%M:%S') [daemon] update_engine started an update ($1)" >> $LOG
  run pre auto
  [ -f $D/pre-restored ] && watch_pre
}

# update_engine finished writing the update: keep root on the new system.
auto_post() {
  finished_now || return
  done_for_update && return
  enabled || return
  run post auto && grep -q '^result=ok' $AD/state && cat $PREFS/update-completed-on-boot-id > $D/post-done
}

sh $D/psota.sh detect >/dev/null 2>&1
enabled && run prepare boot
[ -f $D/pre-restored ] && watch_pre
auto_post

$BB inotifyd - $PREFS:wny 2>/dev/null | while read -r ev dir file; do
  case "$file" in
    update-completed-on-boot-id) auto_post ;;
    update-check-response-hash|manifest-bytes|manifest-metadata-size|manifest-signature-size|update-state-next-operation|update-state-next-data-offset|update-state-payload-index|dynamic-partition-metadata-updated) auto_pre "$file" ;;
  esac
done
rm -f $D/daemon.pid
