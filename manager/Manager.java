package net.oceancanvas.v2;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import net.oceancanvas.v2.RegionJob.Region;

public final class Manager extends JFrame {
    static final Color NAVY=new Color(12,36,55), SEA=new Color(25,112,147),
        LOCK=new Color(204,120,45), LAND=new Color(45,134,100), EDGE=new Color(83,104,124);
    final Set<Region> selected=new HashSet<>();
    final Chart chart=new Chart();
    final JLabel title=new JLabel("Open a stopped world"), info=new JLabel("Select the folder containing level.dat.");
    final JLabel status=new JLabel("Ready"), detail=new JLabel("Select a region on the map.");
    final JTextField flags=new JTextField();
    final JPanel controls=new JPanel(new GridLayout(0,1,6,6));
    final JButton browse=new JButton("Open world…");
    final JButton protect=button("Protect selection",()->change(true));
    final JButton unlock=button("Remove protection",()->change(false));
    final JButton backup=button("Back up world…",this::backup);
    final JButton vanilla=button("Restore to Vanilla…",()->prepare("vanilla"));
    final JButton rewipe=button("Rewipe to Canvas…",()->prepare("rewipe"));
    WorldState world;
    boolean busy;

    JButton button(String name,Runnable action) {
        JButton b=new JButton(name);
        b.addActionListener(e->action.run());
        controls.add(b);
        return b;
    }

