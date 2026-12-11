package defpackage;

import java.io.IOException;
import java.util.Arrays;

/* JADX INFO: loaded from: assets/cp.dat */
public final class X extends AbstractC0045v implements W0 {
    public final int a;
    public final int b;
    public final int c;
    public final InterfaceC0016g d;
    public final /* synthetic */ int e;

    public X(int i, int i2, int i3, InterfaceC0016g interfaceC0016g) {
        if (interfaceC0016g == null) {
            throw new NullPointerException("'obj' cannot be null");
        }
        if (i2 == 0 || (i2 & 192) != i2) {
            throw new IllegalArgumentException("invalid tag class: " + i2);
        }
        this.a = interfaceC0016g instanceof InterfaceC0014f ? 1 : i;
        this.b = i2;
        this.c = i3;
        this.d = interfaceC0016g;
    }

    /* JADX WARN: 'this' call moved to the top of the method (can break code semantics) */
    public /* synthetic */ X(int i, int i2, int i3, InterfaceC0016g interfaceC0016g, int i4) {
        this(i, i2, i3, interfaceC0016g);
        this.e = i4;
    }

    /* JADX WARN: 'this' call moved to the top of the method (can break code semantics) */
    public X(boolean z, int i, InterfaceC0016g interfaceC0016g, int i2) {
        this(z ? 1 : 2, 128, i, interfaceC0016g);
        this.e = i2;
    }

    public static AbstractC0045v r(int i, int i2, C0018h c0018h) {
        int i3;
        X x;
        if (c0018h.b == 1) {
            i3 = i;
            x = new X(3, i3, i2, c0018h.b(0), 2);
        } else {
            i3 = i;
            x = new X(4, i, i2, C0.a(c0018h), 2);
        }
        return i3 != 64 ? x : new C0054z0(x);
    }

    @Override // defpackage.W0
    public final AbstractC0045v b() {
        return this;
    }

    @Override // defpackage.AbstractC0045v, defpackage.AbstractC0030n
    public final int hashCode() {
        return (((this.b * 7919) ^ this.c) ^ (t() ? 15 : 240)) ^ this.d.e().hashCode();
    }

    @Override // defpackage.AbstractC0045v
    public final boolean i(AbstractC0045v abstractC0045v) {
        if (abstractC0045v instanceof AbstractC0000a) {
            return abstractC0045v.n(this);
        }
        if (!(abstractC0045v instanceof X)) {
            return false;
        }
        X x = (X) abstractC0045v;
        if (this.c != x.c || this.b != x.b) {
            return false;
        }
        if (this.a != x.a && t() != x.t()) {
            return false;
        }
        AbstractC0045v abstractC0045vE = this.d.e();
        AbstractC0045v abstractC0045vE2 = x.d.e();
        if (abstractC0045vE == abstractC0045vE2) {
            return true;
        }
        if (t()) {
            return abstractC0045vE.i(abstractC0045vE2);
        }
        try {
            return Arrays.equals(g(), x.g());
        } catch (IOException unused) {
            return false;
        }
    }

    @Override // defpackage.AbstractC0045v
    public final void j(C0041t c0041t, boolean z) throws IOException {
        switch (this.e) {
            case 0:
                AbstractC0045v abstractC0045vE = this.d.e();
                boolean zT = t();
                if (z) {
                    int i = this.b;
                    if (zT || abstractC0045vE.k()) {
                        i |= 32;
                    }
                    c0041t.l(i, this.c);
                }
                if (!zT) {
                    abstractC0045vE.j(c0041t, false);
                } else {
                    c0041t.f(128);
                    abstractC0045vE.j(c0041t, true);
                    c0041t.f(0);
                    c0041t.f(0);
                }
                break;
            case 1:
                AbstractC0045v abstractC0045vP = this.d.e().p();
                boolean zT2 = t();
                if (z) {
                    int i2 = this.b;
                    if (zT2 || abstractC0045vP.k()) {
                        i2 |= 32;
                    }
                    c0041t.l(i2, this.c);
                }
                if (zT2) {
                    c0041t.h(abstractC0045vP.m(true));
                }
                abstractC0045vP.j(c0041t.a(), zT2);
                break;
            default:
                AbstractC0045v abstractC0045vQ = this.d.e().q();
                boolean zT3 = t();
                if (z) {
                    int i3 = this.b;
                    if (zT3 || abstractC0045vQ.k()) {
                        i3 |= 32;
                    }
                    c0041t.l(i3, this.c);
                }
                if (zT3) {
                    c0041t.h(abstractC0045vQ.m(true));
                }
                abstractC0045vQ.j(c0041t.b(), zT3);
                break;
        }
    }

    @Override // defpackage.AbstractC0045v
    public final boolean k() {
        switch (this.e) {
            case 0:
                return t() || this.d.e().k();
            case 1:
                return t() || this.d.e().p().k();
            default:
                return t() || this.d.e().q().k();
        }
    }

    @Override // defpackage.AbstractC0045v
    public final int m(boolean z) {
        switch (this.e) {
            case 0:
                AbstractC0045v abstractC0045vE = this.d.e();
                boolean zT = t();
                int iM = abstractC0045vE.m(zT);
                if (zT) {
                    iM += 3;
                }
                return iM + (z ? C0041t.e(this.c) : 0);
            case 1:
                AbstractC0045v abstractC0045vP = this.d.e().p();
                boolean zT2 = t();
                int iM2 = abstractC0045vP.m(zT2);
                if (zT2) {
                    iM2 += C0041t.c(iM2);
                }
                return iM2 + (z ? C0041t.e(this.c) : 0);
            default:
                AbstractC0045v abstractC0045vQ = this.d.e().q();
                boolean zT3 = t();
                int iM3 = abstractC0045vQ.m(zT3);
                if (zT3) {
                    iM3 += C0041t.c(iM3);
                }
                return iM3 + (z ? C0041t.e(this.c) : 0);
        }
    }

    @Override // defpackage.AbstractC0045v
    public AbstractC0045v p() {
        switch (this.e) {
            case 1:
                return this;
            default:
                return new X(this.a, this.b, this.c, this.d, 1);
        }
    }

    @Override // defpackage.AbstractC0045v
    public AbstractC0045v q() {
        switch (this.e) {
            case 1:
            case 2:
                return this;
            default:
                return new X(this.a, this.b, this.c, this.d, 2);
        }
    }

    public final AbstractC0045v s() {
        if (128 == this.b) {
            return this.d.e();
        }
        throw new IllegalStateException("this method only valid for CONTEXT_SPECIFIC tags");
    }

    public final boolean t() {
        int i = this.a;
        return i == 1 || i == 3;
    }

    public final String toString() {
        return D.e(this.b, this.c) + this.d;
    }
}
