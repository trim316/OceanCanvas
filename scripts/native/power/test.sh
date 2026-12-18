set -Eeu
export PATH="$HOME/jdk/bin:$PATH"
trap 'tail -100 server.log; cat debug.log 2>/dev/null || true' ERR
echo eula=true > eula.txt
printf 'level-seed=4182026\nserver-ip=127.0.0.1\nonline-mode=false\nview-distance=3\nsimulation-distance=3\npause-when-empty-seconds=-1\n' > server.properties
mkfifo "cmd-$1"
exec 3<>"cmd-$1"
phase=$1
if [ "$phase" = restart ]; then
  # Simulate a full replacement volume in a disposable mount namespace.
  region=world/dimensions/minecraft/overworld/region
  test -f "$region/r.0.0.mca"
  mkdir limited
  sudo mount -t tmpfs -o size=256M,uid=$(id -u),gid=$(id -g),mode=0755 tmpfs limited
  test "$(findmnt -n -o FSTYPE -T limited)" = tmpfs
  cp "$region"/*.mca limited/
  sudo mount --bind limited "$region"
  dd if=/dev/zero of=limited/fill bs=4096 count=65536 status=none 2>fill.log || grep 'No space left' fill.log
  sha256sum "$region/r.0.0.mca" > before.sha
  timeout 120 java -Xmx2G -XX:ActiveProcessorCount=2 -Doceancanvas.newSize=500 -Doceancanvas.profile=overnight -Doceancanvas.vegetation=true -cp 'lib/*' net.fabricmc.loader.impl.launch.knot.KnotServer nogui >server.log 2>&1 || true
  grep 'Recovery rollback failed' server.log || { tail -60 server.log; exit 1; }
  grep 'No space left' server.log
  test -f world/oceancanvas-native/maintenance/txn-*/armed
  sha256sum -c before.sha
  sudo umount "$region"
  sudo umount limited
fi
launch(){
  ls lib | grep -E "fabric-api-|minecraft-|fabric-loader" || true
  java -Xmx2G -XX:ActiveProcessorCount=2 -Doceancanvas.newSize=500 -Doceancanvas.profile=overnight -Doceancanvas.vegetation=true -agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:50275 -cp 'lib/*' net.fabricmc.loader.impl.launch.knot.KnotServer nogui <&3 >server.log 2>&1 &
  pid=$!
  expect 'Done ('
}
expect(){
  for i in {1..240}; do
    if grep -F "$1" server.log; then return; fi
    kill -0 "$pid" || return 1
    sleep 1
  done
  return 1
}
send(){ echo "$*" >&3; }
launch
if [ "$phase" = restart ]; then
  expect 'OC rolled back interrupted recovery'
  send forceload add 48 48
  sleep 4
  send execute if block 52 80 52 minecraft:stone run say RESTORED_POWER
  expect RESTORED_POWER
  send stop
  wait "$pid"
  exit
fi
expect 'OC finished COMPLETE'
send stop
wait "$pid"
mkdir oceancanvas-donors
java -cp 'mods/*' net.oceancanvas.v2.WorldArchive backup world oceancanvas-donors/source.zip
launch
send gamerule minecraft:spawn_mobs false
send forceload add 48 48
sleep 4
send 'kill @e[type=!minecraft:player]'
send tick freeze
send setblock 52 80 52 minecraft:stone
send save-all flush
expect 'Saved the game'
java --add-modules jdk.jdi Interrupt.java 50275 >debug.log 2>&1 &
for i in {1..40}; do if grep READY debug.log; then break; fi; sleep 1; done
grep READY debug.log
task='oceancanvas manager workflow recover source 3 3 3 3'
send "$task"
expect 'Confirm '
send "$task $(grep -oE 'Confirm [a-f0-9]+' server.log|tail -1|cut -d' ' -f2)"
for i in {1..60}; do
  if grep INTERRUPTED debug.log; then echo CUT_POWER; sleep 600; exit 1; fi
  sleep 1
done
exit 1
