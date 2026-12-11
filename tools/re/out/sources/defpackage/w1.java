package defpackage;

import java.io.IOException;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Vector;

/* JADX INFO: loaded from: assets/cp.dat */
public final class w1 extends AbstractC0030n {
    public AbstractC0051y a;
    public C0028m b;
    public C0028m c;
    public E d;
    public B1 e;
    public y1 f;
    public y1 g;
    public B1 h;
    public v1 i;
    public C0017g0 j;
    public C0017g0 k;
    public P0 l;

    public static w1 i(InterfaceC0016g interfaceC0016g) {
        int i;
        boolean z;
        boolean z2;
        P0 p0;
        O0 o0;
        C0012e c0012e;
        int i2 = 3;
        if (interfaceC0016g instanceof w1) {
            return (w1) interfaceC0016g;
        }
        if (interfaceC0016g == null) {
            return null;
        }
        AbstractC0051y abstractC0051yT = AbstractC0051y.t(interfaceC0016g);
        w1 w1Var = new w1();
        w1Var.a = abstractC0051yT;
        if (abstractC0051yT.u(0) instanceof X) {
            w1Var.b = (C0028m) C0028m.c.c((X) abstractC0051yT.u(0), true);
            i = 0;
        } else {
            w1Var.b = new C0028m(0L);
            i = -1;
        }
        if (w1Var.b.t(0)) {
            z = true;
            z2 = false;
        } else if (w1Var.b.t(1)) {
            z2 = true;
            z = false;
        } else {
            if (!w1Var.b.t(2)) {
                throw new IllegalArgumentException("version number not recognised");
            }
            z = false;
            z2 = false;
        }
        w1Var.c = C0028m.r(abstractC0051yT.u(i + 1));
        w1Var.d = E.i(abstractC0051yT.u(i + 2));
        w1Var.e = B1.i(abstractC0051yT.u(i + 3));
        AbstractC0051y abstractC0051y = (AbstractC0051y) abstractC0051yT.u(i + 4);
        w1Var.f = y1.i(abstractC0051y.u(0));
        w1Var.g = y1.i(abstractC0051y.u(1));
        w1Var.h = B1.i(abstractC0051yT.u(i + 5));
        int i3 = i + 6;
        w1Var.i = v1.i(abstractC0051yT.u(i3));
        int iW = (abstractC0051yT.w() - i3) - 1;
        if (iW != 0 && z) {
            throw new IllegalArgumentException("version 1 certificate contains extra data");
        }
        while (iW > 0) {
            X x = (X) abstractC0051yT.u(i3 + iW);
            int i4 = x.c;
            if (i4 == 1) {
                AbstractC0045v abstractC0045vS = x.s();
                w1Var.j = abstractC0045vS instanceof C0017g0 ? C0017g0.t(abstractC0045vS) : new C0017g0(r.r(abstractC0045vS).a, true);
            } else if (i4 == 2) {
                AbstractC0045v abstractC0045vS2 = x.s();
                w1Var.k = abstractC0045vS2 instanceof C0017g0 ? C0017g0.t(abstractC0045vS2) : new C0017g0(r.r(abstractC0045vS2).a, true);
            } else {
                if (i4 != i2) {
                    throw new IllegalArgumentException("Unknown tag encountered in structure: " + x.c);
                }
                if (z2) {
                    throw new IllegalArgumentException("version 2 certificate cannot contain extensions");
                }
                AbstractC0051y abstractC0051y2 = (AbstractC0051y) AbstractC0051y.b.c(x, true);
                if (abstractC0051y2 != null) {
                    AbstractC0051y abstractC0051yT2 = AbstractC0051y.t(abstractC0051y2);
                    p0 = new P0();
                    p0.a = new Hashtable();
                    p0.b = new Vector();
                    Enumeration enumerationV = abstractC0051yT2.v();
                    while (enumerationV.hasMoreElements()) {
                        Object objNextElement = enumerationV.nextElement();
                        C0036q c0036q = O0.d;
                        if (objNextElement instanceof O0) {
                            o0 = (O0) objNextElement;
                        } else if (objNextElement != null) {
                            AbstractC0051y abstractC0051yT3 = AbstractC0051y.t(objNextElement);
                            O0 o1 = new O0();
                            if (abstractC0051yT3.w() == 2) {
                                o1.a = C0036q.t(abstractC0051yT3.u(0));
                                o1.b = false;
                                o1.c = r.r(abstractC0051yT3.u(1));
                            } else {
                                if (abstractC0051yT3.w() != i2) {
                                    throw new IllegalArgumentException("Bad sequence size: " + abstractC0051yT3.w());
                                }
                                o1.a = C0036q.t(abstractC0051yT3.u(0));
                                Object objU = abstractC0051yT3.u(1);
                                if (objU == null || (objU instanceof C0012e)) {
                                    c0012e = (C0012e) objU;
                                } else {
                                    if (!(objU instanceof byte[])) {
                                        throw new IllegalArgumentException("illegal object in getInstance: ".concat(objU.getClass().getName()));
                                    }
                                    try {
                                        AbstractC0045v abstractC0045vO = AbstractC0045v.o((byte[]) objU);
                                        if (!C0012e.class.isInstance(abstractC0045vO)) {
                                            throw new IllegalStateException("unexpected object: ".concat(abstractC0045vO.getClass().getName()));
                                        }
                                        c0012e = (C0012e) abstractC0045vO;
                                    } catch (IOException e) {
                                        throw new IllegalArgumentException("failed to construct boolean from byte[]: " + e.getMessage());
                                    }
                                }
                                o1.b = c0012e.s();
                                o1.c = r.r(abstractC0051yT3.u(2));
                            }
                            o0 = o1;
                        } else {
                            o0 = null;
                        }
                        boolean zContainsKey = p0.a.containsKey(o0.a);
                        C0036q c0036q2 = o0.a;
                        if (zContainsKey) {
                            throw new IllegalArgumentException("repeated extension found: " + c0036q2);
                        }
                        p0.a.put(c0036q2, o0);
                        p0.b.addElement(c0036q2);
                        i2 = 3;
                    }
                } else {
                    p0 = null;
                }
                w1Var.l = p0;
            }
            iW--;
            i2 = 3;
        }
        return w1Var;
    }

