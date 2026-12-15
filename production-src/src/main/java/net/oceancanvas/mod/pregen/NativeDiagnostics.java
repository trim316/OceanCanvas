package net.oceancanvas.mod.pregen;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import net.fabricmc.loader.api.FabricLoader;
import net.oceancanvas.mod.OceanCanvas;

/** Observations from the running production scheduler. External disk audits remain separate. */
final class NativeDiagnostics {
    static void write(Path root,UUID id,int width,int count,int pending,int tickets,long duration) throws IOException {
        var paths=FabricLoader.getInstance().getModContainer("oceancanvas").orElseThrow().getOrigin().getPaths();
        if(paths.size()!=1 || !Files.isRegularFile(paths.getFirst())) throw new IOException("Expected one installed JAR");
        byte[] intent=Files.readAllBytes(root.resolve("creation.intent"));
        if(!Arrays.equals(intent,Files.readAllBytes(root.resolve("creation.saved"))))
            throw new IOException("Unconfirmed native save");
        var properties=new Properties();
        properties.setProperty("build",OceanCanvas.VERSION);
        properties.setProperty("worldUuid",id.toString());
        properties.setProperty("path","PregenManager.NativeJob");
        properties.setProperty("widthBlocks",Integer.toString(width));
        properties.setProperty("verifiedFullAndLit",Integer.toString(count));
        properties.setProperty("outstandingChunks",Integer.toString(pending));
        properties.setProperty("outstandingTickets",Integer.toString(tickets));
        properties.setProperty("elapsedMillis",Long.toString(duration));
        try {
            var sha=MessageDigest.getInstance("SHA-256");
            var hex=HexFormat.of();
            properties.setProperty("creationSha256",hex.formatHex(sha.digest(intent)));
            try(var in=new DigestInputStream(Files.newInputStream(paths.getFirst()),sha)) {
                in.transferTo(OutputStream.nullOutputStream());
            }
            properties.setProperty("jarSha256",hex.formatHex(sha.digest()));
        } catch(NoSuchAlgorithmException e) {throw new IOException(e);}
        var dest=root.resolve("native-diagnostics-"+id+".zip");
        try(var zip=new ZipOutputStream(Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW))) {
            zip.putNextEntry(new ZipEntry("generation.properties"));
            properties.store(zip,"Runtime evidence only. Requires independent offline verification.");
            zip.closeEntry();
        }
        OceanCanvas.LOGGER.info("(Ocean Canvas) Diagnostic bundle {} written to {}",id,dest);
    }
}
