package net.oceancanvas.v2;

import java.util.List;
import java.util.Collections;

public final class AdmissionTest {
    public static void main(String[] args) {
        var a=new Admission("quiet");
        if(a.next(56,0,0,List.of())!=0 || a.next(1,.85,0,List.of())!=0 ||
           a.next(1,0,12_000_000_000L,List.of(0L))!=0 ||
           a.next(1,0,0,Collections.nCopies(32,0L))!=0) throw new AssertionError("pressure");
        for(int i=0;i<30;i++) {
            int n=a.next(1,.4,0,List.of());
            if(n<=0 || n>32) throw new AssertionError("recovery");
        }
        if(a.next(1,.4,0,Collections.nCopies(31,0L))!=1) throw new AssertionError("headroom");
        System.out.println("AdmissionTest PASS");
    }
}
