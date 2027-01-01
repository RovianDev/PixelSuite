#!/system/bin/sh
# Pixel Suite: keep root (KernelSU, KernelSU Next, SukiSU Ultra or Magisk) through system updates.
# Run as root by psotad.sh when update_engine starts or finishes an update, or by Pixel Suite (Root page).
#   prepare   writes nothing to any partition: saves this slot's rooted init_boot and finds the original one for
#             this build (checked against this slot's vbmeta), so "pre" is quick when an update starts.
#   pre       an update is starting: put the original init_boot on this slot (incremental updates read the old
#             init_boot). Root keeps working until the restart.
#   post      the update is written: put root back on this slot (the fallback slot), check the new init_boot is
#             the original (new slot's vbmeta), patch it with the root app's own patcher, install it to the
#             inactive slot, read it back, and arm the first-boot guard.
#   abort     the update failed or was cancelled: put root back on this slot.
#   selftest  the whole post run on the inactive slot without an update, then the original put back there.
#   patchtest patches a copy of this build's original init_boot and checks it; writes nothing to any partition.
#   detect    prints the root app found (id|name|version).
# Each root app patches init_boot the way its own app does. Found by itself, not chosen.
# Never touches the bootloader, vbmeta, the active slot choice or any partition other than init_boot.
# Progress goes to /data/system/pixelsuite_ota/state. Log: ota.log
D=/data/adb/pixelsuite/ota
AD=/data/system/pixelsuite_ota
KSUD=/data/adb/ksud
MAG=/data/adb/magisk
AVB=$D/psavb
PREFS=/data/misc/update_engine/prefs
LOG=$D/ota.log
S=$(getprop ro.boot.slot_suffix)
case "$S" in _a) O=_b;; _b) O=_a;; *) O="";; esac
PS=/dev/block/by-name/init_boot$S
PO=/dev/block/by-name/init_boot$O
JOB=$1; NONCE=${2:-0}; STEP=0; TOTAL=1
mkdir -p $D/stock $D/new $D/history $D/tmp

log() { echo "$(date '+%m-%d %H:%M:%S') [$JOB] $*" >> $LOG; }
# state: job, nonce, step, total, text, result (running|ok|fail|skip), detail, time
state() {
  [ -d $AD ] || return 0
  printf 'job=%s\nnonce=%s\nstep=%s\ntotal=%s\ntext=%s\nresult=%s\ndetail=%s\ntime=%s\n' \
    "$JOB" "$NONCE" "$STEP" "$TOTAL" "$1" "$2" "$3" "$(date +%s)" > $AD/state.tmp
  chown 1000:1000 $AD/state.tmp; chmod 0640 $AD/state.tmp
  chcon u:object_r:system_data_file:s0 $AD/state.tmp 2>/dev/null
  mv -f $AD/state.tmp $AD/state
}
step() { STEP=$((STEP+1)); log "step $STEP/$TOTAL: $1"; state "$1" running ""; }
finish() { log "RESULT $1: $2"; state "$3" "$1" "$2"; cp $AD/state $D/last-$JOB 2>/dev/null; exit 0; }
fail() { finish fail "$1" "${2:-Couldn't finish}"; }

