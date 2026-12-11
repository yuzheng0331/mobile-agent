package defpackage;

import java.io.IOException;
import java.util.Enumeration;
import java.util.Hashtable;

/* JADX INFO: loaded from: assets/cp.dat */
public final class B1 extends AbstractC0030n implements InterfaceC0014f {
    public static final L f = L.d;
    public boolean a;
    public int b;
    public final L c = f;
    public final o1[] d;
    public final C0038r0 e;

    public B1(AbstractC0051y abstractC0051y) {
        o1 o1Var;
        AbstractC0053z abstractC0053z;
        this.d = new o1[abstractC0051y.w()];
        Enumeration enumerationV = abstractC0051y.v();
        boolean z = true;
        int i = 0;
        while (enumerationV.hasMoreElements()) {
            Object objNextElement = enumerationV.nextElement();
            if (objNextElement instanceof o1) {
                o1Var = (o1) objNextElement;
            } else if (objNextElement != null) {
                if (objNextElement instanceof AbstractC0053z) {
                    abstractC0053z = (AbstractC0053z) objNextElement;
                } else if (objNextElement instanceof InterfaceC0016g) {
                    AbstractC0045v abstractC0045vE = ((InterfaceC0016g) objNextElement).e();
                    if (!(abstractC0045vE instanceof AbstractC0053z)) {
                        throw new IllegalArgumentException("unknown object in getInstance: ".concat(objNextElement.getClass().getName()));
                    }
                    abstractC0053z = (AbstractC0053z) abstractC0045vE;
                } else {
                    if (!(objNextElement instanceof byte[])) {
                        throw new IllegalArgumentException("unknown object in getInstance: ".concat(objNextElement.getClass().getName()));
                    }
                    try {
                        AbstractC0045v abstractC0045vO = AbstractC0045v.o((byte[]) objNextElement);
                        if (!AbstractC0053z.class.isInstance(abstractC0045vO)) {
                            throw new IllegalStateException("unexpected object: ".concat(abstractC0045vO.getClass().getName()));
                        }
                        abstractC0053z = (AbstractC0053z) abstractC0045vO;
                    } catch (IOException e) {
                        throw new IllegalArgumentException("failed to construct set from byte[]: " + e.getMessage());
                    }
                }
                o1Var = new o1();
                o1Var.a = abstractC0053z;
            } else {
                o1Var = null;
            }
            z &= o1Var == objNextElement;
            this.d[i] = o1Var;
            i++;
        }
        if (z) {
            this.e = (C0038r0) abstractC0051y.p();
            return;
        }
        o1[] o1VarArr = this.d;
        C0038r0 c0038r0 = new C0038r0();
        if (o1VarArr != null) {
            for (o1 o1Var2 : o1VarArr) {
                if (o1Var2 != null) {
                }
            }
            c0038r0.a = o1VarArr.length < 1 ? C0018h.d : (InterfaceC0016g[]) o1VarArr.clone();
            c0038r0.c = -1;
            this.e = c0038r0;
            return;
        }
        throw new NullPointerException("'elements' cannot be null, or contain null");
    }

    public static B1 i(Object obj) {
        if (obj instanceof B1) {
            return (B1) obj;
        }
        if (obj != null) {
            return new B1(AbstractC0051y.t(obj));
        }
        return null;
    }

    @Override // defpackage.InterfaceC0016g
    public final AbstractC0045v e() {
        return this.e;
    }

    @Override // defpackage.AbstractC0030n
    public final boolean equals(Object obj) {
        if (obj == this) {
            return true;
        }
        if (!(obj instanceof B1) && !(obj instanceof AbstractC0051y)) {
            return false;
        }
        if (this.e.n(((InterfaceC0016g) obj).e())) {
            return true;
        }
        try {
            L l = this.c;
            B1 b1 = new B1(AbstractC0051y.t(((InterfaceC0016g) obj).e()));
            l.getClass();
            return D.b(this, b1);
        } catch (Exception unused) {
            return false;
        }
    }

    @Override // defpackage.AbstractC0030n
    public final int hashCode() {
        if (this.a) {
            return this.b;
        }
        this.a = true;
        this.c.getClass();
        o1[] o1VarArr = (o1[]) this.d.clone();
        int iHashCode = 0;
        for (int i = 0; i != o1VarArr.length; i++) {
            o1 o1Var = o1VarArr[i];
            if (o1Var.a.a.length > 1) {
                I[] iArrJ = o1Var.j();
                for (int i2 = 0; i2 != iArrJ.length; i2++) {
                    iHashCode = (iHashCode ^ iArrJ[i2].a.a.hashCode()) ^ D.c(iArrJ[i2].b).hashCode();
                }
            } else {
                iHashCode = (iHashCode ^ o1Var.i().a.a.hashCode()) ^ D.c(o1VarArr[i].i().b).hashCode();
            }
        }
        this.b = iHashCode;
        return iHashCode;
    }

    public final String toString() {
        L l = this.c;
        l.getClass();
        StringBuffer stringBuffer = new StringBuffer();
        boolean z = true;
        for (o1 o1Var : (o1[]) this.d.clone()) {
            if (z) {
                z = false;
            } else {
                stringBuffer.append(',');
            }
            Hashtable hashtable = l.a;
            if (o1Var.a.a.length > 1) {
                I[] iArrJ = o1Var.j();
                boolean z2 = true;
                for (int i = 0; i != iArrJ.length; i++) {
                    if (z2) {
                        z2 = false;
                    } else {
                        stringBuffer.append('+');
                    }
                    D.a(stringBuffer, iArrJ[i], hashtable);
                }
            } else if (o1Var.i() != null) {
                D.a(stringBuffer, o1Var.i(), hashtable);
            }
        }
        return stringBuffer.toString();
    }
}
