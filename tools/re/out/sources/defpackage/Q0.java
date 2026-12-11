package defpackage;

import java.util.Collections;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Set;
import java.util.Vector;

/* JADX INFO: loaded from: assets/cp.dat */
public final class Q0 {
    public static final Set c;
    public Hashtable a;
    public Vector b;

    static {
        HashSet hashSet = new HashSet();
        hashSet.add(O0.e);
        hashSet.add(O0.f);
        hashSet.add(O0.d);
        hashSet.add(O0.g);
        c = Collections.unmodifiableSet(hashSet);
    }
}
