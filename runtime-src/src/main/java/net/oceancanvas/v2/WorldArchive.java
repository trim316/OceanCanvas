package net.oceancanvas.v2;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.zip.*;
import static java.nio.file.StandardOpenOption.*;

/** Offline whole-save backup and restore. Never modify a region or overwrite a save. */
public final class WorldArchive {
    private WorldArchive() {}
    public static void main(String[] args) throws IOException {
        if (args.length!=3 || !(args[0].equals("backup") || args[0].equals("restore")))
            throw new IllegalArgumentException("backup WORLD NEW.zip or restore ARCHIVE.zip NEW_WORLD");
        var input=Path.of(args[1]).toRealPath();
        var dest=Path.of(args[2]).toAbsolutePath().normalize();
        dest=dest.getParent().toRealPath().resolve(dest.getFileName());
        if(!Files.notExists(dest, LinkOption.NOFOLLOW_LINKS) || dest.startsWith(input))
            throw new IOException("Select a new destination outside the source");
        var stage=dest.resolveSibling(dest.getFileName()+".partial");
        if(args[0].equals("backup")) backup(input,stage);
        else restore(input,stage);
        Files.move(stage,dest);
        System.out.println("Completed "+args[0]+" to "+dest);
    }

    private static void backup(Path root, Path stage) throws IOException {
        if(!Files.isRegularFile(root.resolve("level.dat"),LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Missing level.dat");
        var session=root.resolve("session.lock");
        if (Files.isSymbolicLink(session)) throw new IOException("Invalid session lock");
        try(var channel=FileChannel.open(session,WRITE,CREATE,LinkOption.NOFOLLOW_LINKS);
            var lock=channel.tryLock()) {
            if(lock==null) throw new IOException("Stop Minecraft before backing up");
            try(var files=Files.walk(root);
                var out=new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(stage,CREATE_NEW)))) {
                out.setLevel(1);
                for (var it=files.iterator();it.hasNext();) {
                    var path=it.next();
                    if(path.equals(session) || Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS)) continue;
                    if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))
                        throw new IOException("Refusing non-regular file "+path);
                    var entry=new ZipEntry(root.relativize(path).toString().replace(File.separatorChar,'/'));
                    out.putNextEntry(entry);
                    Files.copy(path,out);
                    out.closeEntry();
                }
            }
        }
        try(var zip=new ZipInputStream(new BufferedInputStream(Files.newInputStream(stage)))) {
            while(zip.getNextEntry()!=null) zip.transferTo(OutputStream.nullOutputStream());
        }
    }

    private static void restore(Path input, Path stage) throws IOException {
        try(var archive=new ZipFile(input.toFile())) {
            if(archive.getEntry("level.dat")==null) throw new IOException("Expected world contents at ZIP root");
            long size=0;
            for(var entries=archive.entries();entries.hasMoreElements();) {
                var e=entries.nextElement();
                if(e.getSize()<0) throw new IOException("Unknown entry size");
                size=Math.addExact(size,e.getSize());
            }
            if(size>Files.getFileStore(stage.getParent()).getUsableSpace()-512_000_000L)
                throw new IOException("Insufficient disk space");
            Files.createDirectory(stage);
            for(var entries=archive.entries();entries.hasMoreElements();) {
                var e=entries.nextElement();
                var name=e.getName();
                var target=stage.resolve(name).normalize();
                if(!target.startsWith(stage) || name.contains(":") || name.contains("\\") || name.startsWith("/"))
                    throw new IOException("Invalid entry "+name);
                if(e.isDirectory() || name.equals("session.lock")) continue;
                Files.createDirectories(target.getParent());
                try(var in=new CheckedInputStream(archive.getInputStream(e),new CRC32());
                    var out=Files.newOutputStream(target,CREATE_NEW)) {
                    if(in.transferTo(out)!=e.getSize() || in.getChecksum().getValue()!=e.getCrc())
                        throw new IOException("Damaged entry "+name);
                }
            }
        }
    }
}