sha() { sha1sum "$1" | cut -d' ' -f1; }
# readback <device> <image>: the partition holds exactly the image (first image-size bytes)
readback() { n=$(stat -c %s "$2"); [ "$(head -c $n "$1" | sha1sum | cut -d' ' -f1)" = "$(sha "$2")" ]; }
# flash <image> <device>: write it, sync, read it back
flash() {
  img=$1; dev=$2
  [ -b "$dev" ] || { log "no device $dev"; return 1; }
  n=$(stat -c %s "$img"); max=$(blockdev --getsize64 "$dev")
  [ "$n" -gt 0 ] && [ "$n" -le "$max" ] || { log "size $n doesn't fit $dev ($max)"; return 1; }
  blockdev --setrw "$dev" 2>/dev/null
  dd if="$img" of="$dev" bs=1048576 conv=fsync 2>>$LOG || { log "dd failed"; return 1; }
  sync; echo 3 > /proc/sys/vm/drop_caches
  readback "$dev" "$img" || { log "readback differs on $dev"; return 1; }
  log "flashed $(sha "$img") to $dev"
}
# original <slot of the vbmeta> <image> [rooted image]: is the image the original that slot's vbmeta vouches for?
# With a rooted image it must also be the original that rooted image was made from (same build).
original() {
  if [ -n "$3" ]; then $AVB /dev/block/by-name/vbmeta$1 init_boot "$2" like "$3" >> $LOG 2>&1
  else $AVB /dev/block/by-name/vbmeta$1 init_boot "$2" >> $LOG 2>&1; fi
}
# Which root this phone has: ksu (KernelSU), ksunext, sukisu, magisk, apatch or none. Apps are checked by their data
# folders (no package manager needed this early); KernelSU forks share ksud, so the manager app tells them apart.
manager() {
  if [ -x $KSUD ]; then
    if [ -d /data/data/com.rifsxd.ksunext ] || ls /data/adb/ksu/ksun_backup_* >/dev/null 2>&1; then echo ksunext
    elif [ -d /data/data/com.sukisu.ultra ] || $KSUD -V 2>/dev/null | grep -qi suki; then echo sukisu
    else echo ksu; fi
  elif [ -x $MAG/magiskboot ] && [ -f $MAG/boot_patch.sh ]; then echo magisk
  elif [ -x /data/adb/apd ] || [ -d /data/adb/ap ]; then echo apatch
  else echo none; fi
}
mname() { case "$1" in ksu) echo KernelSU;; ksunext) echo "KernelSU Next";; sukisu) echo "SukiSU Ultra";; magisk) echo Magisk;; apatch) echo APatch;; *) echo Root;; esac; }
mversion() {
  case "$1" in
    ksu|ksunext|sukisu) $KSUD -V 2>/dev/null | head -1 | sed 's/^ksud *//';;
    magisk) ( $MAG/magisk -v 2>/dev/null || magisk -v 2>/dev/null ) | head -1;;
    apatch) /data/adb/apd -V 2>/dev/null | head -1;;
  esac
}
MGR=$(manager); NAME=$(mname $MGR)
save_manager() {
  printf '%s|%s|%s\n' "$MGR" "$NAME" "$(mversion $MGR)" > $D/manager
}
# patched <image>: the image carries this phone's root
patched() {
  case "$MGR" in
    magisk)
      rm -rf $D/tmp/mb; mkdir -p $D/tmp/mb; cp "$1" $D/tmp/mb/img
      ( cd $D/tmp/mb && $MAG/magiskboot unpack img >/dev/null 2>&1 && [ -f ramdisk.cpio ] && { $MAG/magiskboot cpio ramdisk.cpio test >/dev/null 2>&1; [ $(( $? & 3 )) = 1 ]; } ); r=$?
      rm -rf $D/tmp/mb; return $r;;
    *) rm -f $D/tmp/chk.img; $KSUD boot-restore -b "$1" -o $D/tmp --out-name chk.img >> $LOG 2>&1; r=$?; rm -f $D/tmp/chk.img; return $r;;
  esac
}
# patch <stock image> -> $D/new/patched.img, with the root app's own patcher
patch() {
  rm -f $D/new/patched.img
  case "$MGR" in
    magisk)
      out=$(cd $MAG && KEEPVERITY=true KEEPFORCEENCRYPT=true PATCHVBMETAFLAG=false RECOVERYMODE=false \
            PREINITDEVICE=$(./magisk --preinit-device 2>/dev/null) sh ./boot_patch.sh "$1" 2>&1); echo "$out" | grep -E '^- ' >> $LOG
      [ -f $MAG/new-boot.img ] && mv -f $MAG/new-boot.img $D/new/patched.img
      ( cd $MAG && ./magiskboot cleanup >/dev/null 2>&1 ); rm -f $MAG/stock_boot.img
      kmi="Magisk $(mversion magisk)";;
    *)
      out=$($KSUD boot-patch -b "$1" --ota -o $D/new --out-name patched.img 2>&1); echo "$out" | grep -E '^- ' >> $LOG
      kmi=$(echo "$out" | sed -n 's/^- KMI: //p');;
  esac
  [ -f $D/new/patched.img ]
}
# unpatch <rooted image> <out>: the root app's own way back to the original. The caller checks it against vbmeta.
unpatch() {
  rm -f "$2"
  case "$MGR" in
    magisk)
      rm -rf $D/tmp/mb; mkdir -p $D/tmp/mb; cp "$1" $D/tmp/mb/img
      h=$(cd $D/tmp/mb && $MAG/magiskboot unpack img >/dev/null 2>&1 && $MAG/magiskboot cpio ramdisk.cpio sha1 2>/dev/null)
      rm -rf $D/tmp/mb
      [ -n "$h" ] && [ -f /data/magisk_backup_$h/boot.img.gz ] && gzip -dc /data/magisk_backup_$h/boot.img.gz > "$2" 2>/dev/null;;
    *) $KSUD boot-restore -b "$1" -o $(dirname "$2") --out-name $(basename "$2") >> $LOG 2>&1;;
  esac
  [ -s "$2" ]
}
# find_original: $ST becomes this build's original init_boot, checked against this slot's vbmeta. FROM says where from.
find_original() {
  ST=$D/stock/$(inc).img; FROM=""
  # the rooted image of this slot ties the original to this build (originals of other builds carry the same key)
  REF=$PS
  [ -f $D/active-patched.img ] && [ "$(sed -n 's/^slot=//p' $D/active-patched.info 2>/dev/null)" = "$S" ] && [ "$(sed -n 's/^build=//p' $D/active-patched.info 2>/dev/null)" = "$(inc)" ] && REF=$D/active-patched.img
  if [ -f $ST ] && original $S $ST $REF; then FROM="saved copy"; return 0; fi
  for c in $PO $D/new/stock.img $PS; do
    [ -e $c ] || continue
    dd if=$c of=$D/tmp/cand.img bs=1048576 2>/dev/null
    if original $S $D/tmp/cand.img $REF; then mv -f $D/tmp/cand.img $ST; FROM=$c; return 0; fi
  done
  rm -f $D/tmp/cand.img
  src=$D/active-patched.img
  [ -f $src ] || { dd if=$PS of=$D/tmp/act.img bs=1048576 2>/dev/null; src=$D/tmp/act.img; }
  if unpatch $src $D/tmp/cand.img && original $S $D/tmp/cand.img $REF; then mv -f $D/tmp/cand.img $ST; rm -f $D/tmp/act.img; FROM="$NAME's own backup"; return 0; fi
  rm -f $D/tmp/cand.img $D/tmp/act.img
  return 1
}
enabled() { [ "$(cat $D/enabled 2>/dev/null)" = 1 ]; }
inc() { getprop ro.build.version.incremental; }

