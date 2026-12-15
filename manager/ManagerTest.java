package net.oceancanvas.v2;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import javax.swing.SwingUtilities;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import net.oceancanvas.v2.RegionJob.Region;

public class ManagerTest {
    interface Check {void run() throws Exception;}
    static void refused(Check action) throws Exception {
        try {action.run(); throw new AssertionError("Expected refusal");}
        catch (IOException expected) {System.out.println("Refused "+expected.getMessage());}
    }
    public static void main(String[] args) throws Exception {
        Path root=Files.createTempDirectory("ocmanager");
        Path meta=Files.createDirectory(root.resolve("oceancanvas-native"));
        Files.writeString(root.resolve("level.dat"),"fixture");
        Path saved=meta.resolve("creation.saved");
        Path intent=meta.resolve("creation.intent");
        try(DataOutputStream out=new DataOutputStream(Files.newOutputStream(intent))){
            out.writeInt(1);out.writeLong(1);out.writeLong(2);
            out.writeUTF("minecraft:overworld");out.writeLong(4182026);out.writeUTF("26.2");
            for(int i:new int[]{-2000,-2000,2000,2000,-64,320,40,62})out.writeInt(i);
            out.writeBoolean(true);out.writeByte(5);
        }
        refused(()->WorldState.open(root));
        Files.copy(intent,saved);
        var initial=WorldState.open(root);
        assert initial.width()==4000 && initial.flags().contains("vegetation=true") &&
            initial.flags().contains("shipwrecks=false");
        var pair=Set.of(new Region(-1,-1),new Region(2,1));
        var locked=initial.change(pair,true);
        assert WorldState.open(root).locks().equals(pair);
        refused(()->initial.change(pair,false));
        refused(()->locked.change(Set.of(new Region(-5,0)),true));
        try(var file=FileChannel.open(root.resolve("session.lock"),StandardOpenOption.WRITE);
            var lock=file.lock()){
            refused(()->locked.change(pair,false));
        }
        var pending=Files.writeString(meta.resolve(RegionJob.JOB),"1 1");
        refused(()->WorldState.open(root)); Files.delete(pending);
        assert locked.change(pair,false).locks().isEmpty();
        Files.writeString(saved,"corrupt");
        refused(()->WorldState.open(root));
        if(!java.awt.GraphicsEnvironment.isHeadless())SwingUtilities.invokeAndWait(()->{
            var m=new Manager();
            try{
                m.world=locked; m.title.setText("OceanCanvas   /   Test world");
                m.info.setText("4000 × 4000    •    Seed 4182026    •    Structures on");
                m.flags.setText(locked.flags());m.flags.setCaretPosition(0);
                m.addNotify();m.validate();m.refresh();
                int x=m.chart.getWidth()/2,y=m.chart.getHeight()/2;
                assert m.chart.at(x-1,y-1).equals(new Region(-1,-1));
                click(m,x-1,y-1,0);
                assert m.unlock.isEnabled() && !m.vanilla.isEnabled();
                click(m,x+1,y+1,MouseEvent.CTRL_DOWN_MASK);
                assert m.selected.size()==2 && !m.rewipe.isEnabled();
                click(m,x+1,y+1,0);
                assert m.vanilla.isEnabled() && m.rewipe.isEnabled();
                if(args.length>0){
                    var image=new BufferedImage(m.getWidth(),m.getHeight(),BufferedImage.TYPE_INT_RGB);
                    var g=image.createGraphics();m.getContentPane().printAll(g);g.dispose();
                    javax.imageio.ImageIO.write(image,"png",new File(args[0]));
                }
            } catch(IOException ex){throw new RuntimeException(ex);}
            finally{m.dispose();}
            System.out.println("PASS graphical selection and control states");
        });
        System.out.println("PASS world metadata and lock tests");
    }
    static void click(Manager m,int x,int y,int mods) {
        m.chart.dispatchEvent(new MouseEvent(m.chart,MouseEvent.MOUSE_PRESSED,0,mods,x,y,0,0,1,false,1));
    }
}
