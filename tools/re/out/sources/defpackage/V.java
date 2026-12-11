package defpackage;

import java.io.IOException;

/* JADX INFO: loaded from: assets/cp.dat */
public final class V implements InterfaceC0016g, W0 {
    public final /* synthetic */ int a;
    public A b;

    public /* synthetic */ V(int i) {
        this.a = i;
    }

    public V(A a) {
        this.a = 2;
        this.b = a;
    }

    public static U a(A a) {
        return new U(a.c());
    }

    public static C0019h0 g(A a) throws C0022j {
        try {
            return new C0019h0(C0.a(a.c()));
        } catch (IllegalArgumentException e) {
            throw new C0022j(e.getMessage(), e);
        }
    }

    @Override // defpackage.W0
    public final AbstractC0045v b() throws IOException {
        switch (this.a) {
            case 0:
                return a(this.b);
            case 1:
                return new W(this.b.c());
            case 2:
                return g(this.b);
            case 3:
                return C0.a(this.b.c());
            default:
                C0018h c0018hC = this.b.c();
                E0 e0 = C0.a;
                if (c0018hC.b < 1) {
                    return C0.b;
                }
                F0 f0 = new F0(c0018hC);
                f0.c = -1;
                return f0;
        }
    }

    @Override // defpackage.InterfaceC0016g
    public final AbstractC0045v e() {
        switch (this.a) {
            case 0:
                try {
                    return a(this.b);
                } catch (IOException e) {
                    throw new IllegalStateException(e.getMessage());
                }
            case 1:
                try {
                    return new W(this.b.c());
                } catch (IOException e2) {
                    throw new C0043u(e2.getMessage(), e2);
                }
            case 2:
                try {
                    return g(this.b);
                } catch (IOException e3) {
                    throw new C0043u("unable to get DER object", e3);
                } catch (IllegalArgumentException e4) {
                    throw new C0043u("unable to get DER object", e4);
                }
            case 3:
                try {
                    return b();
                } catch (IOException e5) {
                    throw new IllegalStateException(e5.getMessage());
                }
            default:
                try {
                    return b();
                } catch (IOException e6) {
                    throw new C0043u(e6.getMessage(), e6);
                }
        }
    }
}