if [ "$JOB" = detect ]; then save_manager; cat $D/manager; exit 0; fi
save_manager
# One job at a time (the daemon and Pixel Suite can both ask). A lock older than 10 minutes is a dead run.
if ! mkdir $D/lock 2>/dev/null; then
  age=$(( $(date +%s) - $(stat -c %Y $D/lock 2>/dev/null || echo 0) ))
  if [ $age -gt 600 ]; then rmdir $D/lock 2>/dev/null; mkdir $D/lock 2>/dev/null; else echo "busy"; exit 3; fi
fi
trap 'rmdir $D/lock 2>/dev/null' EXIT
mkdir -p $AD; chown 1000:1000 $AD; chmod 0750 $AD; chcon u:object_r:system_data_file:s0 $AD 2>/dev/null
[ -n "$O" ] || { TOTAL=1; STEP=1; fail "not an A/B phone"; }
log "start (slot $S, build $(inc), root $NAME $(mversion $MGR))"
case "$MGR" in
  ksu|ksunext|sukisu|magisk) ;;
  apatch) TOTAL=1; STEP=1; finish skip "APatch patches the kernel, not init_boot; not supported yet" "APatch isn't supported yet";;
  *) TOTAL=1; STEP=1; finish skip "no supported root found" "No supported root found";;
esac

