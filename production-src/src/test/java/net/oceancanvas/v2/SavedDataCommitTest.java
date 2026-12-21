package net.oceancanvas.v2;

import java.io.IOException;
import java.nio.file.*;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SavedDataCommitTest {
    @Test void interruptedAndSuccessfulWrites(@TempDir Path dir)throws Exception{
        var root=Files.createDirectory(dir.resolve("minecraft"));
        for(String name:new String[]{"raids.dat","chunk_tickets.dat"}){
            var target=root.resolve(name);
            assertTrue(SavedDataCommit.managed(target));
            Files.writeString(target,"old");
            assertThrows(IOException.class,()->SavedDataCommit.replace(target,tmp->{
                try(var gzip=new GZIPOutputStream(Files.newOutputStream(tmp))){
                    gzip.write(42);
                    assertEquals("old",Files.readString(target));
                    throw new IOException("interrupted");
                }
            }));
            assertEquals("old",Files.readString(target));
            SavedDataCommit.replace(target,tmp->Files.writeString(tmp,"next"));
            assertEquals("next",Files.readString(target));
        }
        try(var files=Files.list(root)){assertEquals(2L,files.count());}
    }
    @Test void onlyNamedDataTypes(){
        assertTrue(SavedDataCommit.managed(Path.of("oceancanvas","planning_data.dat")));
        assertFalse(SavedDataCommit.managed(Path.of("third_party","raids.dat")));
        assertFalse(SavedDataCommit.managed(Path.of("minecraft","other.dat")));
    }
}
