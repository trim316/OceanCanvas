set -euo pipefail
repo=$PWD
lab=$(mktemp -d)
cd "$lab"
mkdir -p app/mods
sudo apt-get update -qq
sudo apt-get install -y -qq --no-install-recommends cloud-image-utils qemu-system-x86 qemu-utils
curl -fsSLO --retry 3 https://cloud-images.ubuntu.com/noble/current/noble-server-cloudimg-amd64.img
curl -fsSL https://cloud-images.ubuntu.com/noble/current/SHA256SUMS | grep ' noble-server-cloudimg-amd64.img$\|\*noble-server-cloudimg-amd64.img$' | sha256sum -c
qemu-img resize noble-server-cloudimg-amd64.img +8G
ssh-keygen -q -t ed25519 -N '' -f key
printf '#cloud-config\nssh_authorized_keys:\n - %s\n' "$(cat key.pub)" > user-data
cloud-localds seed.img user-data
boot(){
  sudo setfacl -m u:$(id -un):rw /dev/kvm
  qemu-system-x86_64 -enable-kvm -m 4096 -smp 2 -display none -serial file:serial.log -no-reboot -drive file=noble-server-cloudimg-amd64.img,if=virtio,cache=none,format=qcow2 -drive file=seed.img,format=raw,if=virtio -nic user,hostfwd=tcp:127.0.0.1:2287-:22 &
  guest=$!
  for i in {1..100}; do
    kill -0 "$guest" || return 1
    if remote true 2>/dev/null; then return; fi
    sleep 2
  done
  tail -40 serial.log
  exit 1
}
remote(){ ssh -o StrictHostKeyChecking=no -o UserKnownHostsFile=known -o ConnectTimeout=3 -i key -p 2287 ubuntu@127.0.0.1 "$@"; }
echo 'allprojects { afterEvaluate { tasks.register("powerRuntime",Copy){ from configurations.runtimeClasspath; into file(System.getProperty("lab.libs")) } } }' > libs.gradle
(cd "$repo/runtime-src"; bash gradlew -I "$lab/libs.gradle" -Dlab.libs="$lab/app/lib" powerRuntime)
(cd "$repo/release/v1.21" && sha256sum -c JAR-SHA256.txt)
cp "$repo"/release/v1.21/oceancanvas-26.4.1-v253.125.75.0.jar app/mods/oceancanvas.jar
cp app/lib/fabric-api-0.170.0+26.4.1.jar app/mods/ || curl -fLsS --retry 3 -o app/mods/fabric-api.jar https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/0.170.0+26.4.1/fabric-api-0.170.0+26.4.1.jar
sha256sum app/mods/oceancanvas.jar
sed 's/vm.exit(87)/Thread.sleep(600000)/' "$repo/scripts/native/transaction/Interrupt.java" > app/Interrupt.java
cp "$repo/scripts/native/power/test.sh" app/
boot
tar -C "$JAVA_HOME" -cf - . | remote 'mkdir jdk && tar -C jdk -xf -'
tar cf - app | remote 'tar xf -'
remote 'cd app && bash test.sh cut' > result 2>&1 &
client=$!
for i in {1..360}; do
  if grep -qx CUT_POWER result; then break; fi
  if ! kill -0 "$client"; then break; fi
  sleep 2
done
cat result
grep -qx CUT_POWER result
kill -KILL "$guest"
wait "$guest" || true
wait "$client" || true
boot
remote 'cd app && bash test.sh restart'
