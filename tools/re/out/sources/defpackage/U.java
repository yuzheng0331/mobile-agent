package defpackage;

import java.io.IOException;

/* JADX INFO: loaded from: assets/cp.dat */
public final class U extends AbstractC0051y {
    @Override // defpackage.AbstractC0045v
    public final void j(C0041t c0041t, boolean z) throws IOException {
        c0041t.k(z, 48, this.a);
    }

    @Override // defpackage.AbstractC0045v
    public final int m(boolean z) {
        int iM = z ? 4 : 3;
        int length = this.a.length;
        for (int i = 0; i < length; i++) {
            iM += this.a[i].e().m(true);
        }
        return iM;
    }

    @Override // defpackage.AbstractC0051y
    public final AbstractC0006c x() {
        return new O(r());
    }

    @Override // defpackage.AbstractC0051y
    public final r y() {
        r[] rVarArrS = s();
        return new S(S.s(rVarArrS), rVarArrS);
    }

    @Override // defpackage.AbstractC0051y
    public final AbstractC0053z z() {
        return new W(false, this.a);
    }
}
