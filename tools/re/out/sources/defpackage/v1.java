package defpackage;

import java.util.Enumeration;

/* JADX INFO: loaded from: assets/cp.dat */
public final class v1 extends AbstractC0030n {
    public E a;
    public C0017g0 b;

    public static v1 i(Object obj) {
        if (obj instanceof v1) {
            return (v1) obj;
        }
        if (obj == null) {
            return null;
        }
        AbstractC0051y abstractC0051yT = AbstractC0051y.t(obj);
        v1 v1Var = new v1();
        if (abstractC0051yT.w() != 2) {
            throw new IllegalArgumentException("Bad sequence size: " + abstractC0051yT.w());
        }
        Enumeration enumerationV = abstractC0051yT.v();
        v1Var.a = E.i(enumerationV.nextElement());
        v1Var.b = C0017g0.t(enumerationV.nextElement());
        return v1Var;
    }

    @Override // defpackage.InterfaceC0016g
    public final AbstractC0045v e() {
        C0018h c0018h = new C0018h(2);
        c0018h.a(this.a);
        c0018h.a(this.b);
        C0038r0 c0038r0 = new C0038r0(c0018h);
        c0038r0.c = -1;
        return c0038r0;
    }
}