    Manager() {
        super("OceanCanvas  /  World Manager");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(825,610));
        var body=new JPanel(new BorderLayout(18,16));
        body.setBorder(BorderFactory.createEmptyBorder(20,22,16,22));
        setContentPane(body);
        var header=new JPanel(new BorderLayout());
        var labels=new JPanel(new GridLayout(2,1));
        title.setFont(new Font("Dialog",Font.BOLD,22)); title.setForeground(NAVY);
        labels.add(title); labels.add(info);
        header.add(labels); header.add(browse,BorderLayout.EAST);
        browse.addActionListener(e->{
            var fc=new JFileChooser();
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if(fc.showOpenDialog(this)==JFileChooser.APPROVE_OPTION) open(fc.getSelectedFile().toPath());
        });
        body.add(header,BorderLayout.NORTH);
        body.add(chart);
        var side=new JPanel(new BorderLayout(0,14));
        side.setPreferredSize(new Dimension(245,400));
        var legend=new JPanel(new GridLayout(0,1,0,4));
        Color[] colors={SEA,LAND,LOCK,EDGE};
        String[] names={"Canvas","Vanilla","Protected","Partial edge"};
        for(int i=0;i<4;i++){
            var item=new JLabel("  "+names[i]); item.setOpaque(true);
            item.setBackground(colors[i]); item.setForeground(Color.WHITE); legend.add(item);
        }
        side.add(legend,BorderLayout.NORTH);
        side.add(controls,BorderLayout.CENTER);
        detail.setPreferredSize(new Dimension(245,72));
        side.add(detail,BorderLayout.SOUTH);
        body.add(side,BorderLayout.EAST);
        var foot=new JPanel(new GridLayout(3,1));
        foot.add(new JLabel("Launch settings   /   Copy these JVM options before -jar"));
        flags.setEditable(false); foot.add(flags); foot.add(status);
        body.add(foot,BorderLayout.SOUTH);
        refresh(); setSize(960,740); setLocationRelativeTo(null);
    }

    void open(Path path) {
        world=null;
        selected.clear();
        flags.setText("");
        title.setText("Open a stopped world");
        info.setText("Select the folder containing level.dat.");
        work("Reading world…",()->WorldState.open(path),w->{
            world=w; selected.clear(); title.setText("OceanCanvas   /   "+w.root().getFileName());
            info.setText(w.width()+" × "+w.width()+"    •    Seed "+w.seed()+"    •    Structures "+(w.structures()?"on":"off"));
            flags.setText(w.flags()); flags.setCaretPosition(0);
            status.setText("Click a region. Ctrl-click to select several. North is up.");
        });
    }

    void refresh() {
        browse.setEnabled(!busy); backup.setEnabled(!busy && world!=null);
        boolean any=!busy && world!=null && !selected.isEmpty();
        protect.setEnabled(any && !world.locks().containsAll(selected));
        unlock.setEnabled(any && !Collections.disjoint(world.locks(),selected));
        boolean one=any && selected.size()==1 && !unlock.isEnabled() && selected.iterator().next().inside(world.area());
        vanilla.setEnabled(one); rewipe.setEnabled(one);
        if(selected.size()==1){
            Region r=selected.iterator().next();
            detail.setText("<html>Region "+r.x()+", "+r.z()+"<br>"+Manager.bounds(r)+"<br>"+
              (world.locks().contains(r)?"Protected":!r.inside(world.area())?"Partial edge • protection only":
              world.vanilla().contains(r)?"Vanilla":"Ocean canvas")+"</html>");
        } else detail.setText(selected.isEmpty()?"Select a region on the map.":selected.size()+" regions selected");
        chart.repaint();
    }

    static String bounds(Region r) {
        return "X "+r.x()*512+"…"+(r.x()*512+511)+"   Z "+r.z()*512+"…"+(r.z()*512+511);
    }

    <T> void work(String message, Callable<T> task, Consumer<T> done) {
        busy=true; refresh(); status.setText(message); setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        new SwingWorker<T,Void>(){
            protected T doInBackground() throws Exception { return task.call(); }
            protected void done(){
                busy=false; setDefaultCloseOperation(EXIT_ON_CLOSE);
                try { done.accept(get()); }
                catch(Exception error){
                    Throwable cause=error.getCause()==null?error:error.getCause();
                    status.setText("Operation stopped. Review the message before retrying.");
                    JOptionPane.showMessageDialog(Manager.this,cause.toString(),"OceanCanvas",JOptionPane.ERROR_MESSAGE);
                }
                refresh();
            }
        }.execute();
    }

    boolean confirm(String msg) {
        return JOptionPane.showConfirmDialog(this,msg,"Review changes",JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE)==JOptionPane.OK_OPTION;
    }

    void change(boolean add) {
        var set=Set.copyOf(selected);
        if(!confirm((add?"Protect ":"Remove protection from ")+set.size()+" selected region(s) in "+world.root()+"?\n"+
                "This changes the protection file. Older backups retain their original rules.")) return;
        work("Saving protection…",()->world.change(set,add),w->{
            world=w; status.setText(w.locks().size()+" protected regions. Take a new backup before recovery.");
        });
    }

    Path choose(String name,String suffix) {
        var fc=new JFileChooser(world.root().getParent().toFile());
        fc.setDialogTitle(name);
        fc.setSelectedFile(world.root().resolveSibling(world.root().getFileName()+suffix).toFile());
        return fc.showSaveDialog(this)==JFileChooser.APPROVE_OPTION ? fc.getSelectedFile().toPath() : null;
    }

    void backup() {
        Path path=choose("Select a new ZIP file","-backup.zip");
        if(path!=null) work("Backing up and checking archive…",()->{world.backup(path);return path;},
            p->status.setText("Backup saved to "+p));
    }

    void prepare(String mode) {
        Region r=selected.iterator().next();
        Path dest=choose("Choose an unused world name","-"+mode+"-"+r.x()+"-"+r.z());
        if(dest==null)return;
        Path zip=dest.resolveSibling(dest.getFileName()+"-before.zip");
        if(!confirm("Create and verify a full backup at\n"+zip+"\nThen check for structure crossings?"))return;
        work("Backing up and checking structure boundaries…",()->world.prepare(mode,r,zip,dest),preview->{
            status.setText("Backup saved to "+zip);
            if(!confirm("Prepare "+mode+" in a new copy at\n"+dest+"\n"+Manager.bounds(r)+
                "\nAll edits, containers, entities and POIs in these 1,024 chunks will be replaced in the copy."+
                "\nTerrain seams and new crossing structures are possible. The source stays intact."))return;
            work("Preparing a new world…",()->{preview.confirm();return dest;},p->{
                status.setText("Prepared "+p);
                JOptionPane.showMessageDialog(this,"Set level-name to the new copy in its server folder.\n"+
                   "Use matching server settings and the displayed JVM options.\nWait for OC finished COMPLETE before playing.");
            });
        });
    }

    final class Chart extends JPanel {
        Chart() {
            setBackground(NAVY);
            var mouse=new MouseAdapter(){
                public void mousePressed(MouseEvent e){
                    if(world==null || busy)return;
                    Region r=at(e.getX(),e.getY());
                    if(r==null)return;
                    if(!e.isControlDown() && !e.isMetaDown())selected.clear();
                    if(!selected.add(r))selected.remove(r);
                    refresh();
                }
                public void mouseMoved(MouseEvent e){
                    Region r=at(e.getX(),e.getY());
                    setToolTipText(r==null?null:"Region "+r+"   "+Manager.bounds(r));
                }
            };
            addMouseListener(mouse); addMouseMotionListener(mouse);
        }
        int radius(){return (world.width()+1023)/1024;}
        int cell(){return Math.max(1,(Math.min(getWidth(),getHeight())-48)/(2*radius()));}
        Region at(int x,int y) {
            if(world==null)return null;
            int i=Math.floorDiv(x-getWidth()/2,cell()),j=Math.floorDiv(y-getHeight()/2,cell());
            return i>=-radius() && i<radius() && j>=-radius() && j<radius()?new Region(i,j):null;
        }
        protected void paintComponent(Graphics g){
            super.paintComponent(g);
            int cx=getWidth()/2,cy=getHeight()/2;
            g.setColor(Color.WHITE);
            if(world==null){g.drawString("Open a world to view its regions.",cx-95,cy);return;}
            int n=radius(),s=cell();
            for(int z=-n;z<n;z++)for(int x=-n;x<n;x++){
                var r=new Region(x,z);
                int left=cx+x*s,top=cy+z*s;
                g.setColor(world.locks().contains(r)?LOCK:!r.inside(world.area())?EDGE:world.vanilla().contains(r)?LAND:SEA);
                g.fillRect(left,top,s-1,s-1);
                g.setColor(Color.WHITE);
                if(selected.contains(r)){
                    g.drawRect(left,top,s-2,s-2); g.drawRect(left+1,top+1,s-4,s-4);
                }
                if(s>=48)g.drawString(x+", "+z,left+5,top+s/2+4);
            }
            g.drawString("N",cx-4,cy-n*s-7);
            g.drawOval(cx-3,cy-3,6,6);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(()->{
            var manager=new Manager(); manager.setVisible(true);
            if(args.length==1)manager.open(Path.of(args[0]));
        });
    }
}