case "$JOB" in
pre)
  TOTAL=5
  step "Checking $NAME"
  [ -x $AVB ] || fail "psavb missing" "Update helper tools missing"
  step "Saving this slot's $NAME init_boot"
  dd if=$PS of=$D/tmp/active.img bs=1048576 2>/dev/null || fail "can't read $PS"
  if [ -f $D/active-patched.img ] && [ "$(sed -n 's/^slot=//p' $D/active-patched.info 2>/dev/null)" = "$S" ] && [ "$(sha $D/tmp/active.img)" = "$(sed -n 's/^sha=//p' $D/active-patched.info 2>/dev/null)" ]; then
    rm -f $D/tmp/active.img; log "this slot holds the saved $NAME image"
  elif patched $D/tmp/active.img; then
    mv -f $D/tmp/active.img $D/active-patched.img
    printf 'slot=%s\nbuild=%s\nsha=%s\n' "$S" "$(inc)" "$(sha $D/active-patched.img)" > $D/active-patched.info
  elif [ -f $D/pre-restored ] && [ -f $D/active-patched.img ]; then
    log "this slot already holds the original (earlier pre); keeping the saved $NAME copy"
  else
    rm -f $D/tmp/active.img
    finish skip "this slot isn't patched by $NAME; nothing to keep" "$NAME isn't installed to init_boot (a custom kernel needs flashing again after updates)"
  fi
  step "Finding the original init_boot"
  find_original || fail "no original init_boot for $(inc) (checked both slots and $NAME's backup against vbmeta$S)" "The original init_boot for this system wasn't found"
  log "original: from $FROM"
  step "Checking the update fits this phone"
  M=/data/ota_package/payload_metadata.bin; need=1
  if [ -f $M ]; then
    if update_engine_client --verify --metadata=$M >> $LOG 2>&1; then need=0; log "update applies with $NAME in place"; else log "update needs the original init_boot"; fi
  else log "no payload metadata; putting the original back to be safe"; fi
  step "Putting the original init_boot on this slot"
  if [ $need = 0 ]; then finish ok "no change needed" "Ready for the update"; fi
  [ "$PSOTA_DRY" = 1 ] && finish ok "dry run: would put $ST on $PS" "Dry run - nothing written"
  if readback $PS $ST; then log "this slot already holds the original"
  else
    echo "slot=$S time=$(date +%s)" > $D/pre-restored
    flash $ST $PS || { flash $D/active-patched.img $PS; rm -f $D/pre-restored; fail "couldn't write the original to $PS" "Couldn't put the original init_boot back"; }
  fi
  echo "slot=$S time=$(date +%s)" > $D/pre-restored
  if [ -f $M ] && ! update_engine_client --verify --metadata=$M >> $LOG 2>&1; then
    flash $D/active-patched.img $PS && rm -f $D/pre-restored
    fail "update still doesn't fit with the original init_boot; $NAME put back" "This update doesn't match this phone's system"
  fi
  finish ok "original on $PS until the update finishes" "Ready for the update"
  ;;

prepare)
  TOTAL=2
  step "Saving this slot's $NAME init_boot"
  [ -x $AVB ] || fail "psavb missing" "Update helper tools missing"
  if [ -f $D/pre-restored ]; then finish skip "an update is in progress" "An update is in progress"; fi
  dd if=$PS of=$D/tmp/active.img bs=1048576 2>/dev/null || fail "can't read $PS"
  if [ -f $D/active-patched.img ] && [ "$(sed -n 's/^slot=//p' $D/active-patched.info 2>/dev/null)" = "$S" ] && [ "$(sha $D/tmp/active.img)" = "$(sed -n 's/^sha=//p' $D/active-patched.info 2>/dev/null)" ]; then
    rm -f $D/tmp/active.img
  elif patched $D/tmp/active.img; then
    mv -f $D/tmp/active.img $D/active-patched.img
    printf 'slot=%s\nbuild=%s\nsha=%s\n' "$S" "$(inc)" "$(sha $D/active-patched.img)" > $D/active-patched.info
  else
    rm -f $D/tmp/active.img
    finish skip "this slot isn't patched by $NAME; nothing to keep" "$NAME isn't installed to init_boot (a custom kernel needs flashing again after updates)"
  fi
  step "Finding the original init_boot"
  find_original || fail "no original init_boot for $(inc) (checked both slots and $NAME's backup against vbmeta$S)" "The original init_boot for this system wasn't found"
  log "original: from $FROM"
  finish ok "ready: rooted image and original saved for $(inc)" "Ready"
  ;;

abort)
  TOTAL=1
  step "Putting $NAME back on this slot"
  if [ -f $D/pre-restored ] && [ -f $D/active-patched.img ]; then
    readback $PS $D/active-patched.img || flash $D/active-patched.img $PS || fail "couldn't write $PS" "Couldn't put $NAME back - open $NAME before restarting"
    rm -f $D/pre-restored
    finish ok "$NAME back on $PS" "Root kept on this system"
  fi
  finish skip "nothing to put back" "Nothing to undo"
  ;;

