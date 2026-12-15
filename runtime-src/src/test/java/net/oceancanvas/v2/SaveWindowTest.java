package net.oceancanvas.v2;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import net.oceancanvas.v2.operation.SaveWindow;

public final class SaveWindowTest {
    static void check(boolean b) { if(!b) throw new AssertionError(); }
    public static void main(String[] args) {
        var first = new CompletableFuture<Void>();
        var second = new CompletableFuture<Void>();
        var calls = new AtomicInteger();
        Supplier<CompletableFuture<Void>> sync = () -> calls.incrementAndGet()==1 ? first : second;
        var w=new SaveWindow(100);
        check(w.admit(99,false,sync) && calls.get()==0);
        check(w.admit(103,false,sync) && calls.get()==1);
        check(w.admit(202,false,sync));
        check(!w.admit(203,false,sync) && !w.admit(250,false,sync) && calls.get()==1);
        check(!w.admit(250,true,sync));
        first.complete(null);
        check(w.admit(250,false,sync) && calls.get()==2);
        check(!w.admit(255,true,sync));
        second.complete(null);
        check(w.admit(255,true,sync) && calls.get()==2);
        var failed=new SaveWindow(1);
        var io=new CompletableFuture<Void>();
        check(failed.admit(1,false,()->io));
        io.completeExceptionally(new java.io.IOException("injected failure"));
        try {
            failed.admit(2,true,sync);
            throw new AssertionError("Failed storage accepted");
        } catch(CompletionException expected) {
            check(expected.getCause() instanceof java.io.IOException);
        }
        System.out.println("SaveWindowTest PASS");
    }
}
