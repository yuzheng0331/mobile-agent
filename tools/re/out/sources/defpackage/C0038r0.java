package defpackage;

import java.io.IOException;

/* JADX INFO: renamed from: r0, reason: case insensitive filesystem */
/* JADX INFO: loaded from: assets/cp.dat */
public final class C0038r0 extends AbstractC0051y {
    public int c = -1;

    public final int A() {
        if (this.c < 0) {
            int length = this.a.length;
            int iM = 0;
            for (int i = 0; i < length; i++) {
                iM += this.a[i].e().p().m(true);
            }
            this.c = iM;
        }
        return this.c;
    }

    @Override // defpackage.AbstractC0045v
    public final void j(C0041t c0041t, boolean z) throws IOException {
        c0041t.m(z, 48);
        C0035p0 c0035p0A = c0041t.a();
        int length = this.a.length;
        int i = 0;
        if (this.c >= 0 || length > 16) {
            c0041t.h(A());
            while (i < length) {
                this.a[i].e().p().j(c0035p0A, true);
                i++;
            }
            return;
        }
        AbstractC0045v[] abstractC0045vArr = new AbstractC0045v[length];
        int iM = 0;
        for (int i2 = 0; i2 < length; i2++) {
            AbstractC0045v abstractC0045vP = this.a[i2].e().p();
            abstractC0045vArr[i2] = abstractC0045vP;
            iM += abstractC0045vP.m(true);
        }
        this.c = iM;
        c0041t.h(iM);
        while (i < length) {
            abstractC0045vArr[i].j(c0035p0A, true);
            i++;
        }
    }

    @Override // defpackage.AbstractC0045v
    public final int m(boolean z) {
        return C0041t.d(z, A());
    }

    @Override // defpackage.AbstractC0051y, defpackage.AbstractC0045v
    public final AbstractC0045v p() {
        return this;
    }

    @Override // defpackage.AbstractC0051y, defpackage.AbstractC0045v
    public final AbstractC0045v q() {
        return this;
    }

    @Override // defpackage.AbstractC0051y
    public final AbstractC0006c x() {
        return new C0017g0(O.t(r()), false);
    }

    @Override // defpackage.AbstractC0051y
    public final r y() {
        return new C0033o0(S.s(s()));
    }

    @Override // defpackage.AbstractC0051y
    public final AbstractC0053z z() {
        return new F0(false, this.a);
    }
}
