package net.oceancanvas.v2;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;

/** Do not truncate the last good compressed tag while producing its replacement. */
public final class SavedDataCommit {
    private SavedDataCommit(){}
    @FunctionalInterface public interface Writer { void write(Path path) throws IOException; }

    public static boolean managed(Path path){
        Path dir=path.getParent();
        if(dir==null||dir.getFileName()==null)return false;
        String name=dir.getFileName().toString();
        return switch(path.getFileName().toString()){
            case "chunk_tickets.dat","raids.dat" -> name.equals("minecraft");
            case "planning_data.dat" -> name.equals("oceancanvas");
            default -> false;
        };
    }

    public static void replace(Path file,Writer writer)throws IOException{
        if(Files.isSymbolicLink(file))throw new IOException("Refusing linked saved data "+file);
        Path tmp=Files.createTempFile(file.getParent(),".oc-save-",".tmp");
        try{
            writer.write(tmp);
            try(var channel=FileChannel.open(tmp,StandardOpenOption.WRITE)){channel.force(true);}
            Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{
            Files.deleteIfExists(tmp);
        }
    }
}