    @Override // defpackage.InterfaceC0016g
    public final AbstractC0045v e() {
        String strA = n1.a("org.bouncycastle.x509.allow_non-der_tbscert");
        AbstractC0051y abstractC0051y = this.a;
        if (strA == null || n1.b("org.bouncycastle.x509.allow_non-der_tbscert")) {
            return abstractC0051y;
        }
        C0018h c0018h = new C0018h();
        C0028m c0028m = this.b;
        if (!c0028m.t(0)) {
            c0018h.a(new X(true, 0, (InterfaceC0016g) c0028m, 1));
        }
        c0018h.a(this.c);
        c0018h.a(this.d);
        c0018h.a(this.e);
        C0018h c0018h2 = new C0018h(2);
        c0018h2.a(this.f);
        c0018h2.a(this.g);
        C0038r0 c0038r0 = new C0038r0(c0018h2);
        c0038r0.c = -1;
        c0018h.a(c0038r0);
        InterfaceC0016g c0038r1 = this.h;
        if (c0038r1 == null) {
            c0038r1 = new C0038r0();
        }
        c0018h.a(c0038r1);
        c0018h.a(this.i);
        C0017g0 c0017g0 = this.j;
        if (c0017g0 != null) {
            c0018h.a(new X(2, 128, 1, c0017g0, 1));
        }
        C0017g0 c0017g1 = this.k;
        if (c0017g1 != null) {
            c0018h.a(new X(2, 128, 2, c0017g1, 1));
        }
        P0 p0 = this.l;
        if (p0 != null) {
            c0018h.a(new X(true, 3, (InterfaceC0016g) p0, 1));
        }
        C0038r0 c0038r2 = new C0038r0(c0018h);
        c0038r2.c = -1;
        return c0038r2;
    }
}
