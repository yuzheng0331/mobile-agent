package defpackage;

/* JADX INFO: loaded from: assets/cp.dat */
public final class E extends AbstractC0030n {
    public C0036q a;
    public InterfaceC0016g b;

    public E(C0036q c0036q, InterfaceC0016g interfaceC0016g) {
        this.a = c0036q;
        this.b = interfaceC0016g;
    }

    public static E i(Object obj) {
        if (obj instanceof E) {
            return (E) obj;
        }
        if (obj == null) {
            return null;
        }
        AbstractC0051y abstractC0051yT = AbstractC0051y.t(obj);
        E e = new E();
        if (abstractC0051yT.w() < 1 || abstractC0051yT.w() > 2) {
            throw new IllegalArgumentException("Bad sequence size: " + abstractC0051yT.w());
        }
        e.a = C0036q.t(abstractC0051yT.u(0));
        if (abstractC0051yT.w() == 2) {
            e.b = abstractC0051yT.u(1);
            return e;
        }
        e.b = null;
        return e;
    }

    @Override // defpackage.InterfaceC0016g
    public final AbstractC0045v e() {
        C0018h c0018h = new C0018h(2);
        c0018h.a(this.a);
        InterfaceC0016g interfaceC0016g = this.b;
        if (interfaceC0016g != null) {
            c0018h.a(interfaceC0016g);
        }
        C0038r0 c0038r0 = new C0038r0(c0018h);
        c0038r0.c = -1;
        return c0038r0;
    }
}
