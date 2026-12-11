package defpackage;

import java.io.IOException;
import java.util.Enumeration;
import java.util.Iterator;

/* JADX INFO: renamed from: y, reason: case insensitive filesystem */
/* JADX INFO: loaded from: assets/cp.dat */
public abstract class AbstractC0051y extends AbstractC0045v implements Iterable {
    public static final C0003b b = new C0003b(AbstractC0051y.class, 6);
    public InterfaceC0016g[] a;

    public AbstractC0051y() {
        this.a = C0018h.d;
    }

    public AbstractC0051y(C0018h c0018h) {
        if (c0018h == null) {
            throw new NullPointerException("'elementVector' cannot be null");
        }
        this.a = c0018h.c();
    }

    public AbstractC0051y(AbstractC0045v abstractC0045v) {
        if (abstractC0045v == null) {
            throw new NullPointerException("'element' cannot be null");
        }
        this.a = new InterfaceC0016g[]{abstractC0045v};
    }

    public AbstractC0051y(InterfaceC0016g[] interfaceC0016gArr) {
        this.a = interfaceC0016gArr;
    }

    public static AbstractC0051y t(Object obj) {
        if (obj == null || (obj instanceof AbstractC0051y)) {
            return (AbstractC0051y) obj;
        }
        if (obj instanceof InterfaceC0016g) {
            AbstractC0045v abstractC0045vE = ((InterfaceC0016g) obj).e();
            if (abstractC0045vE instanceof AbstractC0051y) {
                return (AbstractC0051y) abstractC0045vE;
            }
        } else if (obj instanceof byte[]) {
            try {
                C0003b c0003b = b;
                AbstractC0045v abstractC0045vO = AbstractC0045v.o((byte[]) obj);
                c0003b.a(abstractC0045vO);
                return (AbstractC0051y) abstractC0045vO;
            } catch (IOException e) {
                throw new IllegalArgumentException("failed to construct sequence from byte[]: " + e.getMessage());
            }
        }
        throw new IllegalArgumentException("unknown object in getInstance: ".concat(obj.getClass().getName()));
    }

    @Override // defpackage.AbstractC0045v, defpackage.AbstractC0030n
    public int hashCode() {
        int length = this.a.length;
        int iHashCode = length + 1;
        while (true) {
            length--;
            if (length < 0) {
                return iHashCode;
            }
            iHashCode = (iHashCode * 257) ^ this.a[length].e().hashCode();
        }
    }

    @Override // defpackage.AbstractC0045v
    public final boolean i(AbstractC0045v abstractC0045v) {
        if (abstractC0045v instanceof AbstractC0051y) {
            AbstractC0051y abstractC0051y = (AbstractC0051y) abstractC0045v;
            int iW = w();
            if (abstractC0051y.w() == iW) {
                for (int i = 0; i < iW; i++) {
                    AbstractC0045v abstractC0045vE = this.a[i].e();
                    AbstractC0045v abstractC0045vE2 = abstractC0051y.a[i].e();
                    if (abstractC0045vE == abstractC0045vE2 || abstractC0045vE.i(abstractC0045vE2)) {
                    }
                }
                return true;
            }
        }
        return false;
    }

    public Iterator iterator() {
        return new G(this.a);
    }

    @Override // defpackage.AbstractC0045v
    public final boolean k() {
        return true;
    }

    @Override // defpackage.AbstractC0045v
    public AbstractC0045v p() {
        C0038r0 c0038r0 = new C0038r0(this.a);
        c0038r0.c = -1;
        return c0038r0;
    }

    @Override // defpackage.AbstractC0045v
    public AbstractC0045v q() {
        E0 e0 = new E0(this.a);
        e0.c = -1;
        return e0;
    }

    public final AbstractC0006c[] r() {
        int iW = w();
        AbstractC0006c[] abstractC0006cArr = new AbstractC0006c[iW];
        for (int i = 0; i < iW; i++) {
            abstractC0006cArr[i] = AbstractC0006c.s(this.a[i]);
        }
        return abstractC0006cArr;
    }

    public final r[] s() {
        int iW = w();
        r[] rVarArr = new r[iW];
        for (int i = 0; i < iW; i++) {
            rVarArr[i] = r.r(this.a[i]);
        }
        return rVarArr;
    }

    public final String toString() {
        int iW = w();
        if (iW == 0) {
            return "[]";
        }
        StringBuffer stringBuffer = new StringBuffer("[");
        int i = 0;
        while (true) {
            stringBuffer.append(this.a[i]);
            i++;
            if (i >= iW) {
                stringBuffer.append(']');
                return stringBuffer.toString();
            }
            stringBuffer.append(", ");
        }
    }

    public InterfaceC0016g u(int i) {
        return this.a[i];
    }

    public Enumeration v() {
        return new C0049x(this);
    }

    public int w() {
        return this.a.length;
    }

    public abstract AbstractC0006c x();

    public abstract r y();

    public abstract AbstractC0053z z();
}
