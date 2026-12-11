package defpackage;

/* JADX INFO: renamed from: b0, reason: case insensitive filesystem */
/* JADX INFO: loaded from: assets/cp.dat */
public final class C0004b0 extends AbstractC0030n {
    public AbstractC0051y a;
    public w1 b;

    public static C0004b0 i(Object obj) {
        if (obj instanceof C0004b0) {
            return (C0004b0) obj;
        }
        if (obj == null) {
            return null;
        }
        AbstractC0051y abstractC0051yT = AbstractC0051y.t(obj);
        C0004b0 c0004b0 = new C0004b0();
        c0004b0.a = abstractC0051yT;
        if (abstractC0051yT.w() != 3) {
            throw new IllegalArgumentException("sequence wrong size for a certificate");
        }
        c0004b0.b = w1.i(abstractC0051yT.u(0));
        E.i(abstractC0051yT.u(1));
        AbstractC0006c.s(abstractC0051yT.u(2));
        return c0004b0;
    }

    @Override // defpackage.InterfaceC0016g
    public final AbstractC0045v e() {
        return this.a;
    }
}
