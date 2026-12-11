package defpackage;

import java.io.IOException;

/* JADX INFO: loaded from: assets/cp.dat */
public final class A {
    public final e1 a;
    public final int b;
    public final byte[][] c;

    public A(e1 e1Var, int i, byte[][] bArr) {
        this.a = e1Var;
        this.b = i;
        this.c = bArr;
    }

    public final InterfaceC0016g a(int i) throws IOException {
        Object c0054z0;
        e1 e1Var = this.a;
        if (e1Var instanceof X0) {
            X0 x0 = (X0) e1Var;
            x0.f = false;
            x0.b();
        }
        int iF = C0026l.f(e1Var, i);
        int i2 = 4;
        boolean z = iF == 3 || iF == 4 || iF == 16 || iF == 17 || iF == 8;
        int i3 = this.b;
        int iD = C0026l.d(e1Var, i3, z);
        byte[][] bArr = this.c;
        if (iD < 0) {
            if ((i & 32) == 0) {
                throw new IOException("indefinite-length primitive encoding encountered");
            }
            A a = new A(new X0(e1Var, i3), i3, bArr);
            int i4 = i & 192;
            if (i4 != 0) {
                return 64 == i4 ? new N(64, iF, a) : new Y(i4, iF, a);
            }
            if (iF == 3) {
                return new P(a);
            }
            if (iF == 4) {
                return new T(a);
            }
            if (iF == 8) {
                return new V(a);
            }
            if (iF == 16) {
                V v = new V(0);
                v.b = a;
                return v;
            }
            if (iF == 17) {
                V v2 = new V(1);
                v2.b = a;
                return v2;
            }
            throw new C0022j("unknown BER object encountered: 0x" + Integer.toHexString(iF));
        }
        L0 l0 = new L0(e1Var, iD, i3);
        if ((i & 224) == 0) {
            if (iF == 3) {
                return new B0(l0);
            }
            if (iF == 4) {
                T t = new T();
                t.b = l0;
                return t;
            }
            if (iF == 8) {
                throw new C0022j("externals must use constructed encoding (see X.690 8.18)");
            }
            if (iF == 16) {
                throw new C0022j("sets must use constructed encoding (see X.690 8.11.1/8.12.1)");
            }
            if (iF == 17) {
                throw new C0022j("sequences must use constructed encoding (see X.690 8.9.1/8.10.1)");
            }
            try {
                return C0026l.b(iF, l0, bArr);
            } catch (IllegalArgumentException e) {
                throw new C0022j("corrupted stream detected", e);
            }
        }
        A a2 = new A(l0, l0.b, bArr);
        int i5 = i & 192;
        if (i5 != 0) {
            boolean z2 = (i & 32) != 0;
            if (64 != i5) {
                return new G0(i5, iF, z2, a2);
            }
            if (z2) {
                c0054z0 = X.r(i5, iF, a2.c());
            } else {
                X x = new X(i2, i5, iF, new C0033o0(l0.b()), 2);
                c0054z0 = x;
                if (i5 == 64) {
                    c0054z0 = new C0054z0(x);
                }
            }
            return (C0054z0) c0054z0;
        }
        if (iF == 3) {
            return new P(a2);
        }
        if (iF == 4) {
            return new T(a2);
        }
        if (iF == 8) {
            return new V(a2);
        }
        if (iF == 16) {
            V v3 = new V(3);
            v3.b = a2;
            return v3;
        }
        if (iF == 17) {
            V v4 = new V(4);
            v4.b = a2;
            return v4;
        }
        throw new C0022j("unknown DL object encountered: 0x" + Integer.toHexString(iF));
    }

    public final AbstractC0045v b(int i, int i2) throws IOException {
        int i3;
        X x;
        int i4 = 0;
        C0018h c0018hC = c();
        int i5 = c0018hC.b;
        if (i5 == 1) {
            i3 = i;
            x = new X(3, i3, i2, c0018hC.b(0), 0);
        } else {
            U u = Q.a;
            i3 = i;
            x = new X(4, i, i2, i5 < 1 ? Q.a : new U(c0018hC), 0);
        }
        return i3 != 64 ? x : new M(x, i4);
    }

    public final C0018h c() throws IOException {
        e1 e1Var = this.a;
        int i = e1Var.read();
        if (i < 0) {
            return new C0018h(0);
        }
        C0018h c0018h = new C0018h();
        do {
            InterfaceC0016g interfaceC0016gA = a(i);
            c0018h.a(interfaceC0016gA instanceof W0 ? ((W0) interfaceC0016gA).b() : interfaceC0016gA.e());
            i = e1Var.read();
        } while (i >= 0);
        return c0018h;
    }
}