post|selftest)
  TOTAL=8
  step "Checking the update finished"
  if [ "$JOB" = post ]; then
    bid=$(cat /proc/sys/kernel/random/boot_id)
    if [ "$(cat $PREFS/update-completed-on-boot-id 2>/dev/null)" = "$bid" ]; then log "update_engine: finished this boot"
        else fail "no finished update for this boot" "The update hasn't finished"; fi
  else
    if [ -s $PREFS/update-completed-on-boot-id ] && [ "$(cat $PREFS/update-completed-on-boot-id)" = "$(cat /proc/sys/kernel/random/boot_id)" ]; then
      finish skip "an update is waiting for a restart; the other slot is left alone" "An update is waiting for a restart"
    fi
    [ -f $D/pre-restored ] && finish skip "an update is in progress" "An update is in progress"
    log "selftest: no update, using slot $O as it is"
  fi
  step "Putting $NAME back on this slot"
  if [ -f $D/pre-restored ] && [ -f $D/active-patched.img ]; then
    readback $PS $D/active-patched.img || flash $D/active-patched.img $PS || fail "couldn't write $PS" "Couldn't put $NAME back on this slot"
    rm -f $D/pre-restored
  else log "this slot still has $NAME"; fi
  step "Reading the new init_boot"
  rm -f $D/new/stock.img $D/new/patched.img
  dd if=$PO of=$D/new/stock.img bs=1048576 2>/dev/null || fail "can't read $PO"
  step "Checking it's the original"
  if ! original $O $D/new/stock.img; then
    if [ -f $D/new/last-patched.img ] && readback $PO $D/new/last-patched.img; then
      finish ok "already installed (same image as the last run)" "$NAME already on the new system"
    fi
    [ "$JOB" = selftest ] && finish skip "slot $O holds a rooted or changed image, so there is nothing original to test on; nothing written" "The other slot can't be tested right now"
    fail "init_boot$O isn't the original for the new build" "The new init_boot isn't the original - left alone"
  fi
  step "Patching it with $NAME"
  patch $D/new/stock.img || fail "$NAME didn't write an image: $(echo "$out" | tail -2 | tr '\n' ' ')" "$NAME couldn't patch the new init_boot"
  log "patched: $kmi"
  step "Checking the patched image"
  patched $D/new/patched.img || fail "patched image has no $NAME" "The patched image is wrong - left alone"
  [ "$(stat -c %s $D/new/patched.img)" -le "$(blockdev --getsize64 $PO)" ] || fail "patched image too big" "The patched image is too big"
  step "Installing to inactive slot (After OTA)"
  if ! flash $D/new/patched.img $PO; then
    flash $D/new/stock.img $PO
    fail "couldn't write $PO; original put back" "Couldn't install - the new system keeps its original init_boot"
  fi
  cp -f $D/new/patched.img $D/new/last-patched.img
  step "Arming the first-boot guard"
  h=$D/history/$(date +%Y%m%d-%H%M%S)-$JOB; mkdir -p $h; cp $D/new/stock.img $D/new/patched.img $h/
  ls -dt $D/history/* | tail -n +4 | while read -r old; do rm -rf "$old"; done
  if [ "$JOB" = selftest ]; then
    flash $D/new/stock.img $PO && original $O $PO || fail "couldn't put the original back on $PO" "Selftest: couldn't put the original back"
    rm -f $D/new/last-patched.img
    finish ok "patched, installed and read back on $PO, original put back (KMI $kmi)" "Selftest passed"
  fi
  rm -f $D/guard-paused $D/guard.done
  printf 'slot=%s\nfrom=%s\ntries=0\ntime=%s\n' "$O" "$S" "$(date +%s)" > $D/guard
  finish ok "$NAME installed to init_boot$O ($kmi); guard armed" "Done - restart to finish"
  ;;
patchtest)
  # Writes nothing to any partition: patches a copy of this build's original init_boot with the root app and checks it.
  TOTAL=3
  step "Finding the original init_boot"
  [ -x $AVB ] || fail "psavb missing" "Update helper tools missing"
  find_original || fail "no original init_boot for $(inc) (checked both slots and $NAME's backup against vbmeta$S)" "No original init_boot for this system yet"
  log "original: from $FROM"
  step "Patching a copy with $NAME"
  cp -f $ST $D/tmp/test-stock.img
  patch $D/tmp/test-stock.img || { rm -f $D/tmp/test-stock.img; fail "$NAME couldn't patch: $(echo "$out" | tail -2 | tr '\n' ' ')" "$NAME couldn't patch the image"; }
  step "Checking the patched copy"
  patched $D/new/patched.img || { rm -f $D/new/patched.img $D/tmp/test-stock.img; fail "patched copy has no $NAME" "The patched copy is wrong"; }
  rm -f $D/new/patched.img $D/tmp/test-stock.img
  finish ok "patched a copy of the original with $NAME ($kmi); nothing written" "Test passed - $NAME can patch this system"
  ;;
*) echo "usage: psota.sh prepare|pre|post|abort|selftest|patchtest|detect [nonce]"; exit 2;;
esac
