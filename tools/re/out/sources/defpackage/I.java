package defpackage;

/* JADX INFO: loaded from: assets/cp.dat */
public final class I extends AbstractC0030n {
    public C0036q a;
    public InterfaceC0016g b;

    public static I i(InterfaceC0016g interfaceC0016g) {
        if (interfaceC0016g instanceof I) {
            return (I) interfaceC0016g;
        }
        if (interfaceC0016g == null) {
            throw new IllegalArgumentException("null value in getInstance()");
        }
        AbstractC0051y abstractC0051yT = AbstractC0051y.t(interfaceC0016g);
        I i = new I();
        i.a = (C0036q) abstractC0051yT.u(0);
        i.b = abstractC0051yT.u(1);
        return i;
    }

    @Override // defpackage.InterfaceC0016g
    public final AbstractC0045v e() {
        C0018h c0018h = new C0018h(2);
        c0018h.a(this.a);
        c0018h.a(this.b);
        C0038r0 c0038r0 = new C0038r0(c0018h);
        c0038r0.c = -1;
        return c0038r0;
    }
}
