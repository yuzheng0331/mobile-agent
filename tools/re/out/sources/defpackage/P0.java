package defpackage;

import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Vector;

/* JADX INFO: loaded from: assets/cp.dat */
public final class P0 extends AbstractC0030n {
    public Hashtable a;
    public Vector b;

    @Override // defpackage.InterfaceC0016g
    public final AbstractC0045v e() {
        Vector vector = this.b;
        C0018h c0018h = new C0018h(vector.size());
        Enumeration enumerationElements = vector.elements();
        while (enumerationElements.hasMoreElements()) {
            c0018h.a((O0) this.a.get((C0036q) enumerationElements.nextElement()));
        }
        C0038r0 c0038r0 = new C0038r0(c0018h);
        c0038r0.c = -1;
        return c0038r0;
    }
}
