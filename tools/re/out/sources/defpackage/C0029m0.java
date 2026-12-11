package defpackage;

import java.io.IOException;

/* JADX INFO: renamed from: m0, reason: case insensitive filesystem */
/* JADX INFO: loaded from: assets/cp.dat */
public final class C0029m0 extends AbstractC0045v {
    public static final C0029m0 a = new C0029m0();
    public static final byte[] b = new byte[0];

    @Override // defpackage.AbstractC0045v, defpackage.AbstractC0030n
    public final int hashCode() {
        return -1;
    }

    @Override // defpackage.AbstractC0045v
    public final boolean i(AbstractC0045v abstractC0045v) {
        return abstractC0045v instanceof C0029m0;
    }

    @Override // defpackage.AbstractC0045v
    public final void j(C0041t c0041t, boolean z) throws IOException {
        c0041t.j(z, 5, b);
    }

    @Override // defpackage.AbstractC0045v
    public final boolean k() {
        return false;
    }

    @Override // defpackage.AbstractC0045v
    public final int m(boolean z) {
        return C0041t.d(z, 0);
    }

    public final String toString() {
        return "NULL";
    }
}
