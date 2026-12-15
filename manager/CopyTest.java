package net.oceancanvas.v2;

import java.nio.file.*;
import java.util.Set;
import net.oceancanvas.v2.RegionJob.Region;

/** Exercise the packaged manager against an isolated restore of the measured 4k archive. */
public class CopyTest {
    public static void main(String[] args) throws Exception {
        Path lab=Files.createTempDirectory(Path.of(args[1]),"ocean-copy-");
        Path root=lab.resolve("source");
        WorldArchive.main(new String[]{"restore",args[0],root.toString()});
        WorldState source=WorldState.open(root);
        Region r=new Region(1,1);
        assert source.width()==4000 && source.seed()==4182026 && source.rules()==1;
        var locked=source.change(Set.of(r,new Region(-1,-1)),true);
        try {
            locked.prepare("vanilla",r,lab.resolve("blocked.zip"),lab.resolve("blocked"));
            throw new AssertionError("Locked selection admitted");
        } catch(java.io.IOException expected) { assert expected.getMessage().contains("unlocked"); }
        var free=locked.change(Set.of(r),false);
        Path zip=lab.resolve("before.zip"), copy=lab.resolve("new-world");
        var preview=free.prepare("vanilla",r,zip,copy);
        assert Files.notExists(copy);
        var changed=free.change(Set.of(r),true);
        try {
            preview.confirm();
            throw new AssertionError("Accepted stale selection");
        } catch(java.io.IOException expected){assert expected.getMessage().contains("changed");}
        assert Files.notExists(copy);
        changed.change(Set.of(r),false);
        preview.confirm();
        assert Files.readString(copy.resolve("oceancanvas-native/regenerate.pending")).equals("1 1");
        assert Files.readString(copy.resolve("oceancanvas-native/protected.regions")).strip().equals("-1 -1");
        String region="dimensions/minecraft/overworld/region/r.1.1.mca";
        assert Files.exists(root.resolve(region)) && Files.notExists(copy.resolve(region));
        assert WorldState.open(root).equals(free);
        System.out.println("PASS real-world preview, lock changes, isolated copy and pending metadata");
    }
}
